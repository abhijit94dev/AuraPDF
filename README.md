<div align="center">

# AuraPDF

**A Lightweight, Fast, 100% Offline Android PDF Reader & Creator**

*Powered by a Pure Rust Core Engine (`aurapdf-core`) & Modern Kotlin Jetpack Compose*

[![Platform](https://img.shields.io/badge/Platform-Android%208.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://github.com/abhijit94dev/AuraPDF/releases)
[![Core](https://img.shields.io/badge/Core-Rust%20%2B%20UniFFI-DEA584?style=for-the-badge&logo=rust&logoColor=black)](https://github.com/abhijit94dev/AuraPDF)
[![UI](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://github.com/abhijit94dev/AuraPDF)
[![Privacy](https://img.shields.io/badge/Network-100%25%20Offline-00C853?style=for-the-badge&logo=shield&logoColor=white)](#security--privacy-by-design)
[![License](https://img.shields.io/badge/License-MIT%20%2F%20Apache--2.0-blue?style=for-the-badge)](LICENSE)

[Download Latest APK](https://github.com/abhijit94dev/AuraPDF/releases) • [Report a Bug](mailto:One94community@gmail.com) • [Request Feature](mailto:One94community@gmail.com)

</div>

---

## Overview

**AuraPDF** (`com.one94.aurapdf`) is a privacy-first, zero-telemetry mobile PDF workbench built for speed and distraction-free reading. By pairing an isolated Rust rendering and manipulation core with an intuitive Adobe-inspired Kotlin Jetpack Compose interface, AuraPDF delivers crisp typography, smooth book-style reading, and essential PDF creation tools without requiring an internet connection.

---

## Key Features

| Category | Capabilities |
| :--- | :--- |
| **Book-Like Reading** | Seamless toggle between **Horizontal Book Swipe** and **Vertical Continuous Scroll**, pinch-to-zoom, and double-tap zoom with crisp tile re-rendering. |
| **Eye-Comfort Themes** | Switch instantly between **Pure Dark**, **Warm Sepia**, and **Light** reading modes for comfortable long reading sessions. |
| **Smart Navigation** | Auto-saved reading progress (`Page X of Y`), interactive page scrubber, PDF Table of Contents, page text extraction, and quick bookmarking. |
| **Images to PDF** | Select multiple photos from the gallery or capture scans with the camera to compile clean, multi-page PDF documents. |
| **Merge & Split** | Combine multiple PDFs into one file or extract custom page ranges (e.g., `1-3, 5, 7-9`) with intact document structure. |
| **Quick Note to PDF** | Generate A4 or Letter PDFs directly from text with native **English, Bengali (HarfRust + Noto Sans Bengali), and Unicode** shaping. |

---

## Security & Privacy by Design

- **100% Offline & Zero Telemetry:** Strictly no `INTERNET` or `ACCESS_NETWORK_STATE` permissions exist in `AndroidManifest.xml`. Your documents never leave your phone.
- **Biometric & PIN App Lock:** Optional device authentication on launch powered by `androidx.biometric.BiometricPrompt`.
- **ISO 32000-2 AES-256 Encryption:** Open password-protected PDFs and export new or existing files with strong AES-256 encryption.
- **Scoped Storage (SAF) & Atomic Saves:** Uses Android Storage Access Framework (`OpenDocument` / `CreateDocument`) without broad external storage permissions, backed by write-fsync-rename atomic file staging to prevent corruption.

---

## Project Architecture

```text
AuraPDF/
├── aurapdf-core/       # Rust UniFFI library wrapping isolated PDF core crates + HarfRust Bengali shaping
├── aurapdf-android/    # Kotlin Jetpack Compose Android app (com.one94.aurapdf)
├── LICENSE             # Dual MIT / Apache-2.0 license overview
└── NOTICE              # Upstream and third-party open-source attributions
