package com.example

import com.example.ai.TurkishCommandParser
import com.example.domain.LycusAction
import com.example.domain.SettingsSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TurkishCommandParserTest {

    private val parser = TurkishCommandParser()

    @Test
    fun `parses multi-step music pause and flashlight on`() {
        val plan = parser.parse("Hey Lycus, müziği durdur ve feneri aç.")
        assertTrue(plan.wakeWordDetected)
        assertFalse(plan.needsCloudAi)
        assertEquals(
            listOf(LycusAction.MediaPause, LycusAction.FlashlightSet(true)),
            plan.actions
        )
    }

    @Test
    fun `parses triple-step command in exact order`() {
        val plan = parser.parse("Lycus, müziği durdur, feneri aç ve kamerayı aç.")
        assertEquals(
            listOf(
                LycusAction.MediaPause,
                LycusAction.FlashlightSet(true),
                LycusAction.OpenApp("kamera")
            ),
            plan.actions
        )
    }

    @Test
    fun `parses common Turkish phone and media commands`() {
        assertEquals(
            listOf(LycusAction.OpenApp("youtube")),
            parser.parse("Hey Lycus, YouTube'u aç.").actions
        )
        assertEquals(
            listOf(LycusAction.QueryBattery),
            parser.parse("Lycus, telefonun şarjı kaç?").actions
        )
        assertEquals(
            listOf(LycusAction.SetAlarm(7, 0, "Sabah Alarmı")),
            parser.parse("Lycus, yarın sabah saat 7'ye alarm kur.").actions
        )
        assertEquals(
            listOf(LycusAction.VolumeSetPercent(40)),
            parser.parse("Lycus, sesi yüzde 40 yap.").actions
        )
        assertEquals(
            listOf(LycusAction.MediaNext),
            parser.parse("Lycus, sonraki şarkıya geç.").actions
        )
        assertEquals(
            listOf(LycusAction.MediaPrevious),
            parser.parse("Lycus, önceki şarkıyı aç.").actions
        )
        assertEquals(
            listOf(LycusAction.MediaResume),
            parser.parse("Lycus, müziğe devam et.").actions
        )
        assertEquals(
            listOf(LycusAction.CancelOrStop),
            parser.parse("İptal et").actions
        )
        assertEquals(
            listOf(LycusAction.OpenSettings(SettingsSection.WIFI)),
            parser.parse("Wi-Fi ayarlarını aç").actions
        )
    }

    @Test
    fun `flags sensitive SMS and dialer actions for confirmation`() {
        val smsPlan = parser.parse("mesaj hazırla yarın geç kalacağım")
        assertTrue(smsPlan.actions.first().isSensitive)

        val dialPlan = parser.parse("Ahmet'i ara")
        assertTrue(dialPlan.actions.first().isSensitive)
    }

    @Test
    fun `explains restricted Android capabilities honestly`() {
        val shot = parser.parse("Lycus, ekran görüntüsü al.")
        assertTrue(shot.actions.first() is LycusAction.UnsupportedExplanation)

        val lock = parser.parse("ekranı kilitle")
        assertTrue(lock.actions.first() is LycusAction.UnsupportedExplanation)
    }

    @Test
    fun `routes complex open-ended question to cloud AI`() {
        val plan = parser.parse("Bana hafta sonu için güzel bir film önerir misin?")
        assertTrue(plan.needsCloudAi)
        assertTrue(plan.actions.isEmpty())
    }

    @Test
    fun `supports custom user command aliases`() {
        val aliases = mapOf("spor vakti" to "spotify aç ve sesi yüzde 80 yap")
        val plan = parser.parse("spor vakti", aliases)
        assertEquals(
            listOf(LycusAction.OpenApp("spotify"), LycusAction.VolumeSetPercent(80)),
            plan.actions
        )
    }

    @Test
    fun `parses study mode and morning routines`() {
        assertEquals(
            listOf(LycusAction.RunRoutine("morning")),
            parser.parse("Lycus, günaydın.").actions
        )
        assertEquals(
            listOf(LycusAction.RunRoutine("study")),
            parser.parse("Lycus, ders çalışma modunu başlat.").actions
        )
    }
}
