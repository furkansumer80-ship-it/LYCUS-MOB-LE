package com.example.platform

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.MediaStore
import android.view.KeyEvent
import com.example.domain.MusicStatus

class MediaController(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var focusRequest: AudioFocusRequest? = null
    private var wasPlayingBeforeInteraction = false

    fun getMusicStatus(): MusicStatus {
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val percent = ((current.toFloat() / max.toFloat()) * 100f).toInt().coerceIn(0, 100)
        val isMuted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            audioManager.isStreamMute(AudioManager.STREAM_MUSIC) || current == 0
        } else {
            current == 0
        }

        val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val btConnected = devices.any {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && (
                    it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                        it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
                    ))
        }
        val headsetConnected = devices.any {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }

        val route = when {
            btConnected -> "Bluetooth Kulaklık / Hoparlör"
            headsetConnected -> "Kablolu Kulaklık"
            else -> "Telefon Hoparlörü"
        }

        return MusicStatus(
            isMusicActive = audioManager.isMusicActive,
            volumePercent = percent,
            isMuted = isMuted,
            outputRoute = route,
            isBluetoothConnected = btConnected,
            isHeadsetConnected = headsetConnected
        )
    }

    fun requestDuckingForVoice(): Boolean {
        wasPlayingBeforeInteraction = audioManager.isMusicActive
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(attrs)
                    .setAcceptsDelayedFocusGain(false)
                    .build()
                focusRequest = req
                audioManager.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            } else {
                @Suppress("DEPRECATION")
                audioManager.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            }
        } catch (_: Exception) {
            false
        }
    }

    fun releaseVoiceFocus(explicitStopRequested: Boolean, shouldAutoResume: Boolean) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
                focusRequest = null
            } else {
                @Suppress("DEPRECATION")
                audioManager.abandonAudioFocus(null)
            }
            if (!explicitStopRequested && shouldAutoResume && wasPlayingBeforeInteraction && !audioManager.isMusicActive) {
                // Only nudge playback back if we paused/ducked and the user did NOT ask to stop music.
                dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)
            }
        } catch (_: Exception) {
            // Safely ignore platform focus errors
        } finally {
            wasPlayingBeforeInteraction = false
        }
    }

    fun pause(): String {
        val sent = dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PAUSE)
        return if (sent) {
            if (audioManager.isMusicActive) "Müzik duraklatma komutu aktif uygulamaya gönderildi."
            else "Duraklatma komutu gönderildi."
        } else {
            "Şu anda medya kontrolünü destekleyen bir oturum bulunamadı."
        }
    }

    fun resume(): String {
        val sent = dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)
        return if (sent) "Müzik devam ettirme komutu gönderildi."
        else "Aktif bir müzik uygulaması bulunamadı. İsterseniz Spotify'ı açabilirim."
    }

    fun stop(): String {
        dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_STOP)
        return "Müzik durduruldu."
    }

    fun next(): String {
        dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        return "Sonraki şarkıya geçildi."
    }

    fun previous(): String {
        dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        return "Önceki şarkıya geçildi."
    }

    fun seekBy(deltaSeconds: Int): String {
        val key = if (deltaSeconds >= 0) KeyEvent.KEYCODE_MEDIA_FAST_FORWARD else KeyEvent.KEYCODE_MEDIA_REWIND
        val sent = dispatchMediaKey(key)
        val absSec = kotlin.math.abs(deltaSeconds)
        return if (sent) {
            if (deltaSeconds >= 0) "Aktif oynatıcıya ileri sarma ($absSec sn) komutu gönderildi. Bazı uygulamalar sabit aralıkla sarabilir."
            else "Aktif oynatıcıya geri sarma ($absSec sn) komutu gönderildi."
        } else {
            "Aktif medya oynatıcıda sarma desteklenmiyor."
        }
    }

    fun setVolumePercent(percent: Int): Int {
        val clamped = percent.coerceIn(0, 100)
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = ((clamped / 100f) * max).toInt().coerceIn(0, max)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
        return ((target.toFloat() / max.toFloat()) * 100f).toInt()
    }

    fun adjustVolume(deltaSteps: Int): Int {
        val direction = if (deltaSteps >= 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
        val count = kotlin.math.abs(deltaSteps).coerceIn(1, 5)
        repeat(count) {
            audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
        }
        return getMusicStatus().volumePercent
    }

    fun setMuted(mute: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            audioManager.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                if (mute) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE,
                AudioManager.FLAG_SHOW_UI
            )
        } else {
            @Suppress("DEPRECATION")
            audioManager.setStreamMute(AudioManager.STREAM_MUSIC, mute)
        }
    }

    fun searchAndPlay(query: String, appHint: String? = null): String {
        return try {
            val intent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
                putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
                putExtra(android.app.SearchManager.QUERY, query)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (appHint?.contains("spotify", ignoreCase = true) == true) {
                    setPackage("com.spotify.music")
                } else if (appHint?.contains("youtube", ignoreCase = true) == true) {
                    setPackage("com.google.android.apps.youtube.music")
                }
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                "$query için müzik uygulaması açıldı."
            } else {
                // Fallback to Spotify or YouTube search deep link
                val encoded = Uri.encode(query)
                val webIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://open.spotify.com/search/$encoded")
                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                context.startActivity(webIntent)
                "$query için müzik arama bağlantısı açıldı."
            }
        } catch (_: Exception) {
            "Müzik araması başlatılamadı."
        }
    }

    private fun dispatchMediaKey(keyCode: Int): Boolean {
        return try {
            val eventTime = SystemClock.uptimeMillis()
            audioManager.dispatchMediaKeyEvent(KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0))
            audioManager.dispatchMediaKeyEvent(KeyEvent(eventTime, eventTime, KeyEvent.ACTION_UP, keyCode, 0))
            true
        } catch (_: Exception) {
            false
        }
    }
}
