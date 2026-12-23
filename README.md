# LYCUS — Türkçe Kişisel Sesli Yapay Zekâ Asistanı

Lycus, Kotlin ve Jetpack Compose ile geliştirilmiş modern, koyu temalı ve gizlilik öncelikli bir Android sesli asistan uygulamasıdır.

## Öne Çıkan Özellikler

- **Türkçe Sesli Asistan (Çevrimdışı Öncelikli)**
  - `SpeechRecognizer` ile Türkçe/İngilizce konuşma tanıma, `TextToSpeech` ile ayarlanabilir hız ve sesli yanıt.
  - `"Hey Lycus"` ve `"Lycus"` uyandırma kelimesi eşleştiricisi (`WakeWordMatcher`) — yaygın ses tanıma yazım hatalarını da (ör. *"laykıs"*, *"likus"*, *"lucas"*) algılar.
  - Çok adımlı doğal komut desteği: *"Hey Lycus, müziği durdur, feneri aç ve kamerayı aç."*
  - Anında mikrofon kapatma anahtarı ve `"Dur" / "İptal et" / "Sus"` komutları.
- **Müzik ve Medya Kontrolü**
  - `AudioManager` medya tuşu gönderimi (`Duraklat`, `Devam Et`, `Sonraki`, `Önceki`), ses yüzdesi ve kademeli ayarlama.
  - Sesli etkileşim sırasında `AudioFocus` ile müziği geçici kısma ve kullanıcı açıkça `"müziği durdur"` demediyse geri devam ettirme.
  - Bluetooth / kablolu kulaklık / hoparlör çıkış algılama ve Spotify / YouTube Music arama bağlantıları.
- **Telefon ve Verimlilik Kontrolleri**
  - El feneri (`CameraManager`), pil yüzdesi ve şarj durumu, cihaz bilgisi, alarm ve zamanlayıcı (`AlarmClock`), takvim etkinliği, haritalar/navigasyon, web araması, SMS taslağı ve arama ekranı (`ACTION_SENDTO` / `ACTION_DIAL`, onay penceresiyle).
  - Room veritabanıyla **Komut Geçmişi**, **Notlar**, **Alışveriş Listesi**, **Hatırlatıcılar**, **Özel Rutinler** (*Sabah*, *Ders Çalışma*, *Gece*) ve **Kısayollar**.
  - Uygulama içi canlı **Pomodoro / Zamanlayıcı**, güvenli matematik hesaplayıcı (`SafeMathEvaluator`) ve birim dönüştürücü.
- **İsteğe Bağlı Yapay Zekâ (Firebase AI Logic)**
  - Basit telefon komutları **internet olmadan** yerel motorla çalışır.
  - Karmaşık sorular için Firebase AI Logic (`gemini-4-hydrogen` + otomatik `gemini-3.5-flash-lite` yedekleme) kullanılır.
  - Uygulama koduna hiçbir API anahtarı gömülü değildir; App Check korumalıdır.
  - Ayarlardan **"Yalnızca Yerel (Çevrimdışı) Mod"** ile bulut gönderimi tamamen kapatılabilir.
- **Canlı Hava Durumu**
  - Sabah rutininde ve `"hava durumu"` sorularında anahtarsız **Open-Meteo** API'sini kullanır.

## Android Gereksinimleri

- **Minimum Android**: Android 7.0 (API 24)
- **Hedef SDK**: API 37
- **Kotlin / Compose**: Jetpack Compose Material 3, Room, DataStore, Firebase AI Logic

## Kurulum (APK)

1. `Lycus.apk` dosyasını Android telefonunuza indirin.
2. Dosyaya dokunun ve gerekirse **"Bilinmeyen kaynaklardan uygulama yükleme"** iznini verin.
3. İlk açılışta kısa kurulum rehberinden mikrofon iznini etkinleştirin (isteğe bağlı; yazarak da kullanabilirsiniz).

## Android Studio ile Derleme

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

Çıktı APK: `app/build/outputs/apk/debug/app-debug.apk`

## İzin Açıklamaları

- **Mikrofon (`RECORD_AUDIO`)**: Sesli komut ve ön plan uyandırma dinlemesi için. Ham ses kaydedilmez.
- **Bildirimler (`POST_NOTIFICATIONS`)**: Ön plan dinleme bildirimi ve zamanlayıcı bitiş uyarısı.
- **Rehber (`READ_CONTACTS`)** *(İsteğe bağlı)*: Kişi adıyla arama ekranı açmak için.
- **Takvim (`READ_CALENDAR`)** *(İsteğe bağlı)*: Sabah rutininde bugünkü etkinlik sayısını okumak için.
- **Rahatsız Etmeyin / Sistem Ayarları**: Yalnızca kullanıcı ilgili özelliği açtığında sistem ayar ekranına yönlendirilir.

## Örnek Türkçe Komutlar

- *"Hey Lycus, müziği durdur ve feneri aç."*
- *"Lycus, YouTube'u aç."*
- *"Lycus, yarın sabah saat 7'ye alarm kur."*
- *"Lycus, sesi yüzde 40 yap."*
- *"Lycus, sonraki şarkıya geç."*
- *"Lycus, telefonun şarjı kaç?"*
- *"Lycus, günaydın."*
- *"Lycus, ders çalışma modunu başlat."*
- *"Lycus, 25 çarpı 4 kaç eder?"*
- *"Lycus, 10 km kaç mil?"*
- *"Lycus, alışveriş listesine süt ekle."*
- *"Lycus, not al: yarın saat 15:00 toplantı."*

## Bilinen Android ve Creator Program Sınırlamaları

- **Google Play Creator Program uyumluluğu**: `BIND_ACCESSIBILITY_SERVICE`, `BIND_NOTIFICATION_LISTENER_SERVICE`, `SEND_SMS`, `READ_SMS` ve `READ_CALL_LOG` izinleri kullanılmamıştır. Bu nedenle ekran görüntüsü alma, ekranı kilitleme, diğer uygulamalarda Geri/Ana Ekran tuşlarını simüle etme ve bildirim okuma özellikleri kapalıdır; kullanıcıya açık Türkçe açıklama ve güvenli alternatif sunulur.
- **Ekran kapalıyken sürekli uyandırma**: Standart Android uygulamalarında ekran kapalıyken ve yüksek sesli hoparlör müziği çalarken kesintisiz `"Hey Lycus"` dinlemesi donanım DSP'si olmadan garantilenemez. Uygulama ön plandayken çalışan görünür ön plan servisi (`LycusVoiceService`), Bas-Konuş ve Hızlı Ayarlar kutucuğu (`LycusTileService`) güvenilir alternatiflerdir.
- **Release imzalama**: Dağıtım sürümü için `KEYSTORE_PATH`, `STORE_PASSWORD` ve `KEY_PASSWORD` ortam değişkenleriyle kendi yükleme anahtarınızı kullanın; gizli anahtarları kaynak koda eklemeyin.
