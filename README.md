# RanEddie Authentication

Android authenticator MVP (Kotlin).

## Included
- TOTP (RFC 6238, 6 digits, 30-second period, HMAC-SHA1).
- Scan `otpauth://totp` QR codes with the camera.
- Import a QR code from an image.
- Add a Base32 setup key manually.
- Copy and remove accounts.
- Encrypt locally stored TOTP secrets with AES-GCM and Android Keystore.
- Unit tests for RFC 6238 vectors.
- GitHub Actions workflow to test and build a debug APK.

## Build
Open this repository in Android Studio or run the **Build Android APK** workflow under Actions. The artifact is named `raneddie-authentication-debug-apk`.

## RanEddie ID status
RanEddie ID sign-in is intentionally omitted for this initial version, as requested. The app opens directly to the authenticator. Sign-in can be added later when production OIDC details are ready.

## Security
This is an MVP, not a security-audited production authenticator. Do not use it as the only protection for critical accounts until it has been built, tested on devices, and independently reviewed.
