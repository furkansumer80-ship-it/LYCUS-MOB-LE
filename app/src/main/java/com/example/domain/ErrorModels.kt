package com.example.domain

enum class ErrorCategory(val labelTr: String) {
    NETWORK_OFFLINE("İnternet Yok"),
    DNS_OR_HOST("Sunucuya Ulaşılamıyor"),
    TLS_ERROR("Güvenli Bağlantı Hatası"),
    TIMEOUT("Zaman Aşımı"),
    APP_CHECK_DENIED("App Check / Yetki Reddi"),
    AUTH_FAILED("Kimlik Doğrulama Hatası"),
    RATE_LIMITED("İstek Sınırı Aşıldı"),
    BAD_REQUEST("Geçersiz İstek"),
    MODEL_NOT_FOUND("Model Bulunamadı"),
    SERVER_ERROR("Sunucu Hatası"),
    INVALID_RESPONSE("Geçersiz Yanıt Formatı"),
    EMPTY_RESPONSE("Boş Yanıt"),
    CANCELLED("İptal Edildi"),
    CONFIGURATION("Yapılandırma Eksik"),
    PERMISSION_REQUIRED("İzin Gerekli"),
    MESSAGING("Mesajlaşma Hatası"),
    VOICE_ENGINE("Ses Motoru Hatası"),
    UNKNOWN("Bilinmeyen Hata")
}

data class LycusError(
    val category: ErrorCategory,
    val userMessageTr: String,
    val technicalCode: String,
    val isTransient: Boolean,
    val recoveryHintTr: String? = null,
    val correlationId: String = ""
)

enum class ConnectionTestStatus {
    IDLE,
    TESTING,
    SUCCESS,
    FAILED
}

data class ConnectionTestResult(
    val status: ConnectionTestStatus = ConnectionTestStatus.IDLE,
    val messageTr: String = "Henüz test edilmedi.",
    val latencyMs: Long? = null,
    val error: LycusError? = null,
    val testedAtMs: Long? = null
)

enum class WakeWordState(val labelTr: String) {
    DISABLED("Kapalı"),
    ARMED("Hazır — 'Lycus, uyan' bekleniyor"),
    WAKE_DETECTED("Uyandırma algılandı"),
    LISTENING("Komut dinleniyor"),
    PROCESSING("İşleniyor"),
    SPEAKING("Yanıtlanıyor"),
    COOLDOWN("Bekleme süresi"),
    ERROR("Hata")
}

enum class VoiceEngineState(val labelTr: String) {
    IDLE("Hazır"),
    READY("Konuşmaya Hazır"),
    LISTENING("Dinliyor"),
    RECOGNIZING("Tanınıyor"),
    PROCESSING("İşleniyor"),
    SPEAKING("Yanıtlıyor"),
    RECOVERING("Yeniden Başlatılıyor"),
    PERMISSION_REQUIRED("İzin Gerekli"),
    UNAVAILABLE("Servis Kullanılamıyor"),
    CANCELLED("İptal Edildi"),
    ERROR("Hata")
}
