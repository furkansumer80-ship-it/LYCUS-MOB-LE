# Lycus — Türkçe Eller Serbest AI Sesli Asistan (Android)

**Paket Adı:** `com.aistudio.lycusassistant.kzvqmr`  
**Minimum / Hedef Android:** API 24 / API 37  
**Kurulum Dosyası:** `Lycus-Final-Fixed.apk` (26 MB, APK Signature Scheme v2 doğrulandı)

## Öne Çıkan Özellikler
- **Uyandırma İfadeleri:** “Lycus, uyan.”, “Lycus, sistemi başlat.”, “Sistemi başlat.”, “Lycus, başla.”, “Hey Lycus.” — aktivasyonda **“Dinliyorum.”** yanıtı verir ve aynı cümlede komut alabilir (“Lycus, uyan, müziği durdur.”).
- **Ön Plan Uyandırma Servisi:** `LycusVoiceService` içinde gerçek `SpeechRecognizer` döngüsü, görünür bildirim ve tek dokunuşla **Durdur** düğmesi.
- **Dijital Asistan Rolü (Android Standart API):** `VoiceInteractionService` ve `VoiceInteractionSessionService` entegrasyonu ile Android Ayarlar → Varsayılan dijital asistan olarak seçilebilir.
- **Kilit Ekranı Güvenlik Politikası:** Saat, pil, fener, müzik kontrolü ve sayaç kilitliyken çalışabilir. Mesaj, not, rehber, özel uygulama, ayarlar ve genel sorgular **her zaman kilit açma ister**: *“Bu işlem için telefonun kilidini açman gerekiyor.”*
- **Türkçe Doğal Dil & Bağlam Anlama:** Konuşma sayıları (“yüzde kırk”, “on dakikalık”), olumsuzluk güvenliği (“feneri açma”, “mesajı gönderme”), 11 farklı sonraki şarkı ifadesi, ileri/geri sarma (`MediaSeek`), çok adımlı soru-cevap (“Alarm kur” → “Yedi” → “Sabah”), bağlam devamı (“oraya şunu yaz: ...”, “hayır, kapat”, “geri al”).
- **Takip Dinleme Modu:** Yanıt sonrası her cümle başında “Lycus” demeden devam etme (Takip Dinleme / Tek Komut / Kesintisiz Oturum).

## Android & Donanım Sınırları (Dürüst Beyan)
- **Ekran kapalıyken / uygulama zorla durdurulmuşken sürekli mikrofon dinleme:** Android, üçüncü taraf uygulamalara donanımsal DSP hotword erişimi vermez; uygulama “Durdurmaya zorla” ile kapatıldığında veya Doze modunda sistem dinlemeyi durdurur.
- **Güvenlik:** Lycus `BIND_ACCESSIBILITY_SERVICE`, `BIND_NOTIFICATION_LISTENER_SERVICE`, `SEND_SMS`, `READ_SMS`, `READ_CALL_LOG`, `QUERY_ALL_PACKAGES` gibi yasaklı/hassas izinleri kullanmaz; kilit ekranını sessizce açmaz ve ses tanımayı kimlik doğrulama yerine kabul etmez.

## Kurulum & Varsayılan Asistan Ayarı
1. `Lycus-Final-Fixed.apk` dosyasını telefona yükleyin.
2. **Ayarlar → İzin Yönetimi** bölümünden Mikrofon ve Bildirim izinlerini verin.
3. **Ayarlar → Sesle uyandırma** kartından **Ön Plan Başlat** düğmesine dokunun.
4. **Ayarlar → Kilit Ekranı & Dijital Asistan → Varsayılan dijital asistan → Seç** yoluyla Lycus'u sistem asistanı olarak atayın ve isterseniz **Kilit ekranında sesli kullanım** anahtarını açın.
