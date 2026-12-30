# Building NewsReel Studio PRO AI (Android APK)

## 1. Prerequisites
- Android Studio Ladybug / Meerkat (or Command-line Android SDK 37 + JDK 21)
- `app/google-services.json` linked to your Firebase project (for Google Sign-In, Firebase Auth, and Firebase AI Logic Gemini access)
- Optional: **Sarvam AI** subscription key for `bulbul:v4-flash` 48kHz Tamil & Indian English voices

## 2. Configure API Keys (Secrets Panel or In-App)
- **In AI Studio:** Add `SARVAM_API_KEY` in the **Secrets** panel (mapped via `.env` / `BuildConfig.SARVAM_API_KEY`).
- **Directly on Phone:** Open **Audio -> Set Sarvam Key** or **Settings -> Sarvam AI Bulbul v4 Voice Key** to save your key privately on-device.
- Gemini features (AI Script Rewrite, Viral Thumbnail Generator, Multi-AI Chat Hub) use **Firebase AI Logic** with App Check—no Gemini API key is required.

## 3. Build APK Locally
```bash
chmod +x ./gradlew
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```
The output APK is written to:
`app/build/outputs/apk/debug/app-debug.apk`

## 4. Automated APK Build on GitHub Actions
Pushing to `main` (or running the workflow manually from **Actions -> Build NewsReel Studio PRO APK**) compiles unit tests, builds the APK, and uploads the **`NewsReel-Studio-PRO-APK`** downloadable artifact.

### Optional Repository Secrets in GitHub
- `GOOGLE_SERVICES_JSON`: Contents of `app/google-services.json`
- `DEBUG_KEYSTORE_BASE64`: Base64 of `debug.keystore` matching Firebase SHA-1
- `FIREBASE_APPCHECK_DEBUG_TOKEN`: Registered Firebase App Check debug token
- `SARVAM_API_KEY`: Optional Sarvam AI key baked into CI builds
- `RELEASE_KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_PASSWORD`: Optional upload keystore (`upload` alias) for signed release APKs
