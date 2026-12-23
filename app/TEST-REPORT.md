# Lycus — Test Raporu (TEST-REPORT)

## Otomatik JVM + Robolectric Test Sonuçları
Komut: `./gradlew :app:testDebugUnitTest :app:assembleDebug`
Sonuç: **BAŞARILI (29/29 test geçti, 0 hata, 0 derleme uyarısı)**

| Test Sınıfı | Kapsam | Sonuç |
|---|---|---|
| `TurkishCommandParserTest` (12) | Çok adımlı komut, `"Lycus, uyan"` + Gemini dikte ayrımı, dikte içindeki komut kelimelerinin korunması, normal sohbet yönlendirme, YouTube arama, Gmail taslağı, SMS doğrulama, Spotify, alarm `07:30`, zamanlayıcı, ses/parlaklık, kısıtlı özellikler, matematik/birim, kısayol | GEÇTİ |
| `WakeWordMatcherTest` (4) | `"Lycus, uyan"`, Türkçe/fonetik varyantlar, virgül koruma, `WakeWordStateMachine` bekleme süresi & TTS kilidi | GEÇTİ |
| `AiErrorClassifierTest` (4) | Çevrimdışı, App Check 403, HTTP 400/401/404/429/503, DNS/TLS/timeout/boş/JSON hata sınıflandırması | GEÇTİ |
| `CapabilityAndDiagnosticsTest` (3) | Gemini dürüst metin aktarımı bayrağı, SMS `SEND_SMS` kısıtı, `DiagnosticLogger` API anahtarı/e-posta/numara maskeleme | GEÇTİ |
| `SafeMathEvaluatorTest` (3) | Güvenli matematik ve birim dönüşümü | GEÇTİ |
| `ExampleRobolectricTest` (2) | Android API 36 Robolectric smoke test | GEÇTİ |
| `ExampleUnitTest` (1) | Temel birim test | GEÇTİ |

## APK Doğrulaması
- Paketlenen dosya: **`Lycus-Fixed.apk`** (ve `Lycus.apk`)
- İmza (`apksigner verify`) ve paket meta verisi (`aapt2 dump badging`) doğrulandı.

## Fiziksel Cihazda Test Edilmesi Gerekenler (Konteynerde Emülatör/Mikrofon Yok)
- Gerçek mikrofonla Türkçe ses tanıma doğruluğu ve arka plan gürültüsü altında `"Lycus, uyan"` tepkisi.
- Bluetooth kulaklık/hoparlör AudioFocus kısma ve devam ettirme davranışı.
- Gerçek SMS/Gmail/Gemini/YouTube/Spotify uygulamalarının yüklü cihazda açılması.
- Sideload edilmiş debug APK'da Firebase App Check token kaydı (gerekirse Firebase Console'a debug token eklenmeli).
