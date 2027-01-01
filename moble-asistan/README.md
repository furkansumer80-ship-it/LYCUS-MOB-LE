# Moble Asistan Android MVP

Moble Asistan is a rule-based Turkish voice assistant prototype. It has no LLM integration and the app manifest requests no internet permission. Android's configured speech recognition provider converts speech to text; the app requests offline recognition, but provider behavior depends on the phone.

## Download and setup

Download `Moble-Asistan.apk` from the latest GitHub Release. GitHub Actions runs command-rule unit tests and builds the APK when the project changes. This direct GitHub APK is not reviewed by Google Play; Play Protect may warn about an unverified app using notification access. Moble Asistan does not hide or disable that warning.

Open the app and grant microphone access when prompted. In **Kurulum**, open Android notification access settings and enable **Moble Asistan bildirim ve medya erişimi**. Android requires the user to switch this special permission on in system settings.

## Voice use

Start a foreground listening session from the main button. It continues while the app is visible; say **“dinlemeyi durdur”** or tap the button to stop. It does not keep the microphone active in the background.

Examples:

- `mesajları oku`, `WhatsApp mesajlarını oku`, `Instagram mesajlarını oku`, `maili oku`
- `son mesaja cevap ver: Tamam, geliyorum`, then `gönder` or `iptal`
- `müziği duraklat`, `devam et`, `sonraki`, `önceki`, `müziği değiştir`
- `15 saniye ileri sar`, `geri sar`, `şarkıyı başa al`
- `sesi artır`, `sesi kıs`, `sessize al`
- `müziği duraklat, sonra maili oku`

## Limits

Messages and email are read from Android notifications, not from full inboxes or history. Replies work only when the app's notification exposes a free-form quick-reply action. WhatsApp often provides one; Instagram availability depends on app version and notification type. A reply is prepared first and sent only after the user says `gönder`.

The command vocabulary is explicit and covered by unit tests; it does not understand every possible wording. Add aliases in `TurkishCommandParser` and add a test for each new behavior. See [PRIVACY.md](PRIVACY.md) for the data and permission details.
