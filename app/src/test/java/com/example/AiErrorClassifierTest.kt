package com.example

import com.example.ai.AiErrorClassifier
import com.example.domain.ErrorCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

class AiErrorClassifierTest {

    @Test
    fun classifiesOfflineCorrectly() {
        val err = AiErrorClassifier.classify(RuntimeException("anything"), isNetworkUsable = false, correlationId = "LYC-1")
        assertEquals(ErrorCategory.NETWORK_OFFLINE, err.category)
        assertTrue(err.isTransient)
        assertEquals("NET_OFFLINE", err.technicalCode)
    }

    @Test
    fun classifiesAppCheck403AsNonTransient() {
        val err = AiErrorClassifier.classify(
            RuntimeException("HTTP 403 Firebase App Check attestation token invalid"),
            isNetworkUsable = true
        )
        assertEquals(ErrorCategory.APP_CHECK_DENIED, err.category)
        assertFalse(err.isTransient)
        assertEquals("HTTP_403_APPCHECK", err.technicalCode)
    }

    @Test
    fun classifiesHttpStatusCodesAccurately() {
        assertEquals(ErrorCategory.AUTH_FAILED, AiErrorClassifier.classify(RuntimeException("HTTP 401 unauthorized"), true).category)
        assertEquals(ErrorCategory.BAD_REQUEST, AiErrorClassifier.classify(RuntimeException("HTTP 400 INVALID_ARGUMENT"), true).category)
        assertEquals(ErrorCategory.MODEL_NOT_FOUND, AiErrorClassifier.classify(RuntimeException("HTTP 404 model not found"), true).category)
        val rate = AiErrorClassifier.classify(RuntimeException("HTTP 429 resource_exhausted"), true)
        assertEquals(ErrorCategory.RATE_LIMITED, rate.category)
        assertTrue(rate.isTransient)
        val srv = AiErrorClassifier.classify(RuntimeException("HTTP 503 service unavailable"), true)
        assertEquals(ErrorCategory.SERVER_ERROR, srv.category)
        assertTrue(srv.isTransient)
    }

    @Test
    fun classifiesDnsTlsTimeoutEmptyAndJsonErrors() {
        assertEquals(ErrorCategory.DNS_OR_HOST, AiErrorClassifier.classify(UnknownHostException("host"), true).category)
        assertEquals(ErrorCategory.TLS_ERROR, AiErrorClassifier.classify(SSLException("cert"), true).category)
        assertEquals(ErrorCategory.TIMEOUT, AiErrorClassifier.classify(SocketTimeoutException("timeout"), true).category)
        assertEquals(ErrorCategory.EMPTY_RESPONSE, AiErrorClassifier.classify(IllegalStateException("empty response"), true).category)
        assertEquals(ErrorCategory.INVALID_RESPONSE, AiErrorClassifier.classify(IllegalStateException("invalid json"), true).category)
    }
}
