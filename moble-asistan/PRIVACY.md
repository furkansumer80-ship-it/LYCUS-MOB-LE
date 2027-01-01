# Moble Asistan gizlilik bilgisi

## Uygulama neye erişir?

- **Mikrofon:** Kullanıcı bir konuşma oturumu başlattığında, uygulama ekrandayken sesli komut almak için. Kullanıcı düğmeyle veya “dinlemeyi durdur” komutuyla kapatabilir; uygulama arka planda dinlemez.
- **Bildirim ve medya erişimi:** Kullanıcı Android ayarlarında ayrıca etkinleştirirse, WhatsApp, Instagram ve Gmail bildirimlerinin başlık/önizleme metni okunur. Aynı erişim aktif medya oturumunu bulup oynat/duraklat/önceki/sonraki kontrollerini kullanır.

## Veri kullanımı

Uygulamanın manifestinde internet izni yoktur. Moble Asistan bildirim içeriğini kendi sunucusuna göndermez. Bildirim metinleri uygulama belleğinde geçici olarak tutulur. Android konuşma tanıma sağlayıcısı sesli komutu işleyebilir; uygulama çevrimdışı tanımayı tercih eder, ancak sağlayıcının çevrimdışı desteğini garanti edemez.

Mesaj yanıtı kullanıcının sesli onayı olmadan gönderilmez. Gönderme işlemi yalnızca kaynak bildirimin hızlı yanıt eylemi varsa çalışır. Tam e-posta kutusu, geçmiş mesajlar veya uygulama bildirimi dışındaki içerikler okunmaz.

## İzinleri kapatma

Mikrofon izni Android uygulama izinlerinden kapatılabilir. Bildirim erişimi Android Bildirim Erişimi ayarlarından kapatılabilir. İzinler kapatıldığında ilgili özellikler çalışmaz.

## Dağıtım ve güvenlik uyarıları

GitHub Releases üzerinden indirilen APK, Google Play tarafından incelenmiş veya Play Protect tarafından doğrulanmış sayılmaz. Android, imza/geliştirici tanınmadığında uyarı gösterebilir. Bu proje uyarıyı gizlemez veya Play Protect’i devre dışı bırakmaz. Google Play’de dağıtım için Play Console hesabı, imzalı yayın ve mağaza incelemesi gerekir.
