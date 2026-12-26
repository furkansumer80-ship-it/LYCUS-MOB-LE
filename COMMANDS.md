# Lycus Komut Rehberi (Türkçe)

## Uyandırma İfadeleri
- `Lycus, uyan.` → “Dinliyorum.”
- `Lycus, sistemi başlat.` → “Dinliyorum.”
- `Sistemi başlat.` → “Dinliyorum.”
- `Lycus, başla.` / `Hey Lycus.` → “Dinliyorum.”
- Tek cümlede komut: `Lycus, uyan, müziği durdur.`

## Kilit Ekranında Güvenli Komutlar (Ayar açıksa)
- `Saat kaç?` / `Bugün hangi gün?`
- `Pil yüzde kaç?`
- `Feneri aç.` / `Feneri kapat.` / `Işığı aç.`
- `Müziği durdur.` / `Müziğe devam et.`
- Sonraki şarkı: `Müziği ilerlet`, `Müziği değiştir`, `Sonraki şarkıya geç`, `Bu şarkıyı geç`, `Şarkıyı atla`, `Başka şarkı çal`, `Bir sonrakine geç`, `Şarkıyı değiştir`, `Sonrakini aç`, `Geç bunu`, `Sıradaki şarkı`
- Sarma (parça değiştirmez): `Şarkıyı 30 saniye ilerlet`, `Otuz saniye ileri sar`, `15 saniye geri sar`
- `Önceki şarkı`
- Ses: `Sesi yüzde kırk yap`, `Sesi biraz kıs`, `Sesi bir tık aç`, `Sessize al`
- `On dakikalık sayaç başlat.`

## Kilit Açma Gerektiren İşlemler
Mesaj/e-posta taslağı, rehber araması, notlar, alışveriş listesi, takvim, rutinler, uygulama açma, sistem ayarları ve bulut AI sohbeti kilitliyken çalıştırılmaz; Lycus **`“Bu işlem için telefonun kilidini açman gerekiyor.”`** der ve yalnızca `KeyguardManager` doğrulamasından sonra devam eder.

## Bağlam & Çok Adımlı Diyalog
- `Alarm kur` → `Yedi` → `Sabah` → 07:00 alarmı kurulur.
- `Mesaj gönder` → `Ahmet'e` → `Yoldayım` → SMS taslağı onayı açılır.
- `Gemini'yi aç` → `Oraya şunu yaz: Bana bir plan hazırla.`
- `Hayır, kapat.` / `Hayır, önceki şarkıya dön.` / `Geri al.` / `Biraz daha kıs.`

## Sesle Uygulama Kontrolü & Yardım
- `Ayarları aç`, `Geçmişi göster`, `API ayarlarını aç`, `Entegrasyonları aç`, `Araçları aç`, `Geri dön`
- `Neler yapabilirsin?`, `Mikrofon izni var mı?`, `Bağlantı durumunu söyle`, `Neden?`, `Son komutu tekrar et`
- Durdurma: `Dur`, `İptal`, `Dinlemeyi bırak`, `Lycus sus`, `Tamam kapat`, `Beklemeye geç`

## Güvenlik (Olumsuzluk & Dikte)
- `Feneri açma.`, `Mesajı gönderme.`, `Müziği kapatma.` → Çalıştırılmaz.
- `Gemini'ye şunu yaz: Müziği durdur ve feneri aç` → İçerideki kelimeler komut olarak çalıştırılmaz; yalnızca metin olarak hazırlanır.
