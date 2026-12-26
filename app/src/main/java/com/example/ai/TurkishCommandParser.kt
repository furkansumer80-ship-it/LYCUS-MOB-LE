package com.example.ai

import com.example.domain.ConversationContext
import com.example.domain.IntentCategory
import com.example.domain.LycusAction
import com.example.domain.ParsedCommandPlan
import com.example.domain.PendingClarification
import com.example.domain.SettingsSection
import com.example.domain.TextActionMode
import java.util.Locale

class TurkishCommandParser {

    private val trLocale = Locale.forLanguageTag("tr-TR")

    private val conversationStarters = listOf(
        "merhaba", "selam", "hey", "nasilsin", "naber", "gunaydin nasilsin",
        "iyi aksamlar", "tesekkur", "sag ol", "sagol", "kimsin", "sen kimsin",
        "ne yapabilirsin", "bana yardim et", "saka yap", "fikra anlat",
        "hikaye anlat", "sohbet edelim", "konusalim", "neden", "nasil",
        "nedir", "anlat", "acikla", "ozetle", "onerir misin", "fikir ver"
    )

    private val dictationMarkers = listOf(
        "şu metni yaz:", "su metni yaz:", "şunu yaz:", "sunu yaz:",
        "şu promptu yaz:", "su promptu yaz:", "şu mesajı yaz:", "su mesaji yaz:",
        "şöyle yaz:", "soyle yaz:", "yaz:", "yaz :", "şunu sor:", "sunu sor:"
    )

    fun parseWithContext(
        rawInput: String,
        context: ConversationContext,
        customAliases: Map<String, String> = emptyMap()
    ): ParsedCommandPlan {
        val cleaned = rawInput.trim()
        if (cleaned.isEmpty()) return parse(rawInput, customAliases)

        val wakeMatch = WakeWordMatcher.matchAndStrip(cleaned, requireHeyPrefix = false)
        val body = if (wakeMatch.matched) wakeMatch.remainingCommand else cleaned
        val normBody = WakeWordMatcher.normalize(body)

        // Allow cancelling any pending clarification immediately
        if (isCancelCommand(normBody) && body.isNotBlank()) {
            return ParsedCommandPlan(
                rawText = rawInput,
                commandText = body,
                wakeWordDetected = wakeMatch.matched,
                actions = listOf(LycusAction.CancelOrStop),
                confidence = 1f,
                intentCategory = IntentCategory.DEVICE_COMMAND
            )
        }

        // 1. Resolve active multi-turn clarification (Section 18)
        if (context.isClarificationFresh() && body.isNotBlank()) {
            resolvePendingClarification(body, normBody, context.pendingClarification!!)?.let { action ->
                return ParsedCommandPlan(
                    rawText = rawInput,
                    commandText = body,
                    wakeWordDetected = wakeMatch.matched,
                    actions = listOf(action),
                    confidence = 0.94f,
                    needsCloudAi = false,
                    intentCategory = categorizeActions(listOf(action))
                )
            }
        }

        // 2. Context-dependent follow-ups and corrections (Section 09)
        if (context.isFresh() && body.isNotBlank()) {
            resolveContextualFollowUp(body, normBody, context)?.let { action ->
                return ParsedCommandPlan(
                    rawText = rawInput,
                    commandText = body,
                    wakeWordDetected = wakeMatch.matched,
                    actions = listOf(action),
                    confidence = 0.92f,
                    needsCloudAi = false,
                    intentCategory = categorizeActions(listOf(action))
                )
            }
        }

        return parse(rawInput, customAliases)
    }

    fun inferPendingClarification(plan: ParsedCommandPlan): PendingClarification? {
        val first = plan.actions.firstOrNull() as? LycusAction.AskClarification ?: return null
        val q = WakeWordMatcher.normalize(first.question)
        return when {
            q.contains("sabah mi aksam mi") -> {
                val timeMatch = Regex("(\\d{1,2}):(\\d{2})").find(first.question)
                val h = timeMatch?.groupValues?.get(1)?.toIntOrNull() ?: return null
                val m = timeMatch.groupValues[2].toIntOrNull() ?: 0
                PendingClarification.WaitingForAmbiguousAlarmPeriod(h, m)
            }
            q.contains("alarmi saat kaca") -> PendingClarification.WaitingForAlarmTime()
            q.contains("kime ve ne mesaji") -> PendingClarification.WaitingForSmsRecipient()
            q.contains("kisis") && q.contains("ne yazmami") -> {
                val recipient = first.question.substringBefore(" kişisine").trim()
                if (recipient.isNotBlank()) PendingClarification.WaitingForSmsBody(recipient) else null
            }
            q.contains("hangi uygulamayi") -> PendingClarification.WaitingForAppName()
            else -> null
        }
    }

    private fun resolvePendingClarification(
        body: String,
        normBody: String,
        pending: PendingClarification
    ): LycusAction? {
        return when (pending) {
            is PendingClarification.WaitingForAlarmTime -> {
                val timeNorm = TurkishNumberWords.normalizeSpokenNumbers(normBody)
                val (h, m) = extractTime(body.lowercase(trLocale), timeNorm) ?: return null
                if (h in 1..11 && !normBody.contains("sabah") && !normBody.contains("aksam") &&
                    !normBody.contains("gece") && !normBody.contains("oglen") && !body.contains(":")
                ) {
                    val formatted = String.format(Locale.US, "%02d:%02d", h, m)
                    LycusAction.AskClarification("Alarmı $formatted için sabah mı akşam mı kurayım?")
                } else {
                    val label = if (normBody.contains("sabah")) "Sabah Alarmı" else "Lycus Alarm"
                    LycusAction.SetAlarm(h, m, label)
                }
            }
            is PendingClarification.WaitingForAmbiguousAlarmPeriod -> {
                when {
                    normBody.contains("sabah") || normBody.contains("gece") ->
                        LycusAction.SetAlarm(pending.hour, pending.minute, "Sabah Alarmı")
                    normBody.contains("aksam") || normBody.contains("ogle") -> {
                        val h = if (pending.hour in 1..11) pending.hour + 12 else pending.hour
                        LycusAction.SetAlarm(h, pending.minute, "Lycus Alarm")
                    }
                    else -> null
                }
            }
            is PendingClarification.WaitingForSmsRecipient -> {
                val recipient = body
                    .replace(Regex("['’](?:e|a|ye|ya)$", RegexOption.IGNORE_CASE), "")
                    .trim(' ', '.', ',', '!')
                if (recipient.isBlank()) return null
                if (!pending.message.isNullOrBlank()) {
                    LycusAction.PrepareSms(recipient = recipient, message = pending.message)
                } else {
                    LycusAction.AskClarification("$recipient kişisine ne yazmamı istersiniz?")
                }
            }
            is PendingClarification.WaitingForSmsBody -> {
                val msg = body.trim().trim('"', '“', '”')
                if (msg.isBlank()) null else LycusAction.PrepareSms(pending.recipient, msg)
            }
            is PendingClarification.WaitingForAppName -> {
                val cleaned = stripTurkishAccusative(body.trim(' ', '.', ',', '!'))
                if (cleaned.isNotBlank()) LycusAction.OpenApp(cleaned) else null
            }
            is PendingClarification.WaitingForSearchQuery -> {
                val q = body.trim()
                if (q.isBlank()) null else when (pending.appName.lowercase(trLocale)) {
                    "youtube" -> LycusAction.YouTubeSearch(q)
                    "spotify" -> LycusAction.MediaSearch(q, "spotify")
                    else -> LycusAction.WebSearch(q)
                }
            }
        }
    }

    private fun resolveContextualFollowUp(
        body: String,
        normBody: String,
        context: ConversationContext
    ): LycusAction? {
        // "oraya şunu yaz: ..."
        val lastApp = context.lastAppOpened
        if (lastApp != null && (normBody.contains("oraya") || normBody.contains("buraya"))) {
            for (marker in dictationMarkers) {
                val idx = body.lowercase(trLocale).indexOf(marker)
                if (idx >= 0) {
                    val dictated = body.substring(idx + marker.length).trim().trim('"', '“', '”')
                    if (dictated.isNotBlank()) {
                        return LycusAction.OpenAppWithText(lastApp, dictated, TextActionMode.PREPARE_TEXT)
                    }
                }
            }
        }

        // "biraz daha kıs" / "biraz daha aç"
        if (normBody == "biraz daha kis" || normBody == "daha kis" || normBody == "bir tik daha kis") {
            return LycusAction.VolumeAdjust(-1)
        }
        if (normBody == "biraz daha ac" || normBody == "daha ac" || normBody == "bir tik daha ac" || normBody == "biraz daha yukselt") {
            return LycusAction.VolumeAdjust(1)
        }

        // Corrections: "hayır, kapat", "hayır, önceki şarkıya dön", "geri al"
        if (normBody.contains("hayir") || normBody == "geri al" || normBody == "tersini yap") {
            if (normBody.contains("onceki sarki") || normBody.contains("oncekine don") || normBody.contains("geri don")) {
                return LycusAction.MediaPrevious
            }
            when (val last = context.lastAction) {
                is LycusAction.FlashlightSet -> {
                    if (normBody.contains("kapat") || normBody == "hayir kapat" || normBody == "geri al" || normBody == "tersini yap") {
                        return LycusAction.FlashlightSet(false)
                    }
                    if (normBody.contains("ac")) {
                        return LycusAction.FlashlightSet(true)
                    }
                    return LycusAction.FlashlightSet(!last.enabled)
                }
                LycusAction.MediaNext -> {
                    if (normBody == "geri al" || normBody.contains("hayir") || normBody.contains("onceki")) {
                        return LycusAction.MediaPrevious
                    }
                }
                LycusAction.MediaPrevious -> {
                    if (normBody == "geri al" || normBody.contains("sonraki")) return LycusAction.MediaNext
                }
                LycusAction.MediaPause, LycusAction.MediaStop -> {
                    if (normBody == "geri al" || normBody.contains("devam") || normBody.contains("ac")) return LycusAction.MediaResume
                }
                LycusAction.MediaResume -> {
                    if (normBody == "geri al" || normBody.contains("durdur") || normBody.contains("kapat")) return LycusAction.MediaPause
                }
                is LycusAction.VolumeAdjust -> {
                    if (normBody == "geri al") return LycusAction.VolumeAdjust(-last.deltaSteps)
                }
                is LycusAction.SetDnd -> {
                    if (normBody == "geri al" || normBody.contains("kapat")) return LycusAction.SetDnd(!last.enabled)
                }
                else -> {}
            }
        }
        return null
    }

    fun parse(rawInput: String, customAliases: Map<String, String> = emptyMap()): ParsedCommandPlan {
        val cleanedInput = rawInput.trim()
        if (cleanedInput.isEmpty()) {
            return ParsedCommandPlan(
                rawText = rawInput,
                commandText = "",
                wakeWordDetected = false,
                actions = listOf(LycusAction.AskClarification("Sizi duyamadım, lütfen komutu tekrar söyleyin.")),
                confidence = 0f,
                intentCategory = IntentCategory.CLARIFICATION
            )
        }

        val wakeMatch = WakeWordMatcher.matchAndStrip(cleanedInput, requireHeyPrefix = false)
        val body = if (wakeMatch.matched) wakeMatch.remainingCommand else cleanedInput

        if (wakeMatch.matched && body.isBlank()) {
            return ParsedCommandPlan(
                rawText = rawInput,
                commandText = "",
                wakeWordDetected = true,
                actions = listOf(LycusAction.AskClarification("Dinliyorum.")),
                confidence = 1f,
                intentCategory = IntentCategory.CLARIFICATION
            )
        }

        // Check custom user aliases first
        val normBody = WakeWordMatcher.normalize(body)
        customAliases.entries.firstOrNull { WakeWordMatcher.normalize(it.key) == normBody }?.let { entry ->
            return parse(entry.value, emptyMap()).copy(
                rawText = rawInput,
                wakeWordDetected = wakeMatch.matched
            )
        }

        // Explicit cancel/stop before splitting
        if (isCancelCommand(normBody)) {
            return ParsedCommandPlan(
                rawText = rawInput,
                commandText = body,
                wakeWordDetected = wakeMatch.matched,
                actions = listOf(LycusAction.CancelOrStop),
                confidence = 1f,
                intentCategory = IntentCategory.DEVICE_COMMAND
            )
        }

        // Critical dictation safety: separate dictated text from command clauses!
        // Example: "Gemini'ye şunu yaz: Müziği durdur ve feneri aç" NEVER executes media/flashlight!
        extractDictatedAppCommand(body)?.let { (appName, dictatedText) ->
            return ParsedCommandPlan(
                rawText = rawInput,
                commandText = body,
                wakeWordDetected = wakeMatch.matched,
                actions = listOf(LycusAction.OpenAppWithText(appName, dictatedText, TextActionMode.PREPARE_TEXT)),
                confidence = 0.96f,
                needsCloudAi = false,
                intentCategory = IntentCategory.APPLICATION_COMMAND,
                extractedDictation = dictatedText
            )
        }

        // Negation safety (Section 06/28): "Feneri açma", "Mesajı gönderme", "Müziği kapatma" MUST NOT execute!
        detectNegatedCommand(normBody)?.let { safeMsg ->
            return ParsedCommandPlan(
                rawText = rawInput,
                commandText = body,
                wakeWordDetected = wakeMatch.matched,
                actions = listOf(LycusAction.GeneralAnswer(safeMsg)),
                confidence = 0.95f,
                needsCloudAi = false,
                intentCategory = IntentCategory.DEVICE_COMMAND
            )
        }

        // Check explicit local voice-help / diagnostics questions before generic conversation routing
        if (normBody == "neden" || normBody == "neden olmadi" || normBody == "ne hata oldu" ||
            normBody.contains("neler yapabilirsin") || normBody.contains("ne yapabilirsin") ||
            normBody.contains("mikrofon izni") || normBody.contains("izin var mi") ||
            normBody.contains("baglanti durumu") || normBody.contains("internet var mi") ||
            normBody.contains("cevrimici mi") || normBody.contains("son komutu tekrar") ||
            normBody == "tekrar et" || normBody == "bunu tekrar et"
        ) {
            val helpAction = parseSingleClause(body)
            if (helpAction != null) {
                return ParsedCommandPlan(
                    rawText = rawInput,
                    commandText = body,
                    wakeWordDetected = wakeMatch.matched,
                    actions = listOf(helpAction),
                    confidence = 0.95f,
                    needsCloudAi = false,
                    intentCategory = IntentCategory.DEVICE_COMMAND
                )
            }
        }

        // Check explicit conversational requests early so normal chat doesn't get misrouted as a device command
        if (isClearlyConversational(normBody)) {
            return ParsedCommandPlan(
                rawText = rawInput,
                commandText = body,
                wakeWordDetected = wakeMatch.matched,
                actions = emptyList(),
                confidence = 0.9f,
                needsCloudAi = true,
                intentCategory = IntentCategory.CONVERSATION
            )
        }

        // Multi-step command splitting (preserves content inside quotes/colons)
        val clauses = splitClauses(body)
        val parsedActions = mutableListOf<LycusAction>()
        var unmatchedCount = 0

        for (clause in clauses) {
            val action = parseSingleClause(clause.trim())
            if (action != null) {
                parsedActions.add(action)
            } else {
                unmatchedCount++
            }
        }

        return if (parsedActions.isNotEmpty() && unmatchedCount == 0) {
            ParsedCommandPlan(
                rawText = rawInput,
                commandText = body,
                wakeWordDetected = wakeMatch.matched,
                actions = parsedActions,
                confidence = 0.92f,
                needsCloudAi = false,
                intentCategory = categorizeActions(parsedActions)
            )
        } else if (parsedActions.isNotEmpty()) {
            ParsedCommandPlan(
                rawText = rawInput,
                commandText = body,
                wakeWordDetected = wakeMatch.matched,
                actions = parsedActions,
                confidence = 0.72f,
                needsCloudAi = false,
                intentCategory = categorizeActions(parsedActions)
            )
        } else {
            ParsedCommandPlan(
                rawText = rawInput,
                commandText = body,
                wakeWordDetected = wakeMatch.matched,
                actions = emptyList(),
                confidence = 0.25f,
                needsCloudAi = true,
                intentCategory = IntentCategory.CONVERSATION
            )
        }
    }

    private fun detectNegatedCommand(norm: String): String? {
        val negatedPatterns = listOf(
            Regex("\\b(?:feneri?|isigi?)\\s+(?:acma|kapatma|sondurme)\\b") to "Tamam, fener ayarına dokunmadım.",
            Regex("\\b(?:mesaji?|sms(?:i)?)\\s+(?:gonderme|atma|yazma|hazirlama)\\b") to "Tamam, mesaj gönderilmedi ve taslak açılmadı.",
            Regex("\\b(?:muzigi?|sarkiyi?)\\s+(?:durdurma|kapatma|duraklatma|degistirme|gecme|atlama)\\b") to "Tamam, müziğe dokunmadım.",
            Regex("\\b(?:alarmi?)\\s+(?:kurma|silme|kapatma)\\b") to "Tamam, alarm ayarına dokunmadım.",
            Regex("\\b(?:sesi?)\\s+(?:acma|kisma|kapatma|artirma)\\b") to "Tamam, ses düzeyini değiştirmedim.",
            Regex("\\b(?:uygulamayi?)\\s+(?:acma|kapatma)\\b") to "Tamam, herhangi bir uygulama açmadım."
        )
        return negatedPatterns.firstOrNull { it.first.containsMatchIn(norm) }?.second
    }

    /**
     * Extracts command + dictated payload without parsing the dictated payload as device commands.
     * Supports:
     * - "Gemini'yi aç ve şu metni yaz: Bana modern bir uygulama tasarla."
     * - "Gemini'de şunu yaz: Merhaba"
     * - "Notlar için şunu yaz: Yarın toplantı var" (keeps Notes separate)
     * - Quoted payloads: "Gemini'yi aç ve \"Merhaba\" yaz"
     */
    private fun extractDictatedAppCommand(body: String): Pair<String, String>? {
        val lower = body.lowercase(trLocale)

        // 1. Check explicit colon markers
        for (marker in dictationMarkers) {
            val idx = lower.indexOf(marker)
            if (idx >= 0) {
                val prefix = body.substring(0, idx).trim()
                val dictated = body.substring(idx + marker.length).trim().trim('"', '“', '”')
                val prefixNorm = WakeWordMatcher.normalize(prefix)

                // Don't hijack SMS/email/note commands here
                if (prefixNorm.contains("mesaj") || prefixNorm.contains("sms") ||
                    prefixNorm.contains("mail") || prefixNorm.contains("eposta") || prefixNorm.contains("e posta")
                ) {
                    return null
                }

                val appTarget = extractAppNameFromPrefix(prefixNorm)
                if (appTarget != null && dictated.isNotBlank()) {
                    return appTarget to dictated
                }
            }
        }

        // 2. Quoted text pattern: "Gemini'yi aç ve 'Bana bir plan yaz' yaz"
        val quotedRegex = Regex("[\"“']([^\"”']{2,})[\"”']")
        val qMatch = quotedRegex.find(body)
        if (qMatch != null) {
            val outside = WakeWordMatcher.normalize(body.removeRange(qMatch.range))
            if (!outside.contains("mesaj") && !outside.contains("sms") &&
                (outside.contains("yaz") || outside.contains("gonder") || outside.contains("hazirla"))
            ) {
                val appTarget = extractAppNameFromPrefix(outside)
                val dictated = qMatch.groupValues[1].trim()
                if (appTarget != null && dictated.isNotBlank()) {
                    return appTarget to dictated
                }
            }
        }

        return null
    }

    private fun extractAppNameFromPrefix(prefixNorm: String): String? {
        val knownApps = listOf("gemini", "whatsapp", "telegram", "chrome", "chatgpt", "claude")
        return knownApps.firstOrNull { prefixNorm.contains(it) }
    }

    private fun isClearlyConversational(norm: String): Boolean {
        if (norm.contains("?")) {
            // Questions like "saat kaç?", "hava nasıl?", "pil yüzde kaç?" are handled locally
            val localKeywords = listOf("saat kac", "tarih", "hangi gun", "sarj", "pil", "hava nasil", "hava durumu", "kac eder")
            if (localKeywords.none { norm.contains(it) }) {
                return true
            }
        }
        return conversationStarters.any { norm == it || norm.startsWith("$it ") } &&
            !norm.contains("ac") && !norm.contains("kapat") && !norm.contains("durdur") &&
            !norm.contains("alarm") && !norm.contains("fener") && !norm.contains("ses") &&
            !norm.contains("mesaj") && !norm.contains("sms") && !norm.contains("cal")
    }

    private fun categorizeActions(actions: List<LycusAction>): IntentCategory {
        val first = actions.firstOrNull() ?: return IntentCategory.UNKNOWN
        return when (first) {
            is LycusAction.MediaPause, is LycusAction.MediaResume, is LycusAction.MediaStop,
            is LycusAction.MediaNext, is LycusAction.MediaPrevious, is LycusAction.MediaSeek,
            is LycusAction.MediaSearch -> IntentCategory.MEDIA_COMMAND
            is LycusAction.OpenApp, is LycusAction.OpenAppWithText, is LycusAction.YouTubeSearch,
            is LycusAction.WebSearch, is LycusAction.OpenMaps -> IntentCategory.APPLICATION_COMMAND
            is LycusAction.PrepareSms, is LycusAction.OpenDialer, is LycusAction.PrepareEmail -> IntentCategory.MESSAGING_COMMAND
            is LycusAction.RunRoutine -> IntentCategory.ROUTINE_COMMAND
            is LycusAction.AskClarification -> IntentCategory.CLARIFICATION
            is LycusAction.GeneralAnswer -> IntentCategory.CONVERSATION
            else -> IntentCategory.DEVICE_COMMAND
        }
    }

    private fun splitClauses(text: String): List<String> {
        val norm = WakeWordMatcher.normalize(text)
        if (
            norm.startsWith("not al") || norm.startsWith("note ") ||
            norm.startsWith("alisveris") || norm.startsWith("hatirlat") ||
            norm.startsWith("mesaj") || norm.startsWith("sms") ||
            norm.contains("mesaj yaz") || norm.contains("mesaj hazirla") || norm.contains("mesaj gonder") ||
            norm.contains("eposta") || norm.contains("e posta") || norm.contains("mail") ||
            (norm.contains("ekle") && norm.contains("liste")) ||
            (norm.contains("ara") && (norm.contains("google") || norm.contains("youtube"))) ||
            text.contains(":")
        ) {
            return listOf(text)
        }

        val splitter = Regex(
            "(?:,\\s*|\\s+ve\\s+|\\s+ardindan\\s+|\\s+ardından\\s+|\\s+sonra\\s+|\\s+bir de\\s+|\\s+daha sonra\\s+|\\s+and\\s+|\\s+then\\s+)",
            RegexOption.IGNORE_CASE
        )
        return text.split(splitter).map { it.trim() }.filter { it.isNotEmpty() }
    }

    private fun isCancelCommand(norm: String): Boolean {
        val exact = setOf(
            "dur", "iptal", "iptal et", "sus", "kapat", "sessiz ol", "vazgec",
            "durdur", "tamam dur", "dinlemeyi birak", "lycus sus", "tamam kapat",
            "beklemeye gec", "stop", "cancel", "be quiet", "shut up", "quiet"
        )
        return norm in exact
    }

    private fun parseSingleClause(raw: String): LycusAction? {
        val norm = WakeWordMatcher.normalize(raw)
        if (norm.isBlank()) return null

        // 1. Cancel / Stop
        if (isCancelCommand(norm)) return LycusAction.CancelOrStop

        // 1b. Voice-accessible app navigation & help (Section 17)
        if (norm == "ayarları ac" || norm == "ayarlari ac" || norm == "uygulama ayarlari" || norm == "lycus ayarlari") {
            return LycusAction.NavigateUi("settings")
        }
        if (norm.contains("gecmisi goster") || norm.contains("gecmisi ac") || norm == "gecmis") {
            return LycusAction.NavigateUi("history")
        }
        if (norm.contains("api ayarlari") || norm.contains("tanilama") || norm.contains("teshis") || norm.contains("diagnostik")) {
            return LycusAction.NavigateUi("diagnostics")
        }
        if (norm.contains("entegrasyonlari ac") || norm.contains("entegrasyonlar")) {
            return LycusAction.NavigateUi("integrations")
        }
        if (norm == "araclari ac" || norm == "araclar") {
            return LycusAction.NavigateUi("tools")
        }
        if (norm == "geri don" || norm == "ana sayfaya don" || norm == "asistana don") {
            return LycusAction.NavigateUi("home")
        }
        if (norm.contains("neler yapabilirsin") || norm.contains("ne yapabilirsin") || norm == "yardim") {
            return LycusAction.VoiceHelp("capabilities")
        }
        if (norm.contains("mikrofon izni") || norm.contains("izin var mi")) {
            return LycusAction.VoiceHelp("mic_permission")
        }
        if (norm.contains("baglanti durumu") || norm.contains("internet var mi") || norm.contains("cevrimici mi")) {
            return LycusAction.VoiceHelp("connectivity")
        }
        if (norm == "neden" || norm == "neden olmadi" || norm == "ne hata oldu" || norm == "acikla") {
            return LycusAction.VoiceHelp("why")
        }
        if (norm.contains("son komutu tekrar") || norm.contains("tekrar et") || norm == "bunu tekrar et") {
            return LycusAction.VoiceHelp("repeat")
        }

        // 2. Routines
        if (norm.contains("gunaydin") || norm.contains("sabah rutini") || norm.contains("good morning") || norm.contains("morning routine")) {
            return LycusAction.RunRoutine("morning")
        }
        if (norm.contains("iyi geceler") || norm.contains("gece rutini") || norm.contains("good night") || norm.contains("night routine")) {
            return LycusAction.RunRoutine("night")
        }
        if ((norm.contains("ders calisma modu") || norm.contains("calisma modu") || norm.contains("pomodoro") || norm.contains("study mode")) &&
            !norm.contains("zamanlayici") && !norm.contains("sayac") && !norm.contains("timer")
        ) {
            return LycusAction.RunRoutine("study")
        }

        // 3. Unsupported restricted OS controls — honest explanation
        if (norm.contains("ekran goruntusu") || norm.contains("screenshot")) {
            return LycusAction.UnsupportedExplanation(
                feature = "Ekran Görüntüsü",
                explanation = "Android ve Google Play Creator güvenlik politikaları nedeniyle üçüncü taraf uygulamalar erişilebilirlik izni olmadan doğrudan ekran görüntüsü alamaz.",
                alternativeAction = "Güç + Ses Kısma tuşlarına aynı anda basarak anında ekran görüntüsü alabilirsiniz."
            )
        }
        if (norm.contains("ekrani kilitle") || norm.contains("telefonu kilitle") || norm.contains("lock screen")) {
            return LycusAction.UnsupportedExplanation(
                feature = "Ekranı Kilitleme",
                explanation = "Ekranı uzaktan kilitleme Android'de Cihaz Yöneticisi veya Erişilebilirlik servisi gerektirir. Güvenlik ve gizlilik ilkeleri gereği bu izin kapalıdır.",
                alternativeAction = "Telefonun güç düğmesine basarak ekranı güvenli şekilde kilitleyebilirsiniz."
            )
        }
        if (norm.contains("geri git") || norm.contains("ana ekrana don") || norm.contains("go home")) {
            return LycusAction.UnsupportedExplanation(
                feature = "Sistem Gezinme",
                explanation = "Diğer uygulamalarda Geri veya Ana Ekran tuşlarını simüle etmek Erişilebilirlik servisi gerektirir; Lycus bu kısıtlı izni kullanmaz.",
                alternativeAction = "Cihazınızın kaydırma hareketlerini veya gezinme çubuğunu kullanabilirsiniz."
            )
        }
        if (norm.contains("bildirimleri oku") || norm.contains("read notifications")) {
            return LycusAction.UnsupportedExplanation(
                feature = "Bildirim Okuma",
                explanation = "Gizlilik ve Google Play Creator politikaları nedeniyle diğer uygulamaların bildirimlerine erişim (NotificationListenerService) bu sürümde kapalıdır.",
                alternativeAction = "İsterseniz Lycus'un kendi hatırlatıcı ve zamanlayıcı bildirimlerini kullanabilirsiniz."
            )
        }

        // 4. Flashlight (explicit or contextual "ışığı aç/kapat")
        if (norm.contains("fener") || norm.contains("el feneri") || norm.contains("flashlight") || norm.contains("torch") ||
            norm == "isigi ac" || norm == "isigi kapat" || norm == "isigi sondur" || norm == "isik ac" || norm == "isik kapat"
        ) {
            return when {
                norm.contains("kapat") || norm.contains("sondur") || norm.contains("off") || norm.contains("kapa") ->
                    LycusAction.FlashlightSet(false)
                else -> LycusAction.FlashlightSet(true)
            }
        }

        // 5. Time / Date / Battery / Device info / Weather
        if (norm.contains("saat kac") || norm.contains("saati soyle") || norm == "saat" || norm.contains("what time")) {
            return LycusAction.QueryTime
        }
        if (norm.contains("bugun tarih") || norm.contains("tarih ne") || norm.contains("hangi gun") || norm.contains("what date") || norm.contains("what day")) {
            return LycusAction.QueryDate
        }
        if (norm.contains("sarj") || norm.contains("pil") || norm.contains("batarya") || norm.contains("battery")) {
            return if (norm.contains("ayar")) LycusAction.OpenSettings(SettingsSection.BATTERY)
            else LycusAction.QueryBattery
        }
        if (norm.contains("cihaz bilgisi") || norm.contains("telefon bilgisi") || norm.contains("modeli ne") || norm.contains("device info")) {
            return LycusAction.QueryDeviceInfo
        }
        if (norm.contains("hava durumu") || norm.contains("hava nasil") || norm.contains("sicaklik") || norm.contains("weather")) {
            return LycusAction.QueryWeather
        }

        // 6. Media & Music Controls (with MediaSeek vs MediaNext distinction!)
        val spokenNorm = TurkishNumberWords.normalizeSpokenNumbers(norm)
        val seekSecondsMatch = extractDurationSeconds(spokenNorm)
        if (seekSecondsMatch != null && (
                norm.contains("ilerlet") || norm.contains("ileri sar") ||
                    norm.contains("geri sar") || norm.contains("geriye sar") || norm.contains("ileri al") || norm.contains("geri al")
                )
        ) {
            val isBackward = norm.contains("geri sar") || norm.contains("geriye sar") || norm.contains("geri al")
            return LycusAction.MediaSeek(if (isBackward) -seekSecondsMatch else seekSecondsMatch)
        }

        if (norm.contains("sonraki sarki") || norm.contains("siradaki sarki") || norm.contains("diger sarki") ||
            norm.contains("sarkiyi gec") || norm.contains("bu sarkiyi gec") || norm.contains("sarkiyi atla") ||
            norm.contains("baska sarki") || norm.contains("bir sonrakine gec") || norm.contains("bir sonraki sarki") ||
            norm.contains("sarkiyi degistir") || norm.contains("muzigi degistir") || norm.contains("muzigi ilerlet") ||
            norm.contains("sonrakini ac") || norm.contains("gec bunu") || norm.contains("bunu gec") ||
            norm.contains("next song") || norm.contains("next track") ||
            norm == "sonraki" || norm == "gec" || norm == "next"
        ) {
            return LycusAction.MediaNext
        }
        if (norm.contains("onceki sarki") || norm.contains("geri sar") || norm.contains("oncekine don") ||
            norm.contains("previous song") || norm.contains("previous track") || norm == "onceki" || norm == "previous"
        ) {
            return LycusAction.MediaPrevious
        }
        if (norm.contains("muzigi durdur") || norm.contains("muzigi kapat") || norm.contains("muzigi duraklat") ||
            norm.contains("sarkiyi durdur") || norm.contains("muzik durdur") || norm.contains("muzik kapat") ||
            norm.contains("pause music") || norm.contains("stop music") || norm == "duraklat" || norm == "pause"
        ) {
            return LycusAction.MediaPause
        }
        if (norm.contains("muzige devam") || norm.contains("devam ettir") || norm.contains("muzigi baslat") ||
            (norm.contains("sarkiyi cal") && !hasSongQuery(norm)) || norm.contains("muzigi ac") ||
            norm.contains("resume music") || norm.contains("play music") || norm == "devam et" || norm == "oynat"
        ) {
            return LycusAction.MediaResume
        }

        // YouTube search (before generic app open!)
        if (norm.contains("youtube") && (norm.contains("ara") || norm.contains("search") || norm.contains("izle"))) {
            val query = raw
                .replace(Regex("youtube'?da|youtube'?ta|youtube|ara|search|izle|aç|ac", RegexOption.IGNORE_CASE), "")
                .trim(' ', ',', ':', '.')
            return if (query.isNotBlank()) LycusAction.YouTubeSearch(query)
            else LycusAction.OpenApp("youtube")
        }
        if (norm.contains("youtube music") && norm.contains("ac")) {
            return LycusAction.OpenApp("youtube music")
        }
        if (norm.contains("spotify") && (norm.contains("ac") || norm.contains("ara") || norm == "spotify")) {
            val songQuery = extractMusicQuery(raw)
            return if (songQuery != null) LycusAction.MediaSearch(songQuery, "spotify")
            else LycusAction.OpenApp("spotify")
        }
        if (Regex("\\b(?:cal|calabilir\\s+misin|oynat|play)\\b").containsMatchIn(norm) &&
            !norm.contains("zamanlayici") && !norm.contains("alarm") && !norm.contains("ders calisma")
        ) {
            val songQuery = extractMusicQuery(raw)
            if (songQuery != null && songQuery.length > 1) {
                return LycusAction.MediaSearch(songQuery)
            }
        }

        // 7. Volume controls (supports Turkish spoken numbers like "yüzde kırk" + subtle steps "biraz"/"bir tık")
        val percentMatch = Regex("(?:yuzde\\s*(\\d{1,3})|(\\d{1,3})\\s*%)").find(spokenNorm)
        if (percentMatch != null && (norm.contains("ses") || norm.contains("volume") || norm.contains("parlak"))) {
            val pct = (percentMatch.groupValues[1].ifEmpty { percentMatch.groupValues[2] }).toIntOrNull()?.coerceIn(0, 100)
            if (pct != null) {
                return if (norm.contains("parlak") || norm.contains("bright")) {
                    LycusAction.BrightnessSetPercent(pct)
                } else {
                    LycusAction.VolumeSetPercent(pct)
                }
            }
        }
        if (norm.contains("sessize al") || norm.contains("sesi tamamen kapat") || norm == "mute") {
            return LycusAction.VolumeMute(true)
        }
        if (norm.contains("sessizden cikar") || (norm.contains("sesi ac") && norm.contains("kapat"))) {
            return LycusAction.VolumeMute(false)
        }
        if (norm.contains("ses") || norm.contains("sessiz") || norm.contains("volume")) {
            val isSubtle = norm.contains("biraz") || norm.contains("bir tik") || norm.contains("azicik") || norm.contains("hafif")
            val step = if (isSubtle) 1 else 2
            return when {
                norm.contains("kis") || norm.contains("azalt") || norm.contains("dusur") ||
                    norm.contains("sessiz") || norm.contains("down") || norm.contains("lower") ->
                    LycusAction.VolumeAdjust(-step)
                norm.contains("ac") || norm.contains("artir") || norm.contains("yukselt") ||
                    norm.contains("up") || norm.contains("louder") ->
                    LycusAction.VolumeAdjust(step)
                else -> LycusAction.OpenSettings(SettingsSection.SOUND)
            }
        }

        // 8. Brightness (supports Turkish spoken numbers)
        if (norm.contains("parlak") || norm.contains("bright")) {
            val num = Regex("(\\d{1,3})").find(spokenNorm)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(5, 100)
            return when {
                num != null -> LycusAction.BrightnessSetPercent(num)
                norm.contains("kis") || norm.contains("azalt") || norm.contains("dusur") -> LycusAction.BrightnessSetPercent(30)
                norm.contains("ac") || norm.contains("artir") || norm.contains("yuksek") -> LycusAction.BrightnessSetPercent(90)
                else -> LycusAction.OpenSettings(SettingsSection.DISPLAY)
            }
        }

        // 9. Settings & Connectivity
        if (norm.contains("wifi") || norm.contains("wi fi") || norm.contains("kablosuz")) {
            return LycusAction.OpenSettings(SettingsSection.WIFI)
        }
        if (norm.contains("bluetooth") || norm.contains("blutut")) {
            return LycusAction.OpenSettings(SettingsSection.BLUETOOTH)
        }
        if (norm.contains("rahatsiz etme") || norm.contains("dnd") || norm.contains("do not disturb")) {
            return when {
                norm.contains("kapat") || norm.contains("off") || norm.contains("devre disi") -> LycusAction.SetDnd(false)
                norm.contains("ac") || norm.contains("on") || norm.contains("etkin") -> LycusAction.SetDnd(true)
                else -> LycusAction.OpenSettings(SettingsSection.DND)
            }
        }
        if (norm.contains("varsayilan asistan") || norm.contains("asistan ayari")) {
            return LycusAction.OpenSettings(SettingsSection.ASSISTANT)
        }
        if (norm.contains("ayarlar") || norm == "ayar" || norm.contains("open settings")) {
            return LycusAction.OpenSettings(SettingsSection.GENERAL)
        }

        // 10. Alarm (supports Turkish spoken numbers like "sabah yedi")
        if (norm.contains("alarm")) {
            val (hour, minute) = extractTime(raw.lowercase(trLocale), spokenNorm)
                ?: return LycusAction.AskClarification("Alarmı saat kaça kurmamı istersiniz?")
            val label = if (norm.contains("sabah")) "Sabah Alarmı" else "Lycus Alarm"
            return LycusAction.SetAlarm(hour, minute, label)
        }

        // 11. Timer (supports Turkish spoken numbers like "on dakikalık sayaç başlat")
        if (norm.contains("zamanlayici") || norm.contains("sayac") || norm.contains("kronometre") || norm.contains("timer")) {
            val seconds = extractDurationSeconds(spokenNorm) ?: return LycusAction.AskClarification("Kaç dakikalık zamanlayıcı başlatayım?")
            val label = when {
                norm.contains("ders") || norm.contains("calisma") -> "Ders Çalışma"
                norm.contains("pomodoro") -> "Pomodoro"
                else -> "Zamanlayıcı"
            }
            return LycusAction.StartTimer(seconds, label)
        }

        // 12. Notes & Shopping List & Reminders & Calendar
        if (norm.startsWith("notlar") || norm.contains("notlarimi oku") || norm.contains("read notes")) {
            return LycusAction.ReadNotes
        }
        if (norm.startsWith("not al") || norm.startsWith("not kaydet") || norm.startsWith("note ")) {
            val content = raw.replace(Regex("^(?:not al|not kaydet|note)\\s*[:,-]?\\s*", RegexOption.IGNORE_CASE), "").trim()
            return if (content.isNotBlank()) LycusAction.SaveNote(content)
            else LycusAction.AskClarification("Not olarak ne kaydetmemi istersiniz?")
        }
        if (norm.contains("alisveris listesini temizle") || norm.contains("listeyi temizle")) {
            return LycusAction.ClearShoppingList
        }
        if (norm.contains("alisveris listesi") && (norm.contains("oku") || norm.contains("goster") || norm.contains("neler var") || norm == "alisveris listesi")) {
            return LycusAction.ReadShoppingList
        }
        if (norm.contains("alisveris") || (norm.contains("liste") && norm.contains("ekle"))) {
            val item = raw
                .replace(Regex("alisveris\\s+listesine|listeye|ekle|alınacaklara|alinacaklara|add to shopping list", RegexOption.IGNORE_CASE), "")
                .trim(' ', ',', ':')
            return if (item.isNotBlank()) LycusAction.AddShoppingItem(item)
            else LycusAction.AskClarification("Alışveriş listesine ne eklememi istersiniz?")
        }
        if (norm.contains("hatirlat")) {
            val title = raw.replace(Regex("hatırlatıcı\\s+kur|hatirlatici\\s+kur|hatırlat|hatirlat|bana|remind me", RegexOption.IGNORE_CASE), "").trim(' ', ',', ':')
            return if (title.isNotBlank()) LycusAction.AddReminder(title)
            else LycusAction.AskClarification("Size neyi hatırlatmamı istersiniz?")
        }
        if (norm.contains("takvim") || norm.contains("etkinlik olustur") || norm.contains("toplanti ekle")) {
            val title = raw.replace(Regex("takvime|etkinlik oluştur|etkinlik olustur|etkinlik ekle|ekle", RegexOption.IGNORE_CASE), "").trim(' ', ',', ':')
            return LycusAction.CreateCalendarEvent(title.ifBlank { "Yeni Etkinlik" })
        }

        // 13. Email draft (Gmail / mailto:)
        if (norm.contains("eposta") || norm.contains("e posta") || norm.contains("gmail") || norm.contains("mail")) {
            if (norm.endsWith("ac") && !norm.contains("yaz") && !norm.contains("hazirla") && !norm.contains("gonder")) {
                return LycusAction.OpenApp("gmail")
            }
            val emailRegex = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
            val recipient = emailRegex.find(raw)?.value
            val colonIdx = raw.indexOf(':')
            val body = if (colonIdx >= 0) raw.substring(colonIdx + 1).trim().takeIf { it.isNotBlank() } else null
            return LycusAction.PrepareEmail(recipient = recipient, subject = "Lycus ile hazırlandı", body = body)
        }

        // 14. SMS Draft & Dialer (Sensitive -> requires confirmation; never invents 'Merhaba'!)
        if (norm.contains("mesaj") || norm.contains("sms")) {
            return parseSmsRequest(raw)
        }
        if (norm.contains(" ara") || norm.startsWith("ara ") || norm.contains("call ")) {
            val target = raw.replace(Regex("(?:numarasını|numarasini|kişisini|kisisini)?\\s*\\bara\\b|call", RegexOption.IGNORE_CASE), "").trim()
            if (target.isNotBlank() && !norm.contains("google") && !norm.contains("internet") && !norm.contains("harita") && !norm.contains("youtube")) {
                return LycusAction.OpenDialer(target)
            }
        }

        // 15. Maps & Navigation
        if (norm.contains("harita") || norm.contains("yol tarifi") || norm.contains("navigasyon") || norm.contains("maps")) {
            val query = raw.replace(Regex("haritada|haritalarda|yol tarifi|navigasyon|başlat|baslat|ara|aç|ac|open maps|navigate to", RegexOption.IGNORE_CASE), "").trim()
            val isNav = norm.contains("yol tarifi") || norm.contains("navigasyon") || norm.contains("navigate")
            return if (query.isNotBlank()) LycusAction.OpenMaps(query, navigate = isNav)
            else LycusAction.OpenApp("haritalar")
        }

        // 16. Web search
        if (norm.contains("google") || norm.contains("internette ara") || norm.contains("webde ara") || norm.startsWith("search ")) {
            val query = raw.replace(Regex("google'?da|internette|webde|ara|search for|search", RegexOption.IGNORE_CASE), "").trim()
            return if (query.isNotBlank()) LycusAction.WebSearch(query)
            else LycusAction.OpenApp("chrome")
        }

        // 17. Unit Conversion
        val unitMatch = Regex("(\\d+(?:[.,]\\d+)?)\\s*([a-zA-ZçğıöşüÇĞİÖŞÜ]+)\\s+(?:kaç|kac|to|in)\\s+([a-zA-ZçğıöşüÇĞİÖŞÜ]+)").find(raw.lowercase(trLocale))
        if (unitMatch != null) {
            val v = unitMatch.groupValues[1].replace(",", ".").toDoubleOrNull()
            val fromU = unitMatch.groupValues[2]
            val toU = unitMatch.groupValues[3]
            if (v != null && SafeMathEvaluator.convertUnit(v, fromU, toU) != null) {
                return LycusAction.ConvertUnit(v, fromU, toU)
            }
        }

        // 18. Math calculation
        if (norm.contains("kac eder") || norm.contains("hesapla") ||
            Regex("\\d+\\s*(?:[+\\-*/×÷]|arti|eksi|carpi|kere|bolu)\\s*\\d+").containsMatchIn(norm)
        ) {
            val expr = raw.replace(Regex("kaç eder|kac eder|hesapla|nedir|\\?", RegexOption.IGNORE_CASE), "").trim()
            if (SafeMathEvaluator.evaluate(expr) != null) {
                return LycusAction.Calculate(expr)
            }
        }

        // 19. Open application
        if (norm.endsWith(" ac") || norm.endsWith(" baslat") || norm.startsWith("open ") || norm.startsWith("launch ")) {
            val cleanedTarget = raw
                .trim().trimEnd('.', '!', '?', ',', ';')
                .replace(Regex("^(?:open|launch)\\s+", RegexOption.IGNORE_CASE), "")
                .replace(Regex("\\s+(?:aç|ac|başlat|baslat|uygulamasını|uygulamasini)$", RegexOption.IGNORE_CASE), "")
                .replace(Regex("['’](?:u|ü|i|ı|yu|yü|yi|yı|nu|nü|ni|nı)$", RegexOption.IGNORE_CASE), "")
                .trim()
            val targetNormalized = stripTurkishAccusative(cleanedTarget)
            if (targetNormalized.isNotBlank()) {
                return LycusAction.OpenApp(targetNormalized)
            }
        }

        return null
    }

    /**
     * Accurately separates recipient and message body for Turkish SMS requests.
     * Examples:
     * - "Ahmet'e mesaj yaz: Yoldayım, 10 dk sonra oradayım." -> recipient="Ahmet", message="Yoldayım, 10 dk sonra oradayım."
     * - "05551234567 numarasına mesaj hazırla: Selam" -> recipient="05551234567", message="Selam"
     * - "mesaj gönder" (missing recipient & body) -> AskClarification!
     */
    private fun parseSmsRequest(raw: String): LycusAction {
        val colonIdx = raw.indexOf(':')
        val headerPart = if (colonIdx >= 0) raw.substring(0, colonIdx).trim() else raw.trim()
        val bodyPart = if (colonIdx >= 0) raw.substring(colonIdx + 1).trim().takeIf { it.isNotBlank() } else null

        val normHeader = WakeWordMatcher.normalize(headerPart)
        if ((normHeader == "mesajlari ac" || normHeader == "mesaj ac" || normHeader == "mesajlar") && bodyPart == null) {
            return LycusAction.OpenApp("mesajlar")
        }

        // Extract recipient from header
        val phoneMatch = Regex("(\\+?\\d[\\d\\s-]{5,}\\d)").find(headerPart)
        val recipientFromName = Regex(
            "^([A-Za-zÇĞİÖŞÜçğıöşü]+(?:\\s+[A-Za-zÇĞİÖŞÜçğıöşü]+)?)['’]?(?:e|a|ye|ya)\\s+(?:sms|mesaj)",
            RegexOption.IGNORE_CASE
        ).find(headerPart)?.groupValues?.get(1)?.trim()

        val recipient = phoneMatch?.value?.replace(" ", "") ?: recipientFromName

        val inlineMessage = if (bodyPart != null) {
            bodyPart
        } else {
            val cleaned = headerPart
                .replace(Regex("(\\+?\\d[\\d\\s-]{5,}\\d)\\s*(?:numarasına|numarasina)?", RegexOption.IGNORE_CASE), "")
                .replace(Regex("^[A-Za-zÇĞİÖŞÜçğıöşü]+(?:\\s+[A-Za-zÇĞİÖŞÜçğıöşü]+)?['’]?(?:e|a|ye|ya)\\s+", RegexOption.IGNORE_CASE), "")
                .replace(Regex("mesaj\\s+hazırla|mesaj\\s+hazirla|mesaj\\s+yaz|mesaj\\s+gönder|mesaj\\s+gonder|sms\\s+at|sms\\s+gönder|sms\\s+hazırla|sms|mesaj", RegexOption.IGNORE_CASE), "")
                .trim(' ', ',', ':', '-', '.')
            cleaned.takeIf { it.isNotBlank() }
        }

        if (recipient == null && inlineMessage == null) {
            return LycusAction.AskClarification("Kime ve ne mesajı hazırlamamı istersiniz? Örnek: \"Ahmet'e mesaj yaz: Yoldayım.\"")
        }
        if (inlineMessage == null) {
            return LycusAction.AskClarification("$recipient kişisine ne yazmamı istersiniz? Örnek: \"$recipient'e mesaj yaz: Merhaba.\"")
        }

        return LycusAction.PrepareSms(recipient = recipient, message = inlineMessage)
    }

    private fun stripTurkishAccusative(raw: String): String {
        val lower = raw.lowercase(trLocale).trim()
        val aliases = listOf(
            "gemini'yi" to "gemini", "geminiyi" to "gemini",
            "gmail'i" to "gmail", "gmaili" to "gmail",
            "youtube'u" to "youtube", "youtubeu" to "youtube",
            "spotify'ı" to "spotify", "spotifyi" to "spotify", "spotifyı" to "spotify",
            "kamerayı" to "kamera", "kamerayi" to "kamera",
            "hesap makinesini" to "hesap makinesi",
            "galeriyi" to "galeri",
            "whatsapp'ı" to "whatsapp", "whatsappi" to "whatsapp",
            "instagram'ı" to "instagram", "instagrami" to "instagram",
            "haritaları" to "haritalar", "haritalari" to "haritalar",
            "ayarları" to "ayarlar", "ayarlari" to "ayarlar",
            "saati" to "saat",
            "takvimi" to "takvim",
            "chrome'u" to "chrome",
            "tarayıcıyı" to "chrome", "tarayiciyi" to "chrome",
            "telegram'ı" to "telegram",
            "müzik" to "müzik"
        )
        aliases.firstOrNull { lower == it.first || WakeWordMatcher.normalize(lower) == WakeWordMatcher.normalize(it.first) }
            ?.let { return it.second }

        return raw.replace(Regex("['’].+$"), "").trim().lowercase(trLocale)
    }

    private fun extractTime(rawLower: String, norm: String): Pair<Int, Int>? {
        val colonMatch = Regex("(\\d{1,2})[:.](\\d{2})").find(rawLower)
        if (colonMatch != null) {
            val h = colonMatch.groupValues[1].toIntOrNull()?.coerceIn(0, 23) ?: return null
            val m = colonMatch.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: 0
            return h to m
        }
        val hourMatch = Regex("(?:saat\\s+)?(\\d{1,2})(?:\\s*(?:e|a|ye|ya|te|ta))?").find(norm)
        if (hourMatch != null) {
            var h = hourMatch.groupValues[1].toIntOrNull() ?: return null
            val m = if (norm.contains("bucuk") || norm.contains("yarim")) 30 else if (norm.contains("ceyrek")) 15 else 0
            if (norm.contains("aksam") && h in 1..11) h += 12
            if (h in 0..23) return h to m
        }
        return null
    }

    private fun extractDurationSeconds(norm: String): Int? {
        val hourMatch = Regex("(\\d+)\\s*(?:saat(?:lik)?|hour)").find(norm)
        val minMatch = Regex("(\\d+)\\s*(?:dakika(?:lik)?|dk|min|minute)").find(norm)
        val secMatch = Regex("(\\d+)\\s*(?:saniye(?:lik)?|sn|sec|second)").find(norm)
        var total = 0
        hourMatch?.groupValues?.get(1)?.toIntOrNull()?.let { total += it * 3600 }
        minMatch?.groupValues?.get(1)?.toIntOrNull()?.let { total += it * 60 }
        secMatch?.groupValues?.get(1)?.toIntOrNull()?.let { total += it }
        if (total == 0 && norm.contains("yarim saat")) total = 1800
        if (total == 0 && norm.contains("ceyrek saat")) total = 900
        return if (total > 0) total else null
    }

    private fun hasSongQuery(norm: String): Boolean {
        val cleaned = norm.replace(Regex("sarki|sarkiyi|muzik|muzigi|cal|play|oynat"), "").trim()
        return cleaned.length > 2
    }

    private fun extractMusicQuery(raw: String): String? {
        val cleaned = raw
            .replace(Regex("spotify'?da|spotify'?ı|spotify'?i|spotify|youtube music'?te|youtube music|youtube'?da|şarkısını|sarkisini|şarkıyı|sarkiyi|çal|cal|oynat|play|aç|ac|ara", RegexOption.IGNORE_CASE), "")
            .trim(' ', ',', ':')
        return cleaned.takeIf { it.length >= 2 }
    }
}
