package com.example.platform

import com.example.ai.SafeMathEvaluator
import com.example.ai.WeatherService
import com.example.domain.ExecutionResult
import com.example.domain.LycusAction
import com.example.domain.PendingConfirmation

import com.example.domain.ContactLookupResult
import com.example.domain.TaskChannel
import com.example.platform.integration.AppIntegrationExecutor

class ActionExecutor(
    private val deviceController: DeviceController,
    private val mediaController: MediaController,
    private val weatherService: WeatherService,
    private val appIntegrationExecutor: AppIntegrationExecutor,
    private val onSaveNote: suspend (String) -> Unit,
    private val onReadNotes: suspend () -> List<String>,
    private val onAddShoppingItem: suspend (String) -> Unit,
    private val onReadShoppingList: suspend () -> List<String>,
    private val onClearShoppingList: suspend () -> Unit,
    private val onAddReminder: suspend (String, String?) -> Unit,
    private val onStartInAppTimer: (Int, String) -> Unit,
    private val onRunRoutine: suspend (String) -> String,
    private val defaultCityProvider: () -> String,
    private val onNavigateUi: (String) -> String = { "Ekran açılıyor." },
    private val onVoiceHelp: (String?) -> String = { "Size nasıl yardımcı olabilirim?" }
) {

    suspend fun execute(action: LycusAction, bypassConfirmation: Boolean = false): ExecutionResult {
        if (action.isSensitive && !bypassConfirmation) {
            // Check contact disambiguation BEFORE showing SMS confirmation
            if (action is LycusAction.PrepareSms && !action.recipient.isNullOrBlank() && !deviceController.isPhoneLike(action.recipient)) {
                when (val lookup = deviceController.lookupContactMatches(action.recipient)) {
                    is ContactLookupResult.MultipleMatches -> {
                        return ExecutionResult(
                            success = false,
                            spokenMessage = "'${action.recipient}' için ${lookup.matches.size} kişi bulundu. Lütfen aşağıdan doğru kişiyi seçin.",
                            stepTitle = "Kişi Seçimi Gerekli",
                            channel = TaskChannel.APP_INTEGRATION,
                            disambiguationMatches = lookup.matches,
                            smsPendingBody = action.message
                        )
                    }
                    ContactLookupResult.PermissionMissing -> {
                        return ExecutionResult(
                            success = false,
                            spokenMessage = "'${action.recipient}' kişisinin numarasını bulmak için Rehber izni gerekiyor. İsterseniz doğrudan telefon numarasıyla tekrar deneyebilirsiniz.",
                            stepTitle = "Rehber İzni Gerekli",
                            channel = TaskChannel.APP_INTEGRATION
                        )
                    }
                    ContactLookupResult.NotFound -> {
                        return ExecutionResult(
                            success = false,
                            spokenMessage = "Rehberde '${action.recipient}' adlı bir kişi bulunamadı.",
                            stepTitle = "Kişi Bulunamadı",
                            channel = TaskChannel.APP_INTEGRATION
                        )
                    }
                    is ContactLookupResult.SingleMatch -> {
                        val resolvedAction = action.copy(recipient = lookup.match.phoneNumber)
                        val confirmation = PendingConfirmation(
                            title = "SMS Taslağı Onayı",
                            description = "${lookup.match.displayName} (${lookup.match.phoneNumber}) kişisine şu taslak açılacak: \"${action.message.orEmpty()}\". Gönderimi siz onaylarsınız.",
                            confirmLabel = "Taslağı Aç",
                            action = resolvedAction
                        )
                        return ExecutionResult(
                            success = true,
                            spokenMessage = "${confirmation.title}: Devam etmem için ekrandan onaylayın.",
                            stepTitle = confirmation.title,
                            requiresConfirmation = confirmation,
                            channel = TaskChannel.VERIFICATION_FEEDBACK
                        )
                    }
                }
            }

            val confirmation = when (action) {
                is LycusAction.PrepareSms -> PendingConfirmation(
                    title = "SMS Taslağı Onayı",
                    description = buildString {
                        if (!action.recipient.isNullOrBlank()) append("Alıcı: ${action.recipient}\n")
                        append("Mesaj: \"${action.message.orEmpty()}\".\nGönderimi yalnızca siz onaylarsınız.")
                    },
                    confirmLabel = "Taslağı Aç",
                    action = action
                )
                is LycusAction.PrepareEmail -> PendingConfirmation(
                    title = "E-posta Taslağı Onayı",
                    description = buildString {
                        if (!action.recipient.isNullOrBlank()) append("Alıcı: ${action.recipient}\n")
                        append("Taslak e-posta uygulamasında açılacak; gönderimi siz onaylarsınız.")
                    },
                    confirmLabel = "Taslağı Aç",
                    action = action
                )
                is LycusAction.OpenDialer -> PendingConfirmation(
                    title = "Arama Ekranı Onayı",
                    description = "'${action.target}' için telefon arama ekranı açılacak.",
                    confirmLabel = "Arama Ekranını Aç",
                    action = action
                )
                is LycusAction.ClearShoppingList -> PendingConfirmation(
                    title = "Listeyi Temizleme Onayı",
                    description = "Alışveriş listenizdeki tüm öğeler silinecek. Emin misiniz?",
                    confirmLabel = "Tümünü Sil",
                    action = action
                )
                else -> null
            }
            if (confirmation != null) {
                return ExecutionResult(
                    success = true,
                    spokenMessage = "${confirmation.title}: Devam etmem için ekrandan onaylayın.",
                    stepTitle = confirmation.title,
                    requiresConfirmation = confirmation,
                    channel = TaskChannel.VERIFICATION_FEEDBACK
                )
            }
        }

        return when (action) {
            LycusAction.MediaPause -> {
                val msg = mediaController.pause()
                ExecutionResult(true, msg, "Müzik duraklatıldı", wasExplicitMediaStop = true)
            }
            LycusAction.MediaStop -> {
                val msg = mediaController.stop()
                ExecutionResult(true, msg, "Müzik durduruldu", wasExplicitMediaStop = true)
            }
            LycusAction.MediaResume -> {
                val msg = mediaController.resume()
                ExecutionResult(true, msg, "Müzik devam ettirildi")
            }
            LycusAction.MediaNext -> {
                val msg = mediaController.next()
                ExecutionResult(true, msg, "Sonraki şarkı")
            }
            LycusAction.MediaPrevious -> {
                val msg = mediaController.previous()
                ExecutionResult(true, msg, "Önceki şarkı")
            }
            is LycusAction.MediaSeek -> {
                val msg = mediaController.seekBy(action.deltaSeconds)
                val stepLabel = if (action.deltaSeconds >= 0) "+${action.deltaSeconds} sn sar" else "${action.deltaSeconds} sn sar"
                ExecutionResult(true, msg, stepLabel)
            }
            is LycusAction.MediaSearch -> {
                val msg = mediaController.searchAndPlay(action.query, action.appHint)
                ExecutionResult(true, msg, "Müzik arama: ${action.query}")
            }
            is LycusAction.VolumeSetPercent -> {
                val actual = mediaController.setVolumePercent(action.percent)
                ExecutionResult(true, "Medya sesi yüzde $actual yapıldı.", "Ses %$actual")
            }
            is LycusAction.VolumeAdjust -> {
                val actual = mediaController.adjustVolume(action.deltaSteps)
                val dir = if (action.deltaSteps >= 0) "artırıldı" else "kısıldı"
                ExecutionResult(true, "Ses $dir, şu an yüzde $actual.", "Ses %$actual")
            }
            is LycusAction.VolumeMute -> {
                mediaController.setMuted(action.mute)
                ExecutionResult(
                    true,
                    if (action.mute) "Medya sesi kapatıldı." else "Medya sesi açıldı.",
                    if (action.mute) "Sessize alındı" else "Ses açıldı"
                )
            }
            is LycusAction.BrightnessSetPercent -> {
                val (ok, msg) = deviceController.setBrightnessPercent(action.percent)
                ExecutionResult(ok, msg, "Parlaklık %${action.percent}")
            }
            is LycusAction.FlashlightSet -> {
                val (ok, msg) = deviceController.setFlashlight(action.enabled)
                ExecutionResult(ok, msg, if (action.enabled) "Fener açıldı" else "Fener kapatıldı")
            }
            is LycusAction.OpenApp -> {
                val (ok, msg) = deviceController.openApp(action.targetName)
                ExecutionResult(ok, msg, "Uygulama: ${action.targetName}")
            }
            is LycusAction.OpenSettings -> {
                val (ok, msg) = deviceController.openSettings(action.section)
                ExecutionResult(ok, msg, action.section.labelTr)
            }
            is LycusAction.SetDnd -> {
                val (ok, msg) = deviceController.setDoNotDisturb(action.enabled)
                ExecutionResult(ok, msg, if (action.enabled) "Rahatsız Etmeyin Açık" else "Rahatsız Etmeyin Kapalı")
            }
            is LycusAction.SetAlarm -> {
                val (ok, msg) = deviceController.setAlarm(action.hour, action.minute, action.label)
                ExecutionResult(ok, msg, "Alarm ${String.format("%02d:%02d", action.hour, action.minute)}")
            }
            is LycusAction.StartTimer -> {
                val label = action.label ?: "Zamanlayıcı"
                onStartInAppTimer(action.durationSeconds, label)
                val (_, _) = deviceController.startSystemTimer(action.durationSeconds, label)
                val mins = (action.durationSeconds / 60).coerceAtLeast(1)
                ExecutionResult(true, "$mins dakikalık $label başlatıldı.", "$label ($mins dk)")
            }
            LycusAction.QueryTime -> {
                val t = deviceController.getCurrentTimeText()
                ExecutionResult(true, "Şu an saat $t.", "Saat: $t")
            }
            LycusAction.QueryDate -> {
                val d = deviceController.getCurrentDateText()
                ExecutionResult(true, "Bugün $d.", d)
            }
            LycusAction.QueryBattery -> {
                val b = deviceController.getBatteryStatus()
                ExecutionResult(true, "Pil seviyesi yüzde ${b.percent}. ${b.chargingType}.", "Pil %${b.percent}")
            }
            LycusAction.QueryDeviceInfo -> {
                val info = deviceController.getDeviceInfoText()
                ExecutionResult(true, "Cihazınız: $info.", "Cihaz Bilgisi")
            }
            LycusAction.QueryWeather -> {
                val city = defaultCityProvider()
                val res = weatherService.getWeather(city)
                res.fold(
                    onSuccess = {
                        val temp = SafeMathEvaluator.formatNumber(it.temperatureC)
                        ExecutionResult(
                            true,
                            "${it.city} için hava ${it.conditionTr}, sıcaklık $temp derece.",
                            "${it.city} $temp°C"
                        )
                    },
                    onFailure = {
                        ExecutionResult(
                            false,
                            "Hava durumu şu anda alınamıyor. İnternet bağlantınızı kontrol edin.",
                            "Hava durumu alınamadı"
                        )
                    }
                )
            }
            is LycusAction.Calculate -> {
                val result = SafeMathEvaluator.evaluate(action.expression)
                if (result != null) {
                    val f = SafeMathEvaluator.formatNumber(result)
                    ExecutionResult(true, "Sonuç: $f.", "${action.expression} = $f")
                } else {
                    ExecutionResult(false, "Bu işlemi hesaplayamadım.", "Hesaplama hatası")
                }
            }
            is LycusAction.ConvertUnit -> {
                val converted = SafeMathEvaluator.convertUnit(action.value, action.fromUnit, action.toUnit)
                if (converted != null) {
                    val f = SafeMathEvaluator.formatNumber(converted.first)
                    ExecutionResult(true, "${SafeMathEvaluator.formatNumber(action.value)} ${action.fromUnit} yaklaşık $f ${converted.second}.", "$f ${converted.second}")
                } else {
                    ExecutionResult(false, "Bu birim dönüşümünü desteklemiyorum.", "Dönüşüm hatası")
                }
            }
            is LycusAction.SaveNote -> {
                onSaveNote(action.content)
                ExecutionResult(true, "Notunuz kaydedildi: ${action.content}", "Not kaydedildi")
            }
            LycusAction.ReadNotes -> {
                val notes = onReadNotes()
                if (notes.isEmpty()) {
                    ExecutionResult(true, "Henüz kayıtlı bir notunuz yok.", "Not yok")
                } else {
                    ExecutionResult(true, "Son notlarınız: ${notes.take(3).joinToString(". ")}.", "${notes.size} not")
                }
            }
            is LycusAction.AddShoppingItem -> {
                onAddShoppingItem(action.item)
                ExecutionResult(true, "${action.item} alışveriş listesine eklendi.", "Listeye eklendi")
            }
            LycusAction.ReadShoppingList -> {
                val items = onReadShoppingList()
                if (items.isEmpty()) {
                    ExecutionResult(true, "Alışveriş listeniz boş.", "Liste boş")
                } else {
                    ExecutionResult(true, "Alışveriş listenizde şunlar var: ${items.joinToString(", ")}.", "${items.size} öğe")
                }
            }
            LycusAction.ClearShoppingList -> {
                onClearShoppingList()
                ExecutionResult(true, "Alışveriş listeniz temizlendi.", "Liste temizlendi")
            }
            is LycusAction.AddReminder -> {
                onAddReminder(action.title, action.timeHint)
                ExecutionResult(true, "Hatırlatıcı eklendi: ${action.title}.", "Hatırlatıcı eklendi")
            }
            is LycusAction.CreateCalendarEvent -> {
                val (ok, msg) = deviceController.createCalendarEvent(action.title)
                ExecutionResult(ok, msg, "Takvim etkinliği")
            }
            is LycusAction.WebSearch -> {
                val (ok, msg) = deviceController.webSearch(action.query)
                ExecutionResult(ok, msg, "Web arama")
            }
            is LycusAction.OpenMaps -> {
                val (ok, msg) = deviceController.openMaps(action.query, action.navigate)
                ExecutionResult(ok, msg, if (action.navigate) "Navigasyon" else "Harita")
            }
            is LycusAction.PrepareSms -> {
                val (ok, msg) = deviceController.openSmsDraft(action.recipient, action.message)
                ExecutionResult(ok, msg, "SMS Taslağı", channel = TaskChannel.APP_INTEGRATION)
            }
            is LycusAction.OpenDialer -> {
                val (ok, msg) = deviceController.openDialer(action.target)
                ExecutionResult(ok, msg, "Arama Ekranı", channel = TaskChannel.APP_INTEGRATION)
            }
            is LycusAction.YouTubeSearch -> {
                appIntegrationExecutor.openYouTubeSearch(action.query)
            }
            is LycusAction.PrepareEmail -> {
                appIntegrationExecutor.openEmailDraft(action.recipient, action.subject, action.body)
            }
            is LycusAction.OpenAppWithText -> {
                appIntegrationExecutor.openAppWithPreparedText(action.appName, action.text, action.mode)
            }
            is LycusAction.RunRoutine -> {
                val summary = onRunRoutine(action.routineKey)
                ExecutionResult(true, summary, "Rutin: ${action.routineKey}")
            }
            is LycusAction.NavigateUi -> {
                val msg = onNavigateUi(action.destination)
                ExecutionResult(true, msg, "Sayfa: ${action.destination}", channel = TaskChannel.VERIFICATION_FEEDBACK)
            }
            is LycusAction.VoiceHelp -> {
                val msg = onVoiceHelp(action.topic)
                ExecutionResult(true, msg, "Yardım / Bilgi", channel = TaskChannel.VERIFICATION_FEEDBACK)
            }
            LycusAction.CancelOrStop -> {
                ExecutionResult(true, "Tamam, durdurdum.", "İptal edildi")
            }
            is LycusAction.AskClarification -> {
                ExecutionResult(true, action.question, "Açıklama istendi")
            }
            is LycusAction.UnsupportedExplanation -> {
                val text = buildString {
                    append(action.explanation)
                    if (!action.alternativeAction.isNullOrBlank()) {
                        append(" ")
                        append(action.alternativeAction)
                    }
                }
                ExecutionResult(false, text, "Kısıtlı Özellik: ${action.feature}")
            }
            is LycusAction.GeneralAnswer -> {
                ExecutionResult(true, action.text, "Yanıt")
            }
        }
    }
}
