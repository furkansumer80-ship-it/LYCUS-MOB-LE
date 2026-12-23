# Lycus — Uygulama Entegrasyonları Yetenek Matrisi (INTEGRATIONS)

Lycus, Google Play Creator programı kısıtlamalarına tam uyum sağlar (`BIND_ACCESSIBILITY_SERVICE`, `BIND_NOTIFICATION_LISTENER_SERVICE`, `SEND_SMS`, `READ_SMS`, `READ_CALL_LOG`, `REQUEST_INSTALL_PACKAGES` izinleri **kullanılmaz**).

| Uygulama | Paket | Desteklenen Yetenekler | Doğrudan Metin Aktarımı | Kısıtlama / Yedek Akış |
|---|---|---|---|---|
| **Google Gemini** | `com.google.android.apps.bard` | Uygulama açma, Metin hazırlama | Hayır | Üçüncü taraf API ile giriş kutusuna doğrudan yazma desteklenmez. Metin panoya kopyalanır, Gemini açılır ve ekranda **Kopyala / Paylaş** kartı sunulur. |
| **YouTube** | `com.google.android.youtube` | Uygulama açma, Uygulama içi arama, Derin bağlantı | Evet (`ACTION_SEARCH`) | Yüklü değilse tarayıcıda YouTube araması açılır. |
| **Spotify** | `com.spotify.music` | Uygulama açma, Uygulama içi arama | Evet (`MEDIA_PLAY_FROM_SEARCH`) | Cihazda Spotify yoksa diğer medya uygulamaları denenir. |
| **Chrome / Tarayıcı** | `com.android.chrome` | Uygulama açma, Web araması | Evet | Google arama URL'si tarayıcıda açılır. |
| **Gmail / E-posta** | `com.google.android.gm` | Uygulama açma, Taslak oluşturma (`mailto:`) | Evet | Otomatik gönderim kapalıdır; kullanıcı onaylar. |
| **Mesajlar (SMS)** | Varsayılan SMS | Uygulama açma, Taslak oluşturma (`smsto:`) | Evet (`sms_body`) | `SEND_SMS` kullanılmaz; gönderim ekranı açılır. |
| **Google Haritalar** | `com.google.android.apps.maps` | Uygulama açma, Arama, Navigasyon | Evet | Yüklü değilse web harita açılır. |
| **WhatsApp** | `com.whatsapp` | Uygulama açma, Metin hazırlama | Hayır | Paylaşım/kopyalama yedeği kullanılır. |
| **Lycus Notlar** | Uygulama içi Room DB | Oluşturma, Okuma, Doğrulama | Evet | Yerel veritabanıdır; harici not uygulamasıyla senkron değildir. |
| **Takvim** | Sistem Takvim | Etkinlik oluşturma ekranı | Evet | `ACTION_INSERT` kullanılır. |
| **Hesap Makinesi / Kamera / Ayarlar** | Sistem Intent | Ekran açma | Hayır | Resmî Android intent'leri kullanılır. |
