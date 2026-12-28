# Contributing to CV Atelier

Thank you for contributing to **CV Atelier**, built and maintained by **Praise Masunga**.

## Code of Conduct

By participating in this project, you agree to abide by the [Code of Conduct](CODE_OF_CONDUCT.md).

## Getting Started

1. Fork the repository and create a branch from `main` (e.g., `feat/pdf-bookmarks` or `fix/image-crop`).
2. Open the project in Android Studio using JDK 21 and Android SDK 37.
3. Run the local unit test suite before pushing:

   ```bash
   ./gradlew :app:testDebugUnitTest
   ```

4. Build the debug APK to verify everything compiles cleanly:

   ```bash
   ./gradlew :app:assembleDebug
   ```

## Commit Message Convention

CV Atelier uses **Conventional Commits** so our automated release workflow (`.github/workflows/release.yml`) can compute the next Semantic Version tag and generate categorized changelogs and release notes automatically:

| Prefix | Example | Version Bump | Changelog Section |
| --- | --- | --- | --- |
| `feat:` | `feat: add cover letter tone selector` | **minor** | ✨ New Features |
| `fix:` | `fix: preserve certificates on export` | **patch** | 🐛 Bug Fixes |
| `style:` | `style: refine dark mode neumorphic shadows` | **patch** | 🎨 Design & Polish |
| `perf:` | `perf: downscale oversized screenshots earlier` | **patch** | ⚡ Performance |
| `refactor:` | `refactor: streamline job parser state` | **patch** | ♻️ Refactoring |
| `docs:` | `docs: update APK install guide` | *(none on docs-only push)* | 📚 Documentation |
| `test:` | `test: add job image merge coverage` | **patch** | 🧪 Tests |
| `chore:` / `ci:` | `ci: cache gradle wrapper in actions` | **patch** | 🧰 Maintenance & CI |
| `feat!:` / `BREAKING CHANGE:` | `feat!: change export filename schema` | **major** | 🚨 Breaking Changes |

## Pull Request Guidelines

- Keep pull requests focused and concise.
- Use the [Pull Request Template](.github/PULL_REQUEST_TEMPLATE.md).
- For UI changes, verify both **light** (`#E8EDF4`) and **dark** (`#1B2029`) Neumorphic themes and keep interactive touch targets at least `48 dp × 48 dp`.
- Add unit tests for new parsing, formatting, or state-management logic.
- Do not commit secrets, `local.properties`, API keys, or production keystores.
- Do not modify `signingConfigs` or `debug.keystore` in pull requests.

## Reporting Bugs & Requesting Features

Please use the structured issue forms under `.github/ISSUE_TEMPLATE/` so reports include the Android version, app version/tag, and reproduction steps.

## Maintainer

**Praise Masunga** — `praisemasunga8@gmail.com`
