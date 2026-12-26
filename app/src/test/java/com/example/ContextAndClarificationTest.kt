package com.example

import com.example.ai.TurkishCommandParser
import com.example.domain.ConversationContext
import com.example.domain.LycusAction
import com.example.domain.PendingClarification
import com.example.domain.TextActionMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContextAndClarificationTest {

    private val parser = TurkishCommandParser()

    @Test
    fun alarmClarificationFlowWithSpokenHourAndPeriod() {
        val initial = parser.parse("Alarm kur")
        val pending = parser.inferPendingClarification(initial)
        assertTrue(pending is PendingClarification.WaitingForAlarmTime)

        val ctx1 = ConversationContext(pendingClarification = pending)
        val afterHour = parser.parseWithContext("Yedi", ctx1)
        assertTrue(afterHour.actions.first() is LycusAction.AskClarification)

        val pendingPeriod = parser.inferPendingClarification(afterHour)
        assertTrue(pendingPeriod is PendingClarification.WaitingForAmbiguousAlarmPeriod)

        val ctx2 = ConversationContext(pendingClarification = pendingPeriod)
        val finalAlarm = parser.parseWithContext("Sabah", ctx2)
        assertEquals(LycusAction.SetAlarm(7, 0, "Sabah Alarmı"), finalAlarm.actions.first())
    }

    @Test
    fun smsMultiTurnClarificationFlow() {
        val initial = parser.parse("Mesaj gönder")
        val pendingRecipient = parser.inferPendingClarification(initial)
        assertTrue(pendingRecipient is PendingClarification.WaitingForSmsRecipient)

        val ctx1 = ConversationContext(pendingClarification = pendingRecipient)
        val afterRecipient = parser.parseWithContext("Ahmet'e", ctx1)
        val pendingBody = parser.inferPendingClarification(afterRecipient)
        assertTrue(pendingBody is PendingClarification.WaitingForSmsBody)

        val ctx2 = ConversationContext(pendingClarification = pendingBody)
        val finalSms = parser.parseWithContext("Yoldayım", ctx2)
        assertEquals(LycusAction.PrepareSms("Ahmet", "Yoldayım"), finalSms.actions.first())
    }

    @Test
    fun resolvesFollowUpAppContextAndCorrections() {
        val ctxApp = ConversationContext(lastAppOpened = "gemini")
        val followWrite = parser.parseWithContext("Oraya şunu yaz: Yeni bir plan hazırla", ctxApp)
        assertEquals(
            LycusAction.OpenAppWithText("gemini", "Yeni bir plan hazırla", TextActionMode.PREPARE_TEXT),
            followWrite.actions.first()
        )

        val ctxFlash = ConversationContext(lastAction = LycusAction.FlashlightSet(true))
        assertEquals(
            LycusAction.FlashlightSet(false),
            parser.parseWithContext("Hayır, kapat", ctxFlash).actions.first()
        )

        val ctxNext = ConversationContext(lastAction = LycusAction.MediaNext)
        assertEquals(
            LycusAction.MediaPrevious,
            parser.parseWithContext("Hayır, önceki şarkıya dön", ctxNext).actions.first()
        )
        assertEquals(
            LycusAction.MediaPrevious,
            parser.parseWithContext("geri al", ctxNext).actions.first()
        )

        val ctxVol = ConversationContext(lastAction = LycusAction.VolumeAdjust(-1))
        assertEquals(
            LycusAction.VolumeAdjust(-1),
            parser.parseWithContext("biraz daha kıs", ctxVol).actions.first()
        )
    }

    @Test
    fun negationSafetyPreventsAccidentalExecution() {
        val negateFlash = parser.parse("Feneri açma.")
        assertTrue(negateFlash.actions.first() is LycusAction.GeneralAnswer)

        val negateSms = parser.parse("Mesajı gönderme.")
        assertTrue(negateSms.actions.first() is LycusAction.GeneralAnswer)

        val negateMusic = parser.parse("Müziği kapatma.")
        assertTrue(negateMusic.actions.first() is LycusAction.GeneralAnswer)
    }
}
