# Değişiklik Günlüğü (CHANGELOG)

## Faz 3 + Bölüm 39 (`Lycus-Final-Fixed.apk`)
- **Yeni:** `LycusVoiceInteractionService`, `LycusVoiceInteractionSessionService` ve `voice_interaction_service.xml` (varsayılan dijital asistan rolü).
- **Geliştirildi:** `LycusVoiceService` artık gerçek ön plan `SpeechRecognizer` uyandırma döngüsü, TTS kilidi ve `WakeTriggerEvent` köprüsü çalıştırır.
- **Yeni:** `DeviceLockModels`, `DeviceStateMonitor` ve `LockScreenCommandPolicy` — 9 açık cihaz/aktivasyon durumu, her eylem öncesinde kilit kontrolü ve `KeyguardManager.requestDismissKeyguard()` sonrası devam.
- **Yeni:** `TurkishNumberWords` (Türkçe konuşma sayıları 0–100+).
- **Geliştirildi:** `WakeWordMatcher` (“Lycus, sistemi başlat”, “Sistemi başlat”, “Lycus, başla”).
- **Geliştirildi:** `TurkishCommandParser` (olumsuzluk güvenliği, 11 sonraki şarkı ifadesi, `MediaSeek` ayrımı, sesli gezinme/yardım, çok adımlı soru-cevap ve bağlam takibi).
- **Geliştirildi:** `LycusViewModel`, `MainActivity`, `SettingsScreen` ve `AssistantHomeScreen` (tüm Bölüm 39.6 Türkçe ayarları, konuşma sürekliliği modları, `"Dinliyorum."` yanıtı ve kilit açma kartı).
- **Test:** 42/42 JVM & Robolectric testi geçti; `Lycus-Final-Fixed.apk` APK v2 imzalı olarak doğrulandı.

## Faz 2 (`Lycus-Fixed.apk`)
- 6 çizgili teknik gösterge görsel kimliği, `DiagnosticLogger`, `ConnectivityMonitor`, `AppCapabilityRegistry`, çoklu kişi seçimi, SMS URI düzeltmesi ve 29/29 test.
