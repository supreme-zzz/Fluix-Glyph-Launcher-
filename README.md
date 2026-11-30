# Fluix Launcher

Minimalist Android launcher built with Kotlin & Jetpack Compose.

- **Icon**: White background, sharp black 4-point star.
- **Home screen**: Untouched wallpaper, search bar + optional pinned shortcuts only.
- **Drawer**: Swipe up or type to filter. Smart time-bucket suggestions, biometric Private apps, A-Z list.
- **Settings**: Features & customization inside the Fluix app (no app list or search clutter).

## Build & Release (GitHub Actions)

1. Generate a signing keystore locally (never commit it):
   ```bash
   keytool -genkey -v -keystore fluix.jks -keyalg RSA -keysize 2048 -validity 10000 -alias fluix
   base64 -w 0 fluix.jks
   ```
2. Add repository secrets in GitHub:
   - `KEYSTORE_BASE64`
   - `KS_PASS`
   - `KEY_ALIAS`
   - `KEY_PASS`
3. Push to `main`. Actions builds `Fluix.apk`, `fluix-web-bundle.zip`, and `version.json` under the rolling `latest` release.
