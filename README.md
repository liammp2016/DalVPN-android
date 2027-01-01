# DalVPN

A native Android WireGuard client built with Java, the official WireGuard tunnel backend, and Material Design 3 components.

<small><img src="DALVPN img.png" alt="DalVPN App Icon"></small>

## Features
- Import WireGuard configuration text by pasting it.
- Import a WireGuard configuration from an HTTPS URL.
- Validate configuration syntax before saving.
- Store configuration using AndroidX EncryptedSharedPreferences.
- Connect and disconnect through the WireGuard GoBackend.
- Material Design 3-inspired dark interface.

## Build
Open this repository in Android Studio with JDK 17 and Android SDK 35 installed. The project uses Android Gradle Plugin 8.6.1 and Gradle 8.7.

GitHub Actions builds a debug APK on pushes, pull requests, and manual workflow dispatch. The build step retries up to three times for transient failures and uploads the APK as the `DalVPN-debug` artifact.

## Security
- URL imports require HTTPS and are limited to 64 KiB.
- Only import URLs from providers you trust.
- WireGuard configurations contain private keys. Never publish them, commit them, or share URLs containing access tokens.
- Redirects are not followed by the importer.
## License
MIT
