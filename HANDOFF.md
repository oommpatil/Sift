# Sift: handoff for a new Claude chat

To continue: upload this zip and say "Read HANDOFF.md and continue Sift."

## Goals
- A personal Android assistant APK opened by holding the power button. Target: recent Android (minSdk 29).
- No Google services; search goes to DuckDuckGo.
- Circle to Search feel: freeze the screen, select text directly on it.
- All in one: reads any language, automatically.
- Settings and overlay polished like a billion-dollar company's app. Works in landscape.
- Runs as a ready APK; no CI / GitHub build step is wanted.
- Voice/dictation was built, then dropped on request. Do not add it back unasked.

## Current state (package com.sift.assist, label Sift)
- Overlay: screenshot OCR, tap / drag / box selection, drag handles, Copy, Share, Search, All, Open (link, email, phone).
- Define (single word): Wiktionary online, all languages it has, follows forms such as running -> run.
- OCR: Tesseract 4.7.0, offline. English normal + inverted, plus up to 3 of 20 chosen languages (default Hindi), in parallel.
- Internet is used by the app only for en.wiktionary.org (res/xml/net.xml).
- Settings: home page and a Languages page with switches.

## Pending
1. Automatic language detection (promised, NOT built). Idea: read English first, find low-confidence lines, test other scripts on them, load only the one that fits. PaddleOCR is the alternative; packaging not checked.
2. OCR misses stylised text and text on busy backgrounds.
3. Latest builds were never tested by Claude on a device; rely on screenshots and Settings > Diagnostics log.

## Build
`bash build.sh` (needs apt and GitHub access). Output: build/Sift.apk.
Keep sift.keystore private (it is not in the repo); the same key is required to update the installed app.
Raise nothing in the manifest version unless needed; reinstalling over the old APK works.

## Gotchas
- dx cannot handle Java lambdas (crashes on device). Keep the Kotlin flags; avoid lambdas in .java files.
- Screen size from the session context can be stale in landscape.
- "Use text from screen" and "Use screenshot" must be on in assistant settings.
- StubRecognizer in Services.kt is required for Android to list the app as an assistant.
