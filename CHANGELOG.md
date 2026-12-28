# Changelog

All notable changes to **CV Atelier** (built by **Praise Masunga**) are documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and releases use [Semantic Versioning](https://semver.org/).

## [v1.1.0] — 2026-12-28

[Full diff: `v1.0.1...v1.1.0`](https://github.com/PraiseTechzw/CV-ATelier/compare/v1.0.1...v1.1.0)

### ✨ New Features
- add manifest and service worker to pages workflow (`a54f2e3`)

## [v1.0.1] — 2026-12-28

[Full diff: `v1.0.0...v1.0.1`](https://github.com/PraiseTechzw/CV-ATelier/compare/v1.0.0...v1.0.1)

### 🧰 Maintenance & CI
- validate GitHub Pages enablement in deployment workflow (`e224f46`)

## [v1.0.0] — 2026-12-28

### ✨ New Features
- **CV Vault & Multi-Page PDF Studio:** Import master PDFs via picker or Android Share (`SEND` / `VIEW`), preview every page offline with `PdfRenderer`, edit base CV details, relink local PDFs, and export or print publication-ready PDFs.
- **AI Tailor Studio:** Tailor CVs truthfully to any job description using Firebase AI Logic (`gemini-4-hydrogen` with automatic failover to `gemini-3.5-flash-lite`) with real-time ATS keyword alignment scoring and offline re-scoring.
- **Scan Job Advert Images:** Pick or share screenshots/photos of job posters using the permission-free Android Photo Picker; Gemini Vision extracts the role, company, full requirements, and recruiter email straight into Tailor Studio.
- **Full-Fidelity Certificate Preservation:** Automatically preserves certifications, languages, awards, and references — and detects/appends original scanned certificate pages plus extra attached PDF/image files on export.
- **Autonomous AI Application Agent:** One-tap 4-step workflow that tailors your CV, attaches certificates, drafts tailored Gmail & WhatsApp messages, and builds interview questions + a pre-apply checklist for human approval.
- **Gmail Apply & Application Tracker:** Direct Gmail compose handoff with attached CV PDF, auto-extracted recruiter emails, AI cover email rewriting, follow-up reminders, stage pipeline tracking, and manual logging.
- **WhatsApp Channels Hub:** Save favorite job channel links offline, smart-paste or share job posts to clean emojis/formatting, and share tailored PDFs back to WhatsApp.
- **Cloud Sync & Auth:** Google Sign-In via Jetpack Credential Manager backed by zero-trust Firebase Firestore security rules and App Check protection.

### 🎨 Design & Polish
- Full **Neumorphic (Soft UI)** design system with light (`Mist Alabaster`) and dark (`Deep Slate Studio`) themes.
- **3D Perspective Animated Splash Screen** with fanning Certificate & ATS Variant sheets, depth-sorted orbiting spheres, glass sheen sweep, and tap-to-skip.
- Custom 3D clay sticker illustrations across Vault, Tailor, Variants, Tracker, WhatsApp Channels, Certificates, and AI Agent.
- Animated gradient headers, laser-beam job image scanner card, width-responsive shimmer loading skeletons, animated 4-step AI Agent radar stage, unified empty/error states, and smooth tab transitions.

### 🧰 Maintenance & CI
- Automated GitHub Actions pipelines for **CI Testing**, **Semantic Tagging & Release Notes**, **Installable APK Builds** (with SHA-256 checksums), **GitHub Pages Deployment**, and weekly **Dependabot** updates.
- Complete GitHub community standards suite (README, MIT License, Contributing, Code of Conduct, Security Policy, Support, Issue Forms, PR Template, CODEOWNERS).
