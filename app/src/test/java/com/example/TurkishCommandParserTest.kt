package com.example

import com.example.ai.TurkishCommandParser
import com.example.domain.IntentCategory
import com.example.domain.LycusAction
import com.example.domain.TextActionMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TurkishCommandParserTest {

    private val parser = TurkishCommandParser()

    @Test
    fun parsesMultiStepTurkishCommand() {
        val plan = parser.parse("Lycus, müziği durdur, feneri aç ve kamerayı aç.")
        assertTrue(plan.wakeWordDetected)
        assertFalse(plan.needsCloudAi)
        assertEquals(3, plan.actions.size)
        assertTrue(plan.actions[0] is LycusAction.MediaPause)
        assertEquals(LycusAction.FlashlightSet(true), plan.actions[1])
        assertEquals(LycusAction.OpenApp("kamera"), plan.actions[2])
    }

    @Test
    fun parsesWakePhraseLycusUyanWithGeminiDictation() {
        val plan = parser.parse("Lycus, uyan. Gemini'yi aç ve şu metni yaz: Bana modern bir uygulama tasarla.")
        assertTrue(plan.wakeWordDetected)
        assertFalse(plan.needsCloudAi)
        assertEquals(IntentCategory.APPLICATION_COMMAND, plan.intentCategory)
        assertEquals(1, plan.actions.size)
        val action = plan.actions[0] as LycusAction.OpenAppWithText
        assertEquals("gemini", action.appName)
        assertEquals("Bana modern bir uygulama tasarla.", action.text)
        assertEquals(TextActionMode.PREPARE_TEXT, action.mode)
    }

    @Test
    fun parsesDictationContainingDeviceKeywordsWithoutExecutingThem() {
        val plan = parser.parse("Gemini'yi aç ve şu metni yaz: feneri kapat ve alarm kur")
        assertEquals(1, plan.actions.size)
        val action = plan.actions[0] as LycusAction.OpenAppWithText
        assertEquals("feneri kapat ve alarm kur", action.text)
    }

    @Test
    fun routesNormalTurkishChatToConversation() {
        val plan = parser.parse("Merhaba, bugün nasılsın?")
        assertTrue(plan.needsCloudAi)
        assertEquals(IntentCategory.CONVERSATION, plan.intentCategory)
        assertTrue(plan.actions.isEmpty())
    }

    @Test
    fun parsesYouTubeSearchAndEmailCompose() {
        val yt = parser.parse("YouTube'da Kotlin Compose dersleri ara")
        assertFalse(yt.needsCloudAi)
        assertTrue(yt.actions.first() is LycusAction.YouTubeSearch)
        assertEquals("Kotlin Compose dersleri", (yt.actions.first() as LycusAction.YouTubeSearch).query)

        val mail = parser.parse("ali@example.com adresine e-posta hazırla: Toplantı saati güncellendi")
        assertFalse(mail.needsCloudAi)
        val emailAction = mail.actions.first() as LycusAction.PrepareEmail
        assertEquals("ali@example.com", emailAction.recipient)
        assertEquals("Toplantı saati güncellendi", emailAction.body)
    }

    @Test
    fun parsesSmsRecipientAndBodyHonestlyWithoutInventingMerhaba() {
        val full = parser.parse("Ahmet'e mesaj yaz: Yoldayım, 10 dakika sonra oradayım.")
        val sms = full.actions.first() as LycusAction.PrepareSms
        assertEquals("Ahmet", sms.recipient)
        assertEquals("Yoldayım, 10 dakika sonra oradayım.", sms.message)

        val missing = parser.parse("mesaj gönder")
        assertTrue(missing.actions.first() is LycusAction.AskClarification)

        val missingBody = parser.parse("Mehmet'e mesaj yaz")
        assertTrue(missingBody.actions.first() is LycusAction.AskClarification)
    }

    @Test
    fun parsesOpenSpotifyWithoutBogusSongQuery() {
        val plan = parser.parse("Spotify'ı aç")
        assertEquals(listOf(LycusAction.OpenApp("spotify")), plan.actions)
    }

    @Test
    fun parsesAlarmAndTimer() {
        val alarm = parser.parse("Saat 07:30'a alarm kur")
        assertEquals(LycusAction.SetAlarm(7, 30, "Lycus Alarm"), alarm.actions.first())

        val timer = parser.parse("15 dakika ders çalışma zamanlayıcısı başlat")
        assertEquals(LycusAction.StartTimer(900, "Ders Çalışma"), timer.actions.first())
    }

    @Test
    fun parsesVolumeAndBrightnessPercentages() {
        val vol = parser.parse("sesi yüzde 40 yap")
        assertEquals(LycusAction.VolumeSetPercent(40), vol.actions.first())

        val br = parser.parse("parlaklığı %75 yap")
        assertEquals(LycusAction.BrightnessSetPercent(75), br.actions.first())
    }

    @Test
    fun flagsRestrictedFeaturesHonestly() {
        val shot = parser.parse("ekran görüntüsü al")
        assertTrue(shot.actions.first() is LycusAction.UnsupportedExplanation)

        val lock = parser.parse("ekranı kilitle")
        assertTrue(lock.actions.first() is LycusAction.UnsupportedExplanation)
    }

    @Test
    fun parsesCancelAndMathAndUnitConversion() {
        assertEquals(LycusAction.CancelOrStop, parser.parse("dur").actions.first())
        assertEquals(LycusAction.Calculate("25×4"), parser.parse("25×4 kaç eder?").actions.first())
        assertTrue(parser.parse("5 km kaç metre").actions.first() is LycusAction.ConvertUnit)
    }

    @Test
    fun respectsCustomUserShortcutAliases() {
        val plan = parser.parse("oyun modu", mapOf("oyun modu" to "feneri kapat ve sesi yüzde 80 yap"))
        assertEquals(2, plan.actions.size)
        assertEquals(LycusAction.FlashlightSet(false), plan.actions[0])
        assertEquals(LycusAction.VolumeSetPercent(80), plan.actions[1])
    }

    @Test
    fun parsesAllNaturalNextTrackVariations() {
        val phrases = listOf(
            "Müziği ilerlet",
            "Müziği değiştir",
            "Sonraki şarkıya geç",
            "Bu şarkıyı geç",
            "Şarkıyı atla",
            "Başka şarkı çal",
            "Bir sonrakine geç",
            "Şarkıyı değiştir",
            "Sonrakini aç",
            "Geç bunu",
            "Sıradaki şarkı"
        )
        phrases.forEach { phrase ->
            val plan = parser.parse(phrase)
            assertEquals("Failed on: $phrase", LycusAction.MediaNext, plan.actions.firstOrNull())
        }
    }

    @Test
    fun distinguishesMediaSeekFromNextTrack() {
        assertEquals(LycusAction.MediaSeek(30), parser.parse("Şarkıyı 30 saniye ilerlet").actions.first())
        assertEquals(LycusAction.MediaSeek(30), parser.parse("otuz saniye ileri sar").actions.first())
        assertEquals(LycusAction.MediaSeek(-15), parser.parse("15 saniye geri sar").actions.first())
    }

    @Test
    fun parsesSpokenNumbersAndSubtleVolumeAndTimers() {
        assertEquals(LycusAction.VolumeSetPercent(40), parser.parse("sesi yüzde kırk yap").actions.first())
        assertEquals(LycusAction.VolumeAdjust(-1), parser.parse("sesi biraz kıs").actions.first())
        assertEquals(LycusAction.VolumeAdjust(1), parser.parse("sesi bir tık aç").actions.first())
        assertEquals(LycusAction.StartTimer(600, "Zamanlayıcı"), parser.parse("On dakikalık sayaç başlat.").actions.first())
    }

    @Test
    fun parsesWakeOnlyAsDinliyorumAndVoiceNavigationAndHelp() {
        val wakeOnly = parser.parse("Lycus, uyan.")
        assertTrue(wakeOnly.wakeWordDetected)
        assertEquals(LycusAction.AskClarification("Dinliyorum."), wakeOnly.actions.first())

        val wakeSys = parser.parse("Sistemi başlat.")
        assertTrue(wakeSys.wakeWordDetected)
        assertEquals(LycusAction.AskClarification("Dinliyorum."), wakeSys.actions.first())

        assertEquals(LycusAction.NavigateUi("settings"), parser.parse("ayarları aç").actions.first())
        assertEquals(LycusAction.NavigateUi("history"), parser.parse("geçmişi göster").actions.first())
        assertEquals(LycusAction.NavigateUi("diagnostics"), parser.parse("api ayarlarını aç").actions.first())
        assertEquals(LycusAction.NavigateUi("home"), parser.parse("geri dön").actions.first())

        assertEquals(LycusAction.VoiceHelp("capabilities"), parser.parse("neler yapabilirsin?").actions.first())
        assertEquals(LycusAction.VoiceHelp("mic_permission"), parser.parse("mikrofon izni var mı?").actions.first())
        assertEquals(LycusAction.VoiceHelp("connectivity"), parser.parse("bağlantı durumunu söyle").actions.first())
        assertEquals(LycusAction.VoiceHelp("why"), parser.parse("neden?").actions.first())
        assertEquals(LycusAction.VoiceHelp("repeat"), parser.parse("son komutu tekrar et").actions.first())
    }
}
