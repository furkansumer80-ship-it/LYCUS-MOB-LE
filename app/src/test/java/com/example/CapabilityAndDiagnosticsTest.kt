package com.example

import com.example.core.DiagnosticLogger
import com.example.core.LogSeverity
import com.example.platform.integration.AppCapabilityRegistry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CapabilityAndDiagnosticsTest {

    @Test
    fun geminiEntryIsHonestAboutDirectTextInsertion() {
        val gemini = AppCapabilityRegistry.findByName("Gemini")
        assertNotNull(gemini)
        assertFalse(gemini!!.directTextInsertionSupported)
        assertNotNull(gemini.unsupportedNoteTr)
        assertNotNull(gemini.fallbackNoteTr)
    }

    @Test
    fun messagesEntryDocumentsNoSendSmsPermission() {
        val sms = AppCapabilityRegistry.findByName("SMS")
        assertNotNull(sms)
        assertTrue(sms!!.unsupportedNoteTr.orEmpty().contains("SEND_SMS"))
    }

    @Test
    fun diagnosticLoggerRedactsKeysEmailsAndPhoneNumbers() {
        DiagnosticLogger.clear()
        DiagnosticLogger.enabled = true
        DiagnosticLogger.log(
            category = "TEST",
            summary = "Key=AIzaSyDummyKeyValue12345678901234 email=user@test.com phone=+905551234567",
            severity = LogSeverity.WARN,
            code = "CHECK"
        )
        val logged = DiagnosticLogger.events.value.first().summary
        assertFalse(logged.contains("AIzaSyDummy"))
        assertFalse(logged.contains("user@test.com"))
        assertFalse(logged.contains("5551234567"))
        assertTrue(logged.contains("[REDACTED_KEY]"))
        assertTrue(logged.contains("[EMAIL]"))
        assertTrue(logged.contains("[NUMARA]"))
    }
}
