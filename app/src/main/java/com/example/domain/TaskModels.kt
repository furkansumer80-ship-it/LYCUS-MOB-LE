package com.example.domain

enum class TaskChannel(
    val index: Int,
    val titleTr: String,
    val shortLabelTr: String
) {
    VOICE_INPUT(0, "Ses Girişi", "SES"),
    COMMAND_INTERPRETATION(1, "Komut Yorumlama", "ALGI"),
    TASK_PLANNING(2, "Görev Planlama", "PLAN"),
    APP_INTEGRATION(3, "Uygulama Entegrasyonu", "UYG"),
    DEVICE_MEDIA(4, "Cihaz ve Medya Kontrolü", "CİHAZ"),
    VERIFICATION_FEEDBACK(5, "Doğrulama ve Yanıt", "DOĞRU")
}

enum class TaskStatus(val labelTr: String) {
    IDLE("Beklemede"),
    QUEUED("Sırada"),
    VALIDATING("Doğrulanıyor"),
    AWAITING_PERMISSION("İzin Bekliyor"),
    AWAITING_CONFIRMATION("Onay Bekliyor"),
    RUNNING("Çalışıyor"),
    VERIFYING("Kontrol Ediliyor"),
    COMPLETED("Tamamlandı"),
    CANCELLED("İptal Edildi"),
    FAILED("Başarısız")
}

enum class LycusVisualState(val labelTr: String) {
    IDLE("HAZIR"),
    LISTENING("DİNLİYOR"),
    RECOGNIZING("TANINIYOR"),
    PROCESSING("İŞLENİYOR"),
    CONNECTING("BAĞLANIYOR"),
    SPEAKING("YANITLIYOR"),
    CONVERGING("TAMAMLANIYOR"),
    COMPLETED("TAMAMLANDI"),
    OFFLINE("ÇEVRİMDIŞI"),
    PERMISSION_REQUIRED("İZİN GEREKLİ"),
    RECOVERING("TOPARLANIYOR"),
    ERROR("HATA"),
    MIC_DISABLED("MİKROFON KAPALI")
}

enum class IntentCategory(val labelTr: String) {
    CONVERSATION("Sohbet"),
    DEVICE_COMMAND("Cihaz Komutu"),
    MEDIA_COMMAND("Medya Komutu"),
    APPLICATION_COMMAND("Uygulama Komutu"),
    MESSAGING_COMMAND("Mesajlaşma"),
    ROUTINE_COMMAND("Rutin"),
    CLARIFICATION("Açıklama"),
    UNKNOWN("Genel")
}

enum class AppCapability(val labelTr: String) {
    LAUNCH_APP("Uygulama açma"),
    OPEN_DEEP_LINK("Derin bağlantı"),
    OPEN_SCREEN("İlgili ekranı açma"),
    SEARCH_CONTENT("Uygulama içi arama"),
    PREPARE_TEXT("Metin hazırlama"),
    CREATE_DRAFT("Taslak oluşturma"),
    OPEN_COMPOSE_SCREEN("Gönderim ekranını açma"),
    OFFICIAL_ACTION("Resmî intent aksiyonu"),
    VERIFY_RESULT("Sonuç doğrulama")
}

enum class TextActionMode(val labelTr: String) {
    PREPARE_TEXT("Metni hazırla"),
    COPY_TEXT("Panoya kopyala"),
    INSERT_TEXT("Doğrudan yapıştır (destekleniyorsa)"),
    SUBMIT_TEXT("Otomatik gönder (kısıtlı)")
}

data class ChannelState(
    val channel: TaskChannel,
    val status: TaskStatus = TaskStatus.IDLE,
    val detail: String = "Beklemede",
    val durationMs: Long? = null
)

data class TaskStepDetail(
    val id: String,
    val channel: TaskChannel,
    val title: String,
    val detail: String,
    val status: TaskStatus,
    val durationMs: Long = 0L,
    val permissionState: String = "Tamam",
    val confirmationState: String = "Gerekmedi"
)

data class ActiveTaskSnapshot(
    val taskId: String,
    val originalRequest: String,
    val intentCategory: IntentCategory,
    val overallStatus: TaskStatus,
    val startedAtMs: Long,
    val finishedAtMs: Long? = null,
    val channels: List<ChannelState>,
    val steps: List<TaskStepDetail>,
    val correlationId: String,
    val preparedTextFallback: PreparedTextFallback? = null
)

data class PreparedTextFallback(
    val targetAppName: String,
    val text: String,
    val reason: String,
    val autoCopied: Boolean = false
)

data class ContactMatch(
    val displayName: String,
    val phoneNumber: String
)

sealed interface ContactLookupResult {
    data class SingleMatch(val match: ContactMatch) : ContactLookupResult
    data class MultipleMatches(val matches: List<ContactMatch>) : ContactLookupResult
    data object NotFound : ContactLookupResult
    data object PermissionMissing : ContactLookupResult
}

data class VoiceTurn(
    val role: String, // "user" or "model"
    val text: String,
    val timestampMs: Long = System.currentTimeMillis()
)
