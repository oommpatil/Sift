# Sift

Personal Android assistant, opened by holding the power button (assist gesture). Freezes the screen, reads it with Tesseract OCR on the device, and lets you select text directly on it: Copy, Share, Search (DuckDuckGo), Open (link/email/phone), Define (Wiktionary) and Translate into English (MyMemory). It also scans QR codes.

- Package `com.om.assist`, label Sift, Android 10+, arm64 only
- OCR: Tesseract 4.7.0, automatic language detection; pin up to 3 languages to be checked first
- No Google services. Text is read on the device; Define and Translate send it to `en.wiktionary.org` and `api.mymemory.translated.net`, and Search opens DuckDuckGo
## Build

> The source here is older than the latest release APK.

No Gradle or Android Studio. On Ubuntu as root:

    bash build.sh        # output: build/Sift.apk

`sift.keystore` is deliberately not in the repo. To update an app you already installed, put your own `sift.keystore` next to `build.sh` before building (same key is required). Otherwise a new one is generated and you must uninstall the old app first.

See `HANDOFF.md` for current state, pending work and gotchas.
