package com.example.domain

/**
 * Explicit Section 39.5 device & activation state representation.
 * Never assume the phone stays unlocked across an entire task.
 */
enum class DeviceActivationState(val labelTr: String) {
    UNLOCKED_VISIBLE("Kilit açık • Lycus ekranda"),
    UNLOCKED_BACKGROUNDED("Kilit açık • Arka planda"),
    LOCKED_SCREEN_ON("Kilitli • Ekran açık"),
    LOCKED_SCREEN_OFF("Kilitli • Ekran kapalı"),
    WAKE_LISTENER_DISABLED("Uyandırma dinleyicisi kapalı"),
    PERMISSION_UNAVAILABLE("Mikrofon izni yok"),
    AUTHENTICATION_REQUIRED("Kilit açma onayı gerekiyor"),
    SYSTEM_RESTRICTED("Sistem tarafından kısıtlı"),
    FORCE_STOPPED_OR_UNAVAILABLE("Servis durduruldu / kullanılamıyor")
}

/**
 * Section 04 hands-free conversation modes.
 */
enum class ConversationMode(val titleTr: String, val subtitleTr: String) {
    FOLLOW_UP_LISTENING(
        "Takip Dinleme (Önerilen)",
        "Yanıttan sonra kısa süre sonraki komutu bekler; her seferinde 'Lycus' demek gerekmez."
    ),
    SINGLE_COMMAND(
        "Tek Komut Modu",
        "Bir komut çalıştırıp beklemeye döner."
    ),
    CONTINUOUS_SESSION(
        "Kesintisiz Oturum",
        "Açıkken siz 'dur' veya 'kapat' diyene kadar konuşmayı sürdürür."
    )
}

/**
 * Section 39.4 lock-screen command classification.
 */
enum class LockScreenSafety {
    ALLOWED_WHEN_LOCKED,
    REQUIRES_UNLOCK
}

/**
 * Active pending clarification state (Section 18).
 */
sealed interface PendingClarification {
    data class WaitingForAlarmTime(val createdAtMs: Long = System.currentTimeMillis()) : PendingClarification
    data class WaitingForSmsRecipient(val message: String? = null, val createdAtMs: Long = System.currentTimeMillis()) : PendingClarification
    data class WaitingForSmsBody(val recipient: String, val createdAtMs: Long = System.currentTimeMillis()) : PendingClarification
    data class WaitingForAmbiguousAlarmPeriod(val hour: Int, val minute: Int, val createdAtMs: Long = System.currentTimeMillis()) : PendingClarification
    data class WaitingForAppName(val createdAtMs: Long = System.currentTimeMillis()) : PendingClarification
    data class WaitingForSearchQuery(val appName: String, val createdAtMs: Long = System.currentTimeMillis()) : PendingClarification
}

/**
 * Short-lived interaction context for natural follow-up commands and corrections (Section 09).
 */
data class ConversationContext(
    val lastAppOpened: String? = null,
    val lastAction: LycusAction? = null,
    val lastIntentCategory: IntentCategory = IntentCategory.UNKNOWN,
    val lastAiReply: String? = null,
    val lastErrorSummary: String? = null,
    val lastCommandText: String? = null,
    val pendingClarification: PendingClarification? = null,
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    fun isFresh(nowMs: Long = System.currentTimeMillis(), ttlMs: Long = 90_000L): Boolean =
        (nowMs - updatedAtMs) <= ttlMs

    fun isClarificationFresh(nowMs: Long = System.currentTimeMillis(), ttlMs: Long = 45_000L): Boolean {
        val created = when (val c = pendingClarification) {
            is PendingClarification.WaitingForAlarmTime -> c.createdAtMs
            is PendingClarification.WaitingForSmsRecipient -> c.createdAtMs
            is PendingClarification.WaitingForSmsBody -> c.createdAtMs
            is PendingClarification.WaitingForAmbiguousAlarmPeriod -> c.createdAtMs
            is PendingClarification.WaitingForAppName -> c.createdAtMs
            is PendingClarification.WaitingForSearchQuery -> c.createdAtMs
            null -> return false
        }
        return (nowMs - created) <= ttlMs
    }
}
