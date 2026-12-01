# RanEddie Authentication

Android TOTP authenticator MVP built with Kotlin.

Features: scan authenticator QR codes, import QR images, add setup keys manually, generate RFC 6238 TOTP codes locally, and store secrets using Android Keystore-backed encryption.

Build with `gradle assembleDebug` or run the **Build Android APK** GitHub Actions workflow. The workflow uploads `app-debug.apk` as an artifact.

RanEddie ID sign-in is deliberately gated until the real OIDC issuer, client ID, and redirect URI are configured. This is an MVP and is not security-audited.