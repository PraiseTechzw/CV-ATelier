# Security Policy

## Supported Versions

Security updates are provided for the latest released version on the [Releases page](../../releases/latest).

| Version | Supported |
| --- | --- |
| Latest release (`v1.x.y`) | ✅ Supported |
| Older releases | ⚠️ Please upgrade to the latest APK |

## Reporting a Vulnerability

Please **do not** open a public GitHub issue for security vulnerabilities.

Instead, report potential security issues privately by emailing **Praise Masunga** at:

- **Email**: `praisemasunga8@gmail.com`
- **Subject**: `[CV Atelier Security] Short summary`

Please include:
- A clear description of the vulnerability and its potential impact.
- Steps to reproduce or a minimal proof of concept.
- Affected app version/tag and Android version.

We aim to acknowledge reports within **72 hours** and share a remediation plan or release timeline once confirmed.

## Security Practices in CV Atelier

- **No hardcoded secrets**: API keys, keystores, and signing passwords are never committed to source control. Release signing uses GitHub Actions secrets (`KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`).
- **Firebase App Check & zero-trust Firestore rules**: Cloud AI and database access are protected with App Check and authenticated per-user security rules.
- **Google Sign-In via Credential Manager**: User authentication uses Jetpack Credential Manager rather than anonymous access.
- **Zero-permission media selection**: Job advert image scanning uses the Android Photo Picker (`ActivityResultContracts.PickVisualMedia`) rather than broad storage permissions.
- **Safe release artifacts**: Every automated GitHub Release includes a `SHA256SUMS.txt` file so users can verify APK integrity before installing.
- **Safe rendering in GitHub Pages**: `docs/assets/app.js` updates release metadata using `textContent` rather than injecting raw HTML.
