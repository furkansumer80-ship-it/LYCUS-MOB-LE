# Lycus Mimari Belgesi

## Proje Yapısı

```text
app/src/main/java/com/example/
├── MainActivity.kt                  # Edge-to-edge UI, App Check başlatma, uyarlanabilir gezinme
├── core/
│   └── AppCheckInitializer.kt       # Firebase App Check (Debug commit() / Release reCAPTCHA)
├── domain/
│   └── LycusModels.kt               # Tiplenmiş LycusAction, AssistantState, ayar ve sonuç modelleri
├── ai/
│   ├── WakeWordMatcher.kt           # Türkçe fonetik uyandırma kelimesi eşleştiricisi
│   ├── SafeMathEvaluator.kt         # Güvenli matematik hesaplayıcı ve birim dönüştürücü
│   ├── TurkishCommandParser.kt      # Çevrimdışı çok adımlı doğal Türkçe/İngilizce komut ayrıştırıcı
│   ├── GeminiAiProvider.kt          # Firebase AI Logic (gemini-4-hydrogen -> gemini-3.5-flash-lite)
│   └── WeatherService.kt            # Open-Meteo REST istemcisi (API anahtarı gerektirmez)
├── platform/
│   ├── MediaController.kt           # AudioFocus kısma/devam ettirme, medya tuşları, Bluetooth tespiti
│   ├── DeviceController.kt          # Fener, pil, alarm, zamanlayıcı, ayarlar, uygulama açıcı, taslaklar
│   ├── PermissionManager.kt         # Çalışma zamanı ve özel izin durum yöneticisi
│   └── ActionExecutor.kt            # Doğrulanmış eylem yürütücüsü ve hassas işlem onay kapısı
├── voice/
│   ├── TtsManager.kt                # Android TextToSpeech (TR/EN, hız, ses seçimi, kesme)
│   ├── SpeechRecognitionManager.kt  # Android SpeechRecognizer (RMS genliği, kısmi sonuçlar)
│   ├── LycusVoiceService.kt         # Görünür ön plan mikrofon servisi (Anında Durdur düğmeli)
│   └── LycusTileService.kt          # Hızlı Ayarlar kutucuğu
├── data/
│   ├── LycusEntities.kt             # Room tabloları
│   ├── LycusDaos.kt                 # Reactive Flow DAO'ları
│   ├── LycusDatabase.kt             # Room veritabanı ve yerleşik rutin tohumlama
│   └── SettingsRepository.kt        # DataStore Preferences deposu
└── ui/
    ├── LycusViewModel.kt            # Merkezi durum ve iş mantığı koordinatörü
    ├── theme/                       # Obsidian/Violet/ElectricBlue M3 tema ve yerel fontlar
    ├── components/LycusOrb.kt       # 7 durumlu animasyonlu Canvas küresi ve ses dalgası
    └── screens/                     # Asistan, Araçlar, Geçmiş, Ayarlar ve Kurulum ekranları
```

## Ses ve Komut İşleme Akışı

1. **Girdi**: Mikrofon (`SpeechRecognizer`), yazılı komut kutusu, hızlı çip veya Hızlı Ayarlar kutucuğu.
2. **Uyandırma Filtresi**: Ön plan uyandırma modunda `WakeWordMatcher` `"Hey Lycus"` / `"Lycus"` fonetik varyasyonlarını doğrular ve komuttan ayırır.
3. **Kilit Ekranı Gizlilik Kontrolü**: Cihaz kilitliyken not, liste ve mesaj işlemleri engellenir.
4. **Yerel Ayrıştırma**: `TurkishCommandParser` özel kısayolları ve çok adımlı Türkçe cümleleri çevrimdışı ayrıştırır.
5. **İsteğe Bağlı Bulut AI**: Eşleşme yoksa ve kullanıcı yerel-yalnız modda değilse `GeminiAiProvider` (`Schema.obj` yapılandırılmış JSON çıktısı) çağrılır; dönen eylemler yalnızca izin verilen `LycusAction` tipine doğrulanır.
6. **Onay & Yürütme**: Hassas işlemler (`PrepareSms`, `OpenDialer`, `ClearShoppingList`) `PendingConfirmation` penceresi açar; diğerleri `ActionExecutor` ile sırayla çalıştırılır ve `TtsManager` ile seslendirilir.

## Güvenlik ve Gizlilik

- Root, gizli API, güvenlik aşımı veya gömülü API anahtarı yoktur.
- Ham ses kayıtları varsayılan olarak hiçbir yerde saklanmaz.
- Creator Program politikasına uygun olarak `BIND_ACCESSIBILITY_SERVICE`, `BIND_NOTIFICATION_LISTENER_SERVICE`, `SEND_SMS`, `READ_SMS` ve `QUERY_ALL_PACKAGES` kullanılmamıştır.
