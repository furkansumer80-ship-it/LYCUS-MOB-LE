package com.example.ai

import com.example.domain.LycusAction
import com.example.domain.ParsedCommandPlan
import com.example.domain.SettingsSection
import java.util.Locale

class TurkishCommandParser {

    private val trLocale = Locale.forLanguageTag("tr-TR")

    fun parse(rawInput: String, customAliases: Map<String, String> = emptyMap()): ParsedCommandPlan {
        val cleanedInput = rawInput.trim()
        if (cleanedInput.isEmpty()) {
            return ParsedCommandPlan(
                rawText = rawInput,
                commandText = "",
                wakeWordDetected = false,
                actions = listOf(LycusAction.AskClarification("Sizi duyamadım, lütfen komutu tekrar söyleyin.")),
                confidence = 0f
            )
        }

        val wakeMatch = WakeWordMatcher.matchAndStrip(cleanedInput, requireHeyPrefix = false)
        val body = if (wakeMatch.matched) wakeMatch.remainingCommand else cleanedInput

        if (wakeMatch.matched && body.isBlank()) {
            return ParsedCommandPlan(
                rawText = rawInput,
                commandText = "",
                wakeWordDetected = true,
                actions = listOf(LycusAction.AskClarification("Buyurun, sizi dinliyorum. Ne yapmamı istersiniz?")),
                confidence = 1f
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

        // Check explicit stop/cancel before splitting
        if (isCancelCommand(normBody)) {
            return ParsedCommandPlan(
                rawText = rawInput,
                commandText = body,
                wakeWordDetected = wakeMatch.matched,
                actions = listOf(LycusAction.CancelOrStop),
                confidence = 1f
            )
        }

        // Multi-step command splitting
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
                needsCloudAi = false
            )
        } else if (parsedActions.isNotEmpty()) {
            // Partial local match: execute known actions, or ask cloud AI if sentence is complex
            ParsedCommandPlan(
                rawText = rawInput,
                commandText = body,
                wakeWordDetected = wakeMatch.matched,
                actions = parsedActions,
                confidence = 0.72f,
                needsCloudAi = false
            )
        } else {
            // Route open-ended / complex requests to optional Gemini AI Logic
            ParsedCommandPlan(
                rawText = rawInput,
                commandText = body,
                wakeWordDetected = wakeMatch.matched,
                actions = emptyList(),
                confidence = 0.25f,
                needsCloudAi = true
            )
        }
    }

    private fun splitClauses(text: String): List<String> {
        // Don't split shopping list / notes / SMS bodies that legitimately contain "ve"
        val norm = WakeWordMatcher.normalize(text)
        if (
            norm.startsWith("not al") || norm.startsWith("note ") ||
            norm.startsWith("alisveris") || norm.startsWith("hatirlat") ||
            norm.startsWith("mesaj") || norm.startsWith("sms") ||
            norm.contains("ekle") && norm.contains("liste") ||
            norm.contains("ara ") && norm.contains("google")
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
            "durdur", "tamam dur", "stop", "cancel", "be quiet", "shut up", "quiet"
        )
        return norm in exact
    }

    private fun parseSingleClause(raw: String): LycusAction? {
        val norm = WakeWordMatcher.normalize(raw)
        if (norm.isBlank()) return null

        // 1. Cancel / Stop
        if (isCancelCommand(norm)) return LycusAction.CancelOrStop

        // 2. Routines
        if (norm.contains("gunaydin") || norm.contains("sabah rutini") || norm.contains("good morning") || norm.contains("morning routine")) {
            return LycusAction.RunRoutine("morning")
        }
        if (norm.contains("iyi geceler") || norm.contains("gece rutini") || norm.contains("good night") || norm.contains("night routine")) {
            return LycusAction.RunRoutine("night")
        }
        if (norm.contains("ders calisma modu") || norm.contains("calisma modu") || norm.contains("pomodoro") || norm.contains("study mode")) {
            return LycusAction.RunRoutine("study")
        }

        // 3. Unsupported restricted OS controls — honest explanation!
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
                explanation = "Ekranı uzaktan kilitleme Android'de Cihaz Yöneticisi veya Erişilebilirlik servisi gerektirir. Güvenlik ve gizlilik ilkeleri gereği bu izin varsayılan olarak kapalıdır.",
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

        // 4. Flashlight
        if (norm.contains("fener") || norm.contains("el feneri") || norm.contains("isik") || norm.contains("flashlight") || norm.contains("torch")) {
            return when {
                norm.contains("kapat") || norm.contains("sondur") || norm.contains("off") || norm.contains("kapa") ->
                    LycusAction.FlashlightSet(false)
                norm.contains("ac") || norm.contains("yak") || norm.contains("on") || norm.contains("baslat") ->
                    LycusAction.FlashlightSet(true)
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

        // 6. Media & Music Controls (High Priority!)
        if (norm.contains("sonraki sarki") || norm.contains("siradaki sarki") || norm.contains("diger sarki") ||
            norm.contains("sarkiyi gec") || norm.contains("next song") || norm.contains("next track") ||
            norm == "sonraki" || norm == "gec" || norm == "next"
        ) {
            return LycusAction.MediaNext
        }
        if (norm.contains("onceki sarki") || norm.contains("geri sar") || norm.contains("previous song") ||
            norm.contains("previous track") || norm == "onceki" || norm == "previous"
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
            norm.contains("sarkiyi cal") && !hasSongQuery(norm) || norm.contains("muzigi ac") ||
            norm.contains("resume music") || norm.contains("play music") || norm == "devam et" || norm == "oynat"
        ) {
            return LycusAction.MediaResume
        }
        if (norm.contains("spotify") && (norm.contains("ac") || norm == "spotify")) {
            val songQuery = extractMusicQuery(raw)
            return if (songQuery != null) LycusAction.MediaSearch(songQuery, "spotify")
            else LycusAction.OpenApp("spotify")
        }
        if (norm.contains("youtube music") && norm.contains("ac")) {
            return LycusAction.OpenApp("youtube music")
        }
        if (norm.contains("cal") || norm.contains("play ")) {
            val songQuery = extractMusicQuery(raw)
            if (songQuery != null && songQuery.length > 1) {
                return LycusAction.MediaSearch(songQuery)
            }
        }

        // 7. Volume controls
        val percentMatch = Regex("(?:yuzde\\s*(\\d{1,3})|(\\d{1,3})\\s*%)").find(norm)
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
        if (norm.contains("sessizden cikar") || norm.contains("sesi ac") && norm.contains("kapat")) {
            return LycusAction.VolumeMute(false)
        }
        if (norm.contains("ses") || norm.contains("sessiz") || norm.contains("volume")) {
            return when {
                norm.contains("kis") || norm.contains("azalt") || norm.contains("dusur") ||
                    norm.contains("sessiz") || norm.contains("down") || norm.contains("lower") ->
                    LycusAction.VolumeAdjust(-2)
                norm.contains("ac") || norm.contains("artir") || norm.contains("yukselt") ||
                    norm.contains("up") || norm.contains("louder") ->
                    LycusAction.VolumeAdjust(2)
                else -> LycusAction.OpenSettings(SettingsSection.SOUND)
            }
        }

        // 8. Brightness
        if (norm.contains("parlak") || norm.contains("bright")) {
            val num = Regex("(\\d{1,3})").find(norm)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(5, 100)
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

        // 10. Alarm
        if (norm.contains("alarm")) {
            val (hour, minute) = extractTime(norm) ?: return LycusAction.AskClarification("Alarmı saat kaça kurmamı istersiniz?")
            val label = if (norm.contains("sabah")) "Sabah Alarmı" else "Lycus Alarm"
            return LycusAction.SetAlarm(hour, minute, label)
        }

        // 11. Timer
        if (norm.contains("zamanlayici") || norm.contains("sayac") || norm.contains("kronometre") || norm.contains("timer")) {
            val seconds = extractDurationSeconds(norm) ?: return LycusAction.AskClarification("Kaç dakikalık zamanlayıcı başlatayım?")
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

        // 13. SMS Draft & Dialer (Sensitive -> requires confirmation!)
        if (norm.contains("mesaj") || norm.contains("sms")) {
            val msg = raw.replace(Regex("mesaj\\s+hazırla|mesaj\\s+yaz|mesaj\\s+gönder|mesaj\\s+gonder|sms\\s+at|sms\\s+gönder|sms", RegexOption.IGNORE_CASE), "").trim(' ', ',', ':')
            return LycusAction.PrepareSms(null, msg.ifBlank { "Merhaba" })
        }
        if (norm.contains(" ara") || norm.startsWith("ara ") || norm.contains("call ")) {
            val target = raw.replace(Regex("(?:numarasını|numarasini|kişisini|kisisini)?\\s*\\bara\\b|call", RegexOption.IGNORE_CASE), "").trim()
            if (target.isNotBlank() && !norm.contains("google") && !norm.contains("internet") && !norm.contains("harita")) {
                return LycusAction.OpenDialer(target)
            }
        }

        // 14. Maps & Navigation
        if (norm.contains("harita") || norm.contains("yol tarifi") || norm.contains("navigasyon") || norm.contains("maps")) {
            val query = raw.replace(Regex("haritada|haritalarda|yol tarifi|navigasyon|başlat|baslat|ara|aç|ac|open maps|navigate to", RegexOption.IGNORE_CASE), "").trim()
            val isNav = norm.contains("yol tarifi") || norm.contains("navigasyon") || norm.contains("navigate")
            return if (query.isNotBlank()) LycusAction.OpenMaps(query, navigate = isNav)
            else LycusAction.OpenApp("haritalar")
        }

        // 15. Web search
        if (norm.contains("google") || norm.contains("internette ara") || norm.contains("webde ara") || norm.startsWith("search ")) {
            val query = raw.replace(Regex("google'?da|internette|webde|ara|search for|search", RegexOption.IGNORE_CASE), "").trim()
            return if (query.isNotBlank()) LycusAction.WebSearch(query)
            else LycusAction.OpenApp("chrome")
        }

        // 16. Unit Conversion
        val unitMatch = Regex("(\\d+(?:[.,]\\d+)?)\\s*([a-zA-ZçğıöşüÇĞİÖŞÜ]+)\\s+(?:kaç|kac|to|in)\\s+([a-zA-ZçğıöşüÇĞİÖŞÜ]+)").find(raw.lowercase(trLocale))
        if (unitMatch != null) {
            val v = unitMatch.groupValues[1].replace(",", ".").toDoubleOrNull()
            val fromU = unitMatch.groupValues[2]
            val toU = unitMatch.groupValues[3]
            if (v != null && SafeMathEvaluator.convertUnit(v, fromU, toU) != null) {
                return LycusAction.ConvertUnit(v, fromU, toU)
            }
        }

        // 17. Math calculation
        if (norm.contains("kac eder") || norm.contains("hesapla") ||
            Regex("\\d+\\s*(?:[+\\-*/×÷]|arti|eksi|carpi|kere|bolu)\\s*\\d+").containsMatchIn(norm)
        ) {
            val expr = raw.replace(Regex("kaç eder|kac eder|hesapla|nedir|\\?", RegexOption.IGNORE_CASE), "").trim()
            if (SafeMathEvaluator.evaluate(expr) != null) {
                return LycusAction.Calculate(expr)
            }
        }

        // 18. Open application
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

    private fun stripTurkishAccusative(raw: String): String {
        val lower = raw.lowercase(trLocale).trim()
        val aliases = listOf(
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

    private fun extractTime(norm: String): Pair<Int, Int>? {
        val colonMatch = Regex("(\\d{1,2})[:.](\\d{2})").find(norm)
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
        val hourMatch = Regex("(\\d+)\\s*(?:saat|hour)").find(norm)
        val minMatch = Regex("(\\d+)\\s*(?:dakika|dk|min|minute)").find(norm)
        val secMatch = Regex("(\\d+)\\s*(?:saniye|sn|sec|second)").find(norm)
        var total = 0
        hourMatch?.groupValues?.get(1)?.toIntOrNull()?.let { total += it * 3600 }
        minMatch?.groupValues?.get(1)?.toIntOrNull()?.let { total += it * 60 }
        secMatch?.groupValues?.get(1)?.toIntOrNull()?.let { total += it }
        return if (total > 0) total else null
    }

    private fun hasSongQuery(norm: String): Boolean {
        val cleaned = norm.replace(Regex("sarki|sarkiyi|muzik|muzigi|cal|play|oynat"), "").trim()
        return cleaned.length > 2
    }

    private fun extractMusicQuery(raw: String): String? {
        val cleaned = raw
            .replace(Regex("spotify'?da|spotify'?ı|spotify'?i|spotify|youtube music'?te|youtube music|youtube'?da|şarkısını|sarkisini|şarkıyı|sarkiyi|çal|cal|oynat|play|aç|ac", RegexOption.IGNORE_CASE), "")
            .trim(' ', ',', ':')
        return cleaned.takeIf { it.length >= 2 }
    }
}
