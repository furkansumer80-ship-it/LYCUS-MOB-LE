# Lycus — Değişiklik Günlüğü (CHANGELOG)

## v1.0-fixed (Faz 2 + Güvenilirlik Güncellemesi)
### Eklenenler
- **6 Çizgili Lycus Görsel Kimliği (`LycusSixLineMark`)**: 6 mantıksal görev kanalına bağlı, bağımsız hareket edip tamamlandığında dairesel simgede birleşen animasyonlu teknik gösterge. `reducedMotion` ve yaşam döngüsü duraklatma desteği.
- **Koyu Teknik Gösterge Tasarımı**: Koyu grafit / lacivert / elektrik camgöbeği (`#00E5FF` / `#38BDF8`) renk paleti.
- **6 Kanallı Görev Akışı Paneli ve `TaskDetailsSheet`**: Orijinal istek, korelasyon ID, kanal durumları, adım süreleri, izin/onay bilgisi ve **İptal** düğmesi.
- **Uygulama Entegrasyonları Ekranı (`IntegrationsScreen`)**: Gerçekçi yetenek matrisi ve kısıtlama açıklamaları.
- **Tanılama Ekranı (`DiagnosticsScreen`)**: Sistem özeti, doğrulanmış ağ durumu, ses/TTS durumu, **Yapay Zekâ Bağlantı Testi**, anonim hata günlüğü (anahtar/e-posta/numara maskelemeli), dışa aktarma ve temizleme.
- **Yetenek Tabanlı Entegrasyonlar**: `"Lycus, uyan. Gemini'yi aç ve şu metni yaz: ..."` dikte ayrımı, **Kopyala / Paylaş** yedek kartı, YouTube araması, Gmail (`mailto:`) taslak oluşturma.
- **Çoklu Kişi Seçimi**: SMS komutlarında birden fazla rehber eşleşmesinde seçim penceresi.
- **Gizlilik Tercihleri**: Komut geçmişini kaydetme kapatma, anonim tanılama günlüğü kapatma, azaltılmış hareket.

### Düzeltilenler
- `AiErrorClassifier` ile tüm ağ/HTTP/App Check/timeout/JSON/boş yanıt hatalarının doğru sınıflandırılması ve **Tekrar Dene + taslak koruma**.
- `GeminiAiProvider` doğal sohbet (`chatNaturally`) ve yapılandırılmış komut yollarının ayrılması + geçici hatalarda sınırlı geri çekilme.
- `SpeechRecognitionManager` oturum ID koruması, çift başlatma kilidi, TTS self-trigger kilidi ve API 31+ hata kodları.
- `WakeWordStateMachine` ile `"Lycus, uyan"` desteği ve sınırlı kurtarma (sonsuz yeniden başlatma döngüsü giderildi).
- `DeviceController.openSmsDraft` URI kodlaması ve eksik mesajlarda `"Merhaba"` uydurmanın kaldırılması.
- `TurkishCommandParser` saat `07:30` ayrıştırma ve `"çalışma"` kelimesinin müzik komutu sanılması hataları giderildi.
