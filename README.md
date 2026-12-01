# AuraPDF (`com.one94.aurapdf`)

A lightweight, fast, 100% offline Android PDF Reader & Creator powered by an isolated Rust PDF engine (`aurapdf-core`) and Kotlin Jetpack Compose.

## Features

- **Book-Like & Continuous Reading:**
  - Seamless toggle between **Book Swipe** (horizontal page-by-page) and **Continuous Scroll** (vertical).
  - Pinch-to-zoom and double-tap zoom with crisp re-rendering.
  - Eye-comfort reading themes: **Dark**, **Sepia**, and **Light**.
  - Auto-saved reading progress (`Page X of Y`), page scrubber, PDF Table of Contents, text extraction, and bookmarking.
- **PDF Tools & Creation:**
  - **Images to PDF:** Compile gallery photos or camera scans into a clean PDF.
  - **Merge PDFs:** Combine multiple PDFs while preserving document structure.
  - **Split PDF:** Extract custom page ranges (e.g. `1-3, 5, 7-9`).
  - **Quick Note to PDF:** Create clean A4/Letter PDFs with full **English, Bengali (HarfRust + Noto Sans Bengali), and Unicode** support.

## Security & Privacy by Design

- **100% Offline & Zero Telemetry:** Strictly no `INTERNET` or `ACCESS_NETWORK_STATE` permissions in `AndroidManifest.xml`. Your documents never leave your device.
- **Android Biometric / PIN Lock:** Optional app lock via `androidx.biometric.BiometricPrompt`.
- **AES-256 PDF Encryption & Decryption:** Open password-protected PDFs and export AES-256 encrypted PDFs with CSPRNG seeds.
- **Scoped Storage (SAF) & Atomic Saves:** Uses Android Storage Access Framework (`OpenDocument` / `CreateDocument`) without broad external storage permissions, paired with write-fsync-rename atomic staging.

## Project Structure

- `aurapdf-core/` — Rust UniFFI library (`aurapdf_core`) wrapping the minimal isolated PDF core crates (`cos`, `crypt`, `filters`, `geom`, `model`, `content`, `fonts`, `render`, `organize`, `create`) and HarfRust Bengali shaping.
- `aurapdf-android/` — Kotlin Jetpack Compose Android application (`com.one94.aurapdf`).

## Building from Source

1. Clone upstream core crates beside this repo:
   ```bash
   git clone https://github.com/storytold/pdfcraft.git
   cp -r aurapdf-core pdfcraft/apps/aurapdf-core
   ```
2. Cross-compile Rust libraries for Android ABIs (`arm64-v8a`, `armeabi-v7a`, `x86_64`):
   ```bash
   cd pdfcraft
   cargo ndk -t arm64-v8a -t armeabi-v7a -t x86_64 --platform 26 -o ../aurapdf-android/app/src/main/jniLibs build --release -p aurapdf-core
   ```
3. Build Android APK & AAB:
   ```bash
   cd ../aurapdf-android
   ./gradlew assembleRelease bundleRelease
   ```

## Credits & License

- **Designed & Developed by:** Abhijit Das ([One94community@gmail.com](mailto:One94community@gmail.com))
- **Upstream PDF Core:** Built upon open-source core crates from [storytold/pdfcraft](https://github.com/storytold/pdfcraft) (`MIT OR Apache-2.0`).
- **License:** Dual-licensed under `MIT OR Apache-2.0`. See [LICENSE](LICENSE) and [NOTICE](NOTICE).
