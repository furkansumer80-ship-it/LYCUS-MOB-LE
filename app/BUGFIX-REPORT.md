# Lycus — Hata Düzeltme ve Güvenilirlik Raporu (BUGFIX-REPORT)

## Özet
Faz 2 görsel ve işlevsel güncellemesiyle birlikte ses tanıma, yapay zekâ bağlantısı, SMS/mesajlaşma, Türkçe komut ayrıştırma ve uygulama entegrasyonlarında tespit edilen gerçek hatalar giderilmiştir.

## Tespit Edilen ve Düzeltilen Hatalar

### 1. Yapay Zekâ Bağlantı Hatası (`"Yapay zekâ bağlantısında sorun oluştu."`)
- **Neden**:
  - Tüm sohbet ve basit selamlamalar (`"Merhaba, nasılsın?"`) katı JSON şemalı (`responseMimeType = "application/json"`) modele gönderiliyordu.
  - Tüm hatalar (HTTP 403 App Check, çevrimdışı/DNS, 429 hız sınırı, 5xx, zaman aşımı, boş yanıt, bozuk JSON) tek bir genel mesaj altında birleştiriliyordu.
  - Gerçek internet doğrulaması (`NET_CAPABILITY_VALIDATED`) yapılmıyordu.
- **Çözüm**:
  - `AiErrorClassifier.kt`: Tüm ağ/HTTP/App Check/zaman aşımı/JSON/boş/iptal hataları Türkçe açıklamalı ve teknik kodlu `LycusError` tiplerine ayrıldı.
  - `GeminiAiProvider.kt`: Doğal sohbet için şemasız `chatNaturally()` yolu, yapılandırılmış komutlar için `interpretAndReply()` yolu ayrıldı. Geçici hatalarda sınırlı geri çekilmeli yeniden deneme + yedek modele geçiş (`gemini-4-hydrogen` → `gemini-3.5-flash-lite`) ve kullanıcı tetiklemeli `testConnection()` eklendi.
  - `ConnectivityMonitor.kt`: Gerçek `ConnectivityManager` + `NET_CAPABILITY_VALIDATED` kontrolü eklendi.
  - Başarısız istekte **taslak metin korunuyor** ve **Tekrar Dene** düğmesi gösteriliyor.

> **Önemli not (Sideload Debug APK)**: GitHub'dan doğrudan kurulan debug APK'larında `DebugAppCheckProviderFactory` rastgele bir debug token üretir. Bu token Firebase Console'da kayıtlı değilse bulut AI `HTTP_403_APPCHECK` döner; uygulama artık bunu açıkça bildirir ve çevrimdışı komutlar çalışmaya devam eder.

### 2. Ses Tanıma ve Uyandırma Güvenilirliği
- **Neden**:
  - Eski `RecognitionListener` geri çağrıları yeni oturumu bozabiliyordu (`sessionId` koruması yoktu).
  - `ERROR_NO_MATCH` / `ERROR_SPEECH_TIMEOUT` hatalarında uyandırma döngüsü sınırsız yeniden başlıyordu.
  - API 31+ hata kodları (`ERROR_LANGUAGE_NOT_SUPPORTED`, `ERROR_LANGUAGE_UNAVAILABLE`, `ERROR_TOO_MANY_REQUESTS`, `ERROR_SERVER_DISCONNECTED`) ayrı ayrı işlenmiyordu.
  - TTS konuşurken mikrofonun kendi kendini tetiklemesini önleyen kesin kilit yoktu.
- **Çözüm**:
  - `SpeechRecognitionManager.kt`: Atomik `sessionId` doğrulaması, çift başlatma kilidi, `setTtsSpeaking()` kilidi ve tüm Android konuşma tanıma hata kodları için Türkçe eşleme eklendi.
  - `WakeWordMatcher.kt`: `"Lycus, uyan"` birincil uyandırma ifadesi olarak eklendi; bekleme süreli (`cooldown`) ve TTS korumalı `WakeWordStateMachine` eklendi.
  - `LycusViewModel.kt`: Sınırlı kurtarma (`MAX_CONSECUTIVE_WAKE_RECOVERIES = 2`) ile sonsuz döngü kapatıldı.

### 3. Mesajlaşma / SMS ve Rehber Hataları
- **Neden**:
  - `smsto:` URI'si `+` işaretini `%2B` olarak aşırı kodluyordu.
  - `lookupContactPhone()` yalnızca ilk eşleşen kişiyi döndürüyordu (aynı adlı çoklu kişi seçimi yoktu) ve eksik `READ_CONTACTS` iznini sessizce yutuyordu.
  - `"mesaj gönder"` gibi eksik komutlarda sessizce `"Merhaba"` metni uyduruluyordu.
- **Çözüm**:
  - `DeviceController.kt`: `ContactLookupResult` (`SingleMatch`, `MultipleMatches`, `NotFound`, `PermissionMissing`) eklendi, `smsto:` URI kodlaması düzeltildi, `resolveActivity` + paylaşım menüsü yedeği eklendi.
  - `TurkishCommandParser.kt`: Alıcı ve mesaj gövdesi doğru ayrılıyor; içerik eksikse kullanıcıya soruluyor.
  - Çoklu kişi eşleşmesinde ekranda kişi seçim penceresi gösteriliyor. Hiçbir mesaj sessizce gönderilmez.

### 4. Türkçe Komut Ayrıştırma Regresyonları (Testlerle Yakalandı)
- `extractTime(norm)` içindeki normalleştirme `07:30` içindeki `:` karakterini sildiği için dakika `00` olarak okunuyordu → `raw` metin korunarak düzeltildi.
- `norm.contains("cal")` alt-dizge eşleşmesi `"çalışma"` kelimesini (`calisma`) yanlışlıkla müzik arama sanıyordu → kelime sınırı (`\b`) regex'i ile düzeltildi.
- `"ey laykus"` fonetik uyandırma varyantı eklendi.

### 5. Uygulama Entegrasyonları & Dikte Ayrımı
- `"Lycus, uyan. Gemini'yi aç ve şu metni yaz: Bana modern bir uygulama tasarla."` komutu artık komut kısmını ve yazılacak metni ayrı ayrıştırır; metin içindeki kelimeler cihaz komutu olarak çalıştırılmaz.
- Gemini doğrudan metin enjeksiyonu API'si sunmadığı için **dürüst davranılır**: metin panoya kopyalanır, Gemini açılır ve ekranda **Kopyala / Paylaş** kartı gösterilir.
