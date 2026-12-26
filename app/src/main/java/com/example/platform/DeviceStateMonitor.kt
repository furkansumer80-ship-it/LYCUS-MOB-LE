package com.example.platform

import android.app.Activity
import android.app.KeyguardManager
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import com.example.domain.DeviceActivationState
import com.example.voice.LycusVoiceInteractionService

/**
 * Inspects real device lock, screen interactivity, and default digital assistant role
 * using documented Android APIs (KeyguardManager, PowerManager, RoleManager).
 */
class DeviceStateMonitor(private val context: Context) {

    private val keyguardManager =
        context.applicationContext.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    private val powerManager =
        context.applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager

    fun isDeviceLocked(): Boolean {
        return try {
            keyguardManager?.isKeyguardLocked == true || keyguardManager?.isDeviceLocked == true
        } catch (_: Exception) {
            false
        }
    }

    fun isScreenInteractive(): Boolean {
        return try {
            powerManager?.isInteractive == true
        } catch (_: Exception) {
            true
        }
    }

    fun isDefaultAssistant(): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val roleManager = context.getSystemService(RoleManager::class.java)
                if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) {
                    if (roleManager.isRoleHeld(RoleManager.ROLE_ASSISTANT)) return true
                }
            }
            val currentAssistant = Settings.Secure.getString(
                context.contentResolver,
                "voice_interaction_service"
            )
            val expected = ComponentName(context, LycusVoiceInteractionService::class.java).flattenToString()
            currentAssistant == expected ||
                currentAssistant?.startsWith("${context.packageName}/") == true
        } catch (_: Exception) {
            false
        }
    }

    fun computeActivationState(
        appInForeground: Boolean,
        hasMicPermission: Boolean,
        wakeEnabled: Boolean
    ): DeviceActivationState {
        if (!hasMicPermission) return DeviceActivationState.PERMISSION_UNAVAILABLE
        val locked = isDeviceLocked()
        val interactive = isScreenInteractive()
        return when {
            locked && !interactive -> DeviceActivationState.LOCKED_SCREEN_OFF
            locked && interactive -> DeviceActivationState.LOCKED_SCREEN_ON
            !appInForeground && !wakeEnabled -> DeviceActivationState.WAKE_LISTENER_DISABLED
            !appInForeground -> DeviceActivationState.UNLOCKED_BACKGROUNDED
            else -> DeviceActivationState.UNLOCKED_VISIBLE
        }
    }

    fun requestUnlockForPendingAction(
        activity: Activity,
        onUnlocked: () -> Unit,
        onCancelledOrFailed: () -> Unit
    ) {
        val km = keyguardManager
        if (km == null || !km.isKeyguardLocked) {
            onUnlocked()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            km.requestDismissKeyguard(activity, object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() {
                    onUnlocked()
                }

                override fun onDismissCancelled() {
                    onCancelledOrFailed()
                }

                override fun onDismissError() {
                    onCancelledOrFailed()
                }
            })
        } else {
            onCancelledOrFailed()
        }
    }
}
