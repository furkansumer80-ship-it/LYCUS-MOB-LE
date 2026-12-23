package com.example.ai

import com.example.domain.ErrorCategory
import com.example.domain.LycusError
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * Pure Kotlin classifier for AI / network / Firebase AI Logic errors.
 * Produces accurate Turkish messages instead of a single generic connection error.
 */
object AiErrorClassifier {

    fun classify(
        throwable: Throwable,
        isNetworkUsable: Boolean = true,
        correlationId: String = ""
    ): LycusError {
        val className = throwable::class.java.simpleName
        val rawMsg = throwable.message.orEmpty()
        val lower = rawMsg.lowercase()

        if (!isNetworkUsable) {
            return LycusError(
                category = ErrorCategory.NETWORK_OFFLINE,
                userMessageTr = "İnternet bağlantısı doğrulanamadı. Wi-Fi veya mobil veriyi kontrol edip tekrar deneyin.",
                technicalCode = "NET_OFFLINE",
                isTransient = true,
                recoveryHintTr = "Temel çevrimdışı cihaz komutları (fener, ses, saat, not) çalışmaya devam eder.",
                correlationId = correlationId
            )
        }

        return when {
            throwable is UnknownHostException || "unknownhostexception" in lower || "unable to resolve host" in lower ->
                LycusError(
                    category = ErrorCategory.DNS_OR_HOST,
                    userMessageTr = "Yapay zekâ sunucusuna (DNS) ulaşılamıyor. Ağ veya VPN ayarlarınızı kontrol edin.",
                    technicalCode = "DNS_ERROR",
                    isTransient = true,
                    recoveryHintTr = "Farklı bir ağda tekrar deneyin.",
                    correlationId = correlationId
                )

            throwable is SSLException || "ssl" in lower || "certificate" in lower ->
                LycusError(
                    category = ErrorCategory.TLS_ERROR,
                    userMessageTr = "Güvenli bağlantı (TLS/SSL) kurulamadı. Cihaz tarih/saat ayarını kontrol edin.",
                    technicalCode = "TLS_ERROR",
                    isTransient = false,
                    recoveryHintTr = "Otomatik tarih ve saati etkinleştirin.",
                    correlationId = correlationId
                )

            throwable is SocketTimeoutException || className == "RequestTimeoutException" ||
                "timeout" in lower || "timed out" in lower || "deadline exceeded" in lower ||
                Regex("\\b(?:408|504)\\b").containsMatchIn(lower) ->
                LycusError(
                    category = ErrorCategory.TIMEOUT,
                    userMessageTr = "Yapay zekâ yanıtı zaman aşımına uğradı. Tekrar deneyebilirsiniz.",
                    technicalCode = "TIMEOUT",
                    isTransient = true,
                    recoveryHintTr = "Mesajınız korundu; 'Tekrar Dene'ye basabilirsiniz.",
                    correlationId = correlationId
                )

            "app check" in lower || "appcheck" in lower || "attestation" in lower ||
                ("403" in lower && ("app" in lower || "token" in lower || "permission" in lower)) ->
                LycusError(
                    category = ErrorCategory.APP_CHECK_DENIED,
                    userMessageTr = "Güvenlik doğrulaması (Firebase App Check) reddedildi. Debug APK'yı doğrudan kurduysanız cihaz token'ı kayıtlı olmayabilir.",
                    technicalCode = "HTTP_403_APPCHECK",
                    isTransient = false,
                    recoveryHintTr = "AI Studio önizlemesinden veya kayıtlı debug token'ı ile test edin. Çevrimdışı komutlar çalışmaya devam eder.",
                    correlationId = correlationId
                )

            "403" in lower ->
                LycusError(
                    category = ErrorCategory.AUTH_FAILED,
                    userMessageTr = "Erişim reddedildi (HTTP 403). Firebase proje yetkileri veya API kısıtlarını kontrol edin.",
                    technicalCode = "HTTP_403",
                    isTransient = false,
                    correlationId = correlationId
                )

            "401" in lower || "unauthenticated" in lower ->
                LycusError(
                    category = ErrorCategory.AUTH_FAILED,
                    userMessageTr = "Kimlik doğrulama başarısız (HTTP 401). Uygulama yapılandırmasını kontrol edin.",
                    technicalCode = "HTTP_401",
                    isTransient = false,
                    correlationId = correlationId
                )

            className == "QuotaExceededException" || "429" in lower || "resource_exhausted" in lower ||
                "resource exhausted" in lower || "quota" in lower || "rate limit" in lower ->
                LycusError(
                    category = ErrorCategory.RATE_LIMITED,
                    userMessageTr = "İstek sınırı aşıldı (HTTP 429). Kısa bir süre bekleyip tekrar deneyin.",
                    technicalCode = "HTTP_429",
                    isTransient = true,
                    recoveryHintTr = "Birkaç saniye sonra tekrar deneyin.",
                    correlationId = correlationId
                )

            "404" in lower || "model not found" in lower || "not found" in lower && "model" in lower ->
                LycusError(
                    category = ErrorCategory.MODEL_NOT_FOUND,
                    userMessageTr = "Seçili yapay zekâ modeli bulunamadı (HTTP 404).",
                    technicalCode = "HTTP_404",
                    isTransient = false,
                    correlationId = correlationId
                )

            "400" in lower || "invalid_argument" in lower || "invalid argument" in lower ->
                LycusError(
                    category = ErrorCategory.BAD_REQUEST,
                    userMessageTr = "İstek sunucu tarafından geçersiz sayıldı (HTTP 400). Mesajı kısaltıp tekrar deneyin.",
                    technicalCode = "HTTP_400",
                    isTransient = false,
                    correlationId = correlationId
                )

            Regex("\\b(?:500|502|503)\\b").containsMatchIn(lower) || "unavailable" in lower ||
                "overloaded" in lower || "high demand" in lower ->
                LycusError(
                    category = ErrorCategory.SERVER_ERROR,
                    userMessageTr = "Yapay zekâ sunucusu geçici olarak yoğun veya erişilemiyor (5xx).",
                    technicalCode = "HTTP_5XX",
                    isTransient = true,
                    recoveryHintTr = "Otomatik yedek model denendi; biraz sonra tekrar deneyebilirsiniz.",
                    correlationId = correlationId
                )

            "empty" in lower || "boş" in lower ->
                LycusError(
                    category = ErrorCategory.EMPTY_RESPONSE,
                    userMessageTr = "Yapay zekâ boş bir yanıt döndürdü.",
                    technicalCode = "EMPTY_RESPONSE",
                    isTransient = true,
                    correlationId = correlationId
                )

            "json" in lower || "parse" in lower || "format" in lower ->
                LycusError(
                    category = ErrorCategory.INVALID_RESPONSE,
                    userMessageTr = "Yanıt formatı beklenenden farklı geldi.",
                    technicalCode = "INVALID_JSON",
                    isTransient = true,
                    correlationId = correlationId
                )

            "cancel" in lower || "iptal" in lower ->
                LycusError(
                    category = ErrorCategory.CANCELLED,
                    userMessageTr = "İstek iptal edildi.",
                    technicalCode = "CANCELLED",
                    isTransient = false,
                    correlationId = correlationId
                )

            "firebase" in lower && ("init" in lower || "config" in lower || "project" in lower) ->
                LycusError(
                    category = ErrorCategory.CONFIGURATION,
                    userMessageTr = "Firebase AI Logic yapılandırması eksik veya başlatılamadı.",
                    technicalCode = "CONFIG_MISSING",
                    isTransient = false,
                    correlationId = correlationId
                )

            else ->
                LycusError(
                    category = ErrorCategory.UNKNOWN,
                    userMessageTr = "Yapay zekâ bağlantısında beklenmeyen bir sorun oluştu ($className).",
                    technicalCode = className.uppercase().take(24),
                    isTransient = false,
                    recoveryHintTr = "Tanılama ekranındaki hata koduyla sorunu inceleyebilirsiniz.",
                    correlationId = correlationId
                )
        }
    }
}
