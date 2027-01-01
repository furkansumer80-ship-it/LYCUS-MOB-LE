# Moble Asistan Android MVP

Moble Asistan is a local, rule-based Turkish voice assistant prototype. It does not call an LLM or send notification content to a Moble Asistan server. Android's configured speech recognition provider converts speech to text; availability and offline behavior depend on the phone/provider settings.

## Open and run

To install on Android, download `Moble-Asistan.apk` from the latest GitHub Release. GitHub Actions builds the APK when this project is pushed to `main`. This is a direct GitHub download, not a Google Play reviewed app; Android or Play Protect may warn that the publisher is unverified. Moble Asistan does not hide or turn off that warning. See [PRIVACY.md](PRIVACY.md) for the permission and data details. To build manually, open this folder in Android Studio (JDK 17 and Android SDK 35 are needed), let Gradle sync, then run the `app` configuration.

On the phone, grant microphone permission and enable **Moble Asistan bildirim ve medya erişimi** under Android Notification Access. This access is used to read notifications and discover active media sessions. Android may also require the speech recognition provider to be installed and configured.

## Commands in this MVP

- `mesajları oku`, `WhatsApp mesajlarını oku`, `Instagram mesajlarını oku`
- `maili oku` (reads Gmail notification previews that arrived after access was enabled)
- `müziği duraklat`, `devam et`, `sonraki`, `önceki`
- `son mesaja cevap ver: ...` or `cevapla ...`, then say `gönder` or `iptal`

The command matcher is intentionally a sm
Replies are sent only through a free-form quick-reply action exposed by the source notification. WhatsApp often exposes this action; Instagram may not, depending on app version and notification type. Moble Asistan cannot read a full inbox, older messages, or messages for which the app supplies no notification. Gmail notification previews are not full email access. The MVP has a tap-to-tat run a persistent wake-word listener in the background.
all explicit set of Turkish phrases, not an understanding of every possible wording. Add new phrases in `LycusNotificationListener.handleCommand` as needed.
