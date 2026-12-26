package com.example.voice

import android.service.voice.VoiceInteractionService

/**
 * Documented Android VoiceInteractionService entry point.
 * Allows the user to select Lycus as the device's default digital assistant
 * in Android Settings / RoleManager.ROLE_ASSISTANT.
 *
 * Note: Always-on DSP hotword detection requires a privileged OEM/system-signed
 * AlwaysOnHotwordDetector enrollment; third-party apps must not claim or bypass
 * hardware hotword restrictions.
 */
class LycusVoiceInteractionService : VoiceInteractionService() {

    companion object {
        @Volatile
        var isBoundBySystem: Boolean = false
            private set
    }

    override fun onReady() {
        super.onReady()
        isBoundBySystem = true
    }

    override fun onShutdown() {
        isBoundBySystem = false
        super.onShutdown()
    }
}
