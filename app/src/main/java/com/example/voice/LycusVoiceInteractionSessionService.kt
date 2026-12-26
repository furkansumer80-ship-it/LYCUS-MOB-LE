package com.example.voice

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import com.example.MainActivity

/**
 * Documented VoiceInteractionSessionService launched when the user triggers
 * the system assistant gesture/button (including from the lock screen if enabled).
 * Never exposes private conversations, contacts, or message content on the lock screen.
 */
class LycusVoiceInteractionSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession {
        return LycusVoiceInteractionSession(this)
    }
}

private class LycusVoiceInteractionSession(
    private val serviceContext: Context
) : VoiceInteractionSession(serviceContext) {

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        val km = serviceContext.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val isLocked = try {
            km?.isKeyguardLocked == true || km?.isDeviceLocked == true
        } catch (_: Exception) {
            false
        }

        val launchIntent = Intent(serviceContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_START_LISTENING, true)
            putExtra(MainActivity.EXTRA_WAKE_PHRASE, "Sistem Asistanı")
            putExtra(MainActivity.EXTRA_LOCK_SCREEN_WAKE, isLocked)
        }
        try {
            serviceContext.startActivity(launchIntent)
        } catch (_: Exception) {
            // System may block background launch in restricted states; user sees prompt on next open.
        }
        hide()
    }
}
