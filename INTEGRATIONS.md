# Android Entegrasyonları (INTEGRATIONS)

- **Varsayılan Dijital Asistan (`VoiceInteractionService` / `VoiceInteractionSessionService`):** `RoleManager.ROLE_ASSISTANT` üzerinden seçilebilir. Kilit ekranında özel veri göstermeden güvenli dinleme başlatır.
- **Ön Plan Mikrofon Servisi (`LycusVoiceService`):** `foregroundServiceType="microphone"` ile görünür bildirim altında çalışır; `Durdur` düğmesiyle anında kapanır.
- **Hızlı Ayarlar Kutucuğu (`LycusTileService`):** Bildirim panelinden tek dokunuşla dinlemeye geçiş.
- **Medya Kontrolü (`MediaController`):** `AudioManager` media tuşlarıyla duraklatma, devam, sonraki/önceki parça, ileri/geri sarma (`KEYCODE_MEDIA_FAST_FORWARD`/`REWIND`) ve ses ayarı.
- **Uygulama İçi Entegrasyonlar (`AppCapabilityRegistry` / `AppIntegrationExecutor`):** Gemini, Gmail, YouTube, Spotify, WhatsApp, Haritalar, Chrome, Kamera, Saat ve Takvim için resmî intent / paylaşım / pano yedek akışları.
- **Bulut Yapay Zekâ:** Firebase AI Logic (`App Check` korumalı, istemciye gömülü API anahtarı yok).
- **Kullanılmayan / Yasaklı İzinler:** `BIND_ACCESSIBILITY_SERVICE`, `BIND_NOTIFICATION_LISTENER_SERVICE`, `SEND_SMS`, `READ_SMS`, `READ_CALL_LOG`, `REQUEST_INSTALL_PACKAGES`, `QUERY_ALL_PACKAGES` tanımlı değildir.
