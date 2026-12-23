# KURD Keyboard

Native Android Input Method Service (IME) built with **Kotlin**, **Android IME**, and **Jetpack Compose**.

## Features
- **Real Android System Keyboard (`KurdKeyboardService`)** — Enable in Android settings and set as your default keyboard across any app.
- **3 Complete Languages** — Kurdish Sorani (`کوردی سۆرانی`, RTL), English (LTR), and Arabic (`العربية`, RTL) with dedicated visible keys and zero long-press required for basic numbers or symbols.
- **2 Themes Only** — Pure **Black** and pure **White** monochrome themes.
- **Font Toolbar Above Keys** — Horizontally scrollable, searchable Unicode font styles with `Aa` previews. Kurdish Sorani and Arabic preserve their authentic spelling where Unicode has no styled equivalent.
- **Suggestions Without Auto-Correct** — Offline local dictionary and next-word predictions for all three languages. **Auto-correct is OFF by default.**
- **Emoji Search & Emoticons** — Local keyword search (EN/CKB/AR), categories, skin-tone & gender variations, recents, favorites, and classic text emoticons.
- **Offline Stickers & Configurable GIFs** — Bundled offline sticker pack (`CommitContent` + Share fallback). External GIF search (Tenor API v2 / GIPHY API v1) is honestly disabled until you configure your own API key inside **Settings → GIF Provider**.
- **Voice Typing & Clipboard** — Device `SpeechRecognizer` dictation with clear permission disclosure, plus local password-aware clipboard history.
- **Privacy First** — No ads, no subscriptions, no AI, and no hidden cloud sync.

## Publishing an Installable APK via GitHub Releases
The workflow at `.github/workflows/android-release.yml` builds, tests, verifies, and attaches the raw installable APK (Android 9.0+, e.g., `KURD-Keyboard-v1.0.2.apk`) directly to a GitHub Release on every push to `main`/`master` or when you push a version tag:

```bash
git tag v1.0.2
git push origin v1.0.2
```

You can also trigger a manual build from the **Actions** tab → **Build and Release KURD Keyboard APK** → **Run workflow**.

### Optional: Signed Release APK Secrets
Never commit signing keys or passwords to GitHub. To produce a signed release APK instead of a debug APK in GitHub Actions, add these **Repository Secrets**:
- `RELEASE_KEYSTORE_BASE64` — Base64-encoded contents of your `.jks` upload keystore.
- `STORE_PASSWORD` — Keystore password.
- `KEY_PASSWORD` — Upload key password (alias must be `upload`).
