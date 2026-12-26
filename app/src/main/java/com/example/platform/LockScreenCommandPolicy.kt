package com.example.platform

import com.example.domain.LockScreenSafety
import com.example.domain.LycusAction

/**
 * Section 39.4 — Authoritative lock-screen command safety policy.
 * Voice recognition alone is never treated as biometric/device authentication.
 */
object LockScreenCommandPolicy {

    const val UNLOCK_REQUIRED_MESSAGE_TR = "Bu işlem için telefonun kilidini açman gerekiyor."

    fun classify(action: LycusAction): LockScreenSafety {
        return when (action) {
            // Safe non-sensitive commands allowed while locked (subject to user setting & permissions)
            LycusAction.QueryTime,
            LycusAction.QueryDate,
            LycusAction.QueryBattery,
            LycusAction.QueryDeviceInfo,
            is LycusAction.FlashlightSet,
            LycusAction.MediaPause,
            LycusAction.MediaStop,
            LycusAction.MediaResume,
            LycusAction.MediaNext,
            LycusAction.MediaPrevious,
            is LycusAction.MediaSeek,
            is LycusAction.VolumeAdjust,
            is LycusAction.VolumeSetPercent,
            is LycusAction.VolumeMute,
            is LycusAction.StartTimer,
            LycusAction.CancelOrStop,
            is LycusAction.AskClarification,
            is LycusAction.UnsupportedExplanation,
            is LycusAction.VoiceHelp -> LockScreenSafety.ALLOWED_WHEN_LOCKED

            // Sensitive / private / app-opening commands ALWAYS require device unlock
            LycusAction.ReadNotes,
            is LycusAction.SaveNote,
            LycusAction.ReadShoppingList,
            is LycusAction.AddShoppingItem,
            LycusAction.ClearShoppingList,
            is LycusAction.AddReminder,
            is LycusAction.CreateCalendarEvent,
            is LycusAction.PrepareSms,
            is LycusAction.PrepareEmail,
            is LycusAction.OpenDialer,
            is LycusAction.OpenApp,
            is LycusAction.OpenAppWithText,
            is LycusAction.YouTubeSearch,
            is LycusAction.WebSearch,
            is LycusAction.OpenMaps,
            is LycusAction.OpenSettings,
            is LycusAction.SetDnd,
            is LycusAction.BrightnessSetPercent,
            is LycusAction.SetAlarm,
            is LycusAction.RunRoutine,
            is LycusAction.NavigateUi,
            is LycusAction.MediaSearch,
            LycusAction.QueryWeather,
            is LycusAction.Calculate,
            is LycusAction.ConvertUnit,
            is LycusAction.GeneralAnswer -> LockScreenSafety.REQUIRES_UNLOCK
        }
    }

    fun isAllowedWhileLocked(action: LycusAction, lockScreenCommandsEnabled: Boolean): Boolean {
        if (!lockScreenCommandsEnabled) return false
        return classify(action) == LockScreenSafety.ALLOWED_WHEN_LOCKED
    }
}
