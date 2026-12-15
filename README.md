# Sift

Personal Android assistant, opened by holding the power button (assist gesture). Freezes the screen, OCRs it offline with Tesseract, and lets you select text directly on it: Copy, Share, Search (DuckDuckGo), Open (link/email/phone) and Define (Wiktionary).

- Package `com.sift.assist`, label Sift, arm64 only
- OCR: Tesseract 4.7.0, English plus up to 3 of 20 chosen languages
- No Google services. The only network call is `en.wiktionary.org` (see `res/xml/net.xml`)

## Build
No Gradle or Android Studio. On Ubuntu as root:

    bash build.sh        # output: build/Sift.apk

`sift.keystore` is deliberately not in the repo. To update an app you already installed, put your own `sift.keystore` next to `build.sh` before building (same key is required). Otherwise a new one is generated and you must uninstall the old app first.

See `HANDOFF.md` for current state, pending work and gotchas.
