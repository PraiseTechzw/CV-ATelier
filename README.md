<div align="center">

# CV Atelier

**Native Android AI-powered CV tailoring, certificate preservation, PDF studio, and job application workspace — crafted with a Neumorphic (Soft UI) design system.**

Built by **Praise Masunga**

[![Android CI](../../actions/workflows/ci.yml/badge.svg)](../../actions/workflows/ci.yml)
[![Automated Release](../../actions/workflows/release.yml/badge.svg)](../../actions/workflows/release.yml)
[![GitHub Pages](../../actions/workflows/pages.yml/badge.svg)](../../actions/workflows/pages.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-3B82F6.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024--37)-22C55E.svg)](#requirements)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF.svg)](#architecture--tech-stack)

[Download Latest APK](../../releases/latest) · [Changelog](CHANGELOG.md) · [Contributing](CONTRIBUTING.md) · [Security](SECURITY.md) · [Support](SUPPORT.md)

</div>

---

## Highlights

- **Neumorphic (Soft UI) Design System** — Dual-shadow raised and recessed surfaces with full light (`#E8EDF4`) and dark (`#1B2029`) themes, accessible contrast, and 48 dp+ touch targets.
- **3D Animated Splash Screen** — Layered perspective stack featuring the brand crest and fanning Certificate/ATS sheets with depth-sorted accents and tap-to-skip.
- **AI CV Tailoring & Autonomous Application Agent** — Tailors your CV to any role using Firebase AI Logic (`gemini-4-hydrogen` with automatic `gemini-3.5-flash-lite` failover) while keeping your tone authentic.
- **Certificate Preservation** — Preserves attached certificates and credentials across tailored variants instead of stripping them out.
- **Job Advert Image Scanner** — Pick a screenshot with the zero-permission Android Photo Picker or share an `image/*` post directly into CV Atelier to extract job details automatically.
- **Native PDF Studio** — Preview, organize, and export polished, ATS-ready PDFs offline using native Android PDF APIs.
- **Gmail & WhatsApp Channels** — Prepare and send email applications and monitor/parse opportunities shared from WhatsApp channels.
- **Application Tracker** — Track submitted applications, statuses, and follow-ups with Google Sign-In and Cloud Firestore sync.

---

## Install the APK

1. Open the [Releases page](../../releases/latest).
2. Download **`CV-Atelier-vX.Y.Z-android.apk`** (and optionally `SHA256SUMS.txt` to verify integrity).
3. On your Android device (Android 7.0 / API 24 or newer), tap the downloaded APK and allow **Install unknown apps** if prompted.

Verify the checksum (optional):

```bash
sha256sum -c SHA256SUMS.txt
```

---

## Automated GitHub Actions, Changelogs, Releases & Pages

This repository ships with zero-touch automation under `.github/`:

| Workflow | Trigger | What it does |
| --- | --- | --- |
| **Android CI** (`.github/workflows/ci.yml`) | Push / PR to `main` or `master` | Restores `debug.keystore` (or generates a CI debug key), runs unit tests (`:app:testDebugUnitTest`), builds `:app:assembleDebug`, and uploads the APK & test report artifacts. |
| **Automated Release** (`.github/workflows/release.yml`) | Push to `main`/`master` (non-doc changes), `v*.*.*` tag, or manual dispatch | Uses `.github/scripts/generate_changelog.py` to compute the next SemVer tag from Conventional Commits, updates `CHANGELOG.md`, builds installable APK(s), generates `SHA256SUMS.txt`, creates an annotated git tag, and publishes a GitHub Release with categorized notes. |
| **GitHub Pages** (`.github/workflows/pages.yml`) | Push to `main`/`master` affecting `docs/` or manual dispatch | Deploys the responsive Neumorphic landing site in `docs/` (with live latest release APK detection and light/dark theme toggle). |
| **Dependabot** (`.github/dependabot.yml`) | Weekly schedule | Keeps Gradle dependencies and GitHub Actions up to date. |

### Enabling Automation on a New GitHub Repository

1. **Actions write access**: Go to **Settings → Actions → General → Workflow permissions** and select **Read and write permissions**.
2. **GitHub Pages**: Go to **Settings → Pages → Build and deployment → Source** and select **GitHub Actions**.

### Optional Signed Release APK Secrets

By default, every release publishes an installable `CV-Atelier-vX.Y.Z-android.apk` signed with `debugConfig`. To also build and attach a production-signed `CV-Atelier-vX.Y.Z-release.apk`, add these repository secrets under **Settings → Secrets and variables → Actions**:

| Secret | Purpose |
| --- | --- |
| `GOOGLE_SERVICES_JSON_BASE64` | Base64-encoded contents of `app/google-services.json` so CI and release APKs include Firebase Auth, Firestore, and AI Logic config |
| `KEYSTORE_BASE64` | Base64-encoded contents of your release upload keystore (`.jks`) |
| `STORE_PASSWORD` | Keystore password |
| `KEY_PASSWORD` | Key password |

### How Semantic Versions & Changelogs Are Generated

Use [Conventional Commits](https://www.conventionalcommits.org/) on `main`:

- `feat:` → bumps **minor** (`1.0.0` → `1.1.0`)
- `fix:`, `perf:`, `refactor:`, `style:` → bumps **patch** (`1.0.0` → `1.0.1`)
- `feat!:` or `BREAKING CHANGE:` in commit body → bumps **major** (`1.0.0` → `2.0.0`)

`.github/scripts/generate_changelog.py` groups commits into categorized release notes (`Breaking Changes`, `New Features`, `Design & Polish`, `Bug Fixes`, `Performance`, `Refactoring`, `Documentation`, `Tests`, `Maintenance & CI`, and `Other Updates`) with install steps and checksums.

---

## Architecture & Tech Stack

- **Language & UI**: Kotlin, Jetpack Compose, Material 3 + custom Neumorphic design system
- **Concurrency & State**: Kotlin Coroutines, `StateFlow`, `collectAsStateWithLifecycle`, MVVM
- **Backend & AI**: Firebase Authentication (Google Sign-In via Credential Manager), Cloud Firestore, Firebase AI Logic & App Check
- **Media & Documents**: Android Photo Picker (`PickVisualMedia`), `ImageDecoder`/`BitmapFactory` safe downscaling, native Android PDF rendering
- **Build & Tooling**: Gradle 9.3.1 (Kotlin DSL), Version Catalog, JDK 21 in CI, `compileSdk` / `targetSdk` 37, `minSdk` 24

---

## Requirements

- **Android device**: Android 7.0 (API 24) or higher
- **Local development**: Android Studio with JDK 21, Android SDK 37
- **Run unit tests**:

```bash
./gradlew :app:testDebugUnitTest
```

- **Build debug APK**:

```bash
./gradlew :app:assembleDebug
```

---

## Community & Project Standards

- [CHANGELOG.md](CHANGELOG.md) — Release history and categorized notes
- [CONTRIBUTING.md](CONTRIBUTING.md) — Contribution workflow and Conventional Commits guide
- [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) — Community standards
- [SECURITY.md](SECURITY.md) — Vulnerability reporting and security posture
- [SUPPORT.md](SUPPORT.md) — Troubleshooting and contact info
- [LICENSE](LICENSE) — MIT License

---

## Author

Built and maintained by **Praise Masunga** (`praisemasunga8@gmail.com`).
