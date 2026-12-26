# Hata Düzeltme Raporu (BUGFIX-REPORT)

1. **Ana ekranda “Hey Lycus” neden çalışmıyordu?**
   - *Kök neden:* Önceki sürümde `LycusVoiceService.kt` yalnızca bildirim gösteriyordu; servis içinde `SpeechRecognizer` döngüsü çalışmıyordu ve varsayılan mod `PUSH_TO_TALK` idi.
   - *Düzeltme:* `LycusVoiceService` içine gerçek, bekleme süreli ve TTS kilidi korumalı `SpeechRecognizer` döngüsü eklendi; `WakeTriggerEvent` köprüsüyle `MainActivity` ve `LycusViewModel` bağlantısı kuruldu.
2. **Türkçe “yüzde” kelimesinin “100 de” olarak bozulması**
   - *Kök neden:* `TurkishNumberWords.stripCaseSuffix` `"yuzde"` sözcüğünü `"yuz"` + `"de"` ekine ayırıyordu.
   - *Düzeltme:* `yuzde*` kelimeleri ek ayırmadan hariç tutuldu; `sesi yüzde kırk yap` → `VolumeSetPercent(40)` doğrulandı.
3. **“Neden?” sorusunun yerel hata açıklaması yerine sohbete yönlenmesi**
   - *Kök neden:* `conversationStarters` listesindeki `"neden"` kontrolü `parseSingleClause` öncesinde yakalanıyordu.
   - *Düzeltme:* Yerel yardım ve tanılama soruları (`neden?`, `neler yapabilirsin?`, `mikrofon izni var mı?`, `bağlantı durumunu söyle`, `son komutu tekrar et`) sohbet yönlendirmesinden önce çözümleniyor.
4. **Kilit ekranı güvenliği boşluğu**
   - *Kök neden:* Önceki sürüm yalnızca metin tabanlı anahtar kelime kontrolü yapıyordu; görev sırasında cihaz kilitlenirse adımlar arası yeniden kontrol yoktu.
   - *Düzeltme:* `LockScreenCommandPolicy` ve `DeviceStateMonitor` ile her eylem öncesinde gerçek `KeyguardManager` kontrolü ve `requestDismissKeyguard()` onayı sonrası devam akışı eklendi.
5. **`voice_interaction_service.xml` geçersiz `recognitionService` tanımı**
   - *Düzeltme:* `RecognitionService` alt sınıfı olmayan referans kaldırılarak yalnızca geçerli `sessionService` ve assist özellikleri bırakıldı.
