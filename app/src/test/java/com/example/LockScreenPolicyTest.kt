package com.example

import com.example.domain.LockScreenSafety
import com.example.domain.LycusAction
import com.example.domain.SettingsSection
import com.example.platform.LockScreenCommandPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LockScreenPolicyTest {

    @Test
    fun safeCommandsAreAllowedWhenLocked() {
        val safeActions = listOf(
            LycusAction.QueryTime,
            LycusAction.QueryBattery,
            LycusAction.FlashlightSet(true),
            LycusAction.FlashlightSet(false),
            LycusAction.MediaPause,
            LycusAction.MediaNext,
            LycusAction.MediaPrevious,
            LycusAction.MediaSeek(30),
            LycusAction.VolumeAdjust(-1),
            LycusAction.StartTimer(600, "Zamanlayıcı"),
            LycusAction.CancelOrStop,
            LycusAction.VoiceHelp("capabilities")
        )
        safeActions.forEach { action ->
            assertEquals("Expected safe: $action", LockScreenSafety.ALLOWED_WHEN_LOCKED, LockScreenCommandPolicy.classify(action))
            assertTrue(LockScreenCommandPolicy.isAllowedWhileLocked(action, lockScreenCommandsEnabled = true))
            assertFalse("Disabled setting must block $action", LockScreenCommandPolicy.isAllowedWhileLocked(action, lockScreenCommandsEnabled = false))
        }
    }

    @Test
    fun sensitiveActionsAlwaysRequireUnlock() {
        val sensitiveActions = listOf(
            LycusAction.ReadNotes,
            LycusAction.SaveNote("Gizli not"),
            LycusAction.PrepareSms("Ahmet", "Merhaba"),
            LycusAction.PrepareEmail("a@b.com", "Konu", "Gövde"),
            LycusAction.OpenDialer("Ahmet"),
            LycusAction.OpenApp("whatsapp"),
            LycusAction.OpenAppWithText("gemini", "test"),
            LycusAction.OpenSettings(SettingsSection.WIFI),
            LycusAction.NavigateUi("history"),
            LycusAction.ReadShoppingList,
            LycusAction.CreateCalendarEvent("Toplantı"),
            LycusAction.RunRoutine("morning"),
            LycusAction.GeneralAnswer("Özel yanıt")
        )
        sensitiveActions.forEach { action ->
            assertEquals("Expected unlock required: $action", LockScreenSafety.REQUIRES_UNLOCK, LockScreenCommandPolicy.classify(action))
            assertFalse(LockScreenCommandPolicy.isAllowedWhileLocked(action, lockScreenCommandsEnabled = true))
        }
    }

    @Test
    fun exactTurkishUnlockPromptMatchesRequirement() {
        assertEquals(
            "Bu işlem için telefonun kilidini açman gerekiyor.",
            LockScreenCommandPolicy.UNLOCK_REQUIRED_MESSAGE_TR
        )
    }
}
