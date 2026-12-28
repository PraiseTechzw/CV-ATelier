## Summary

<!-- Briefly describe what this pull request changes and why. -->

## Type of Change (Conventional Commits)

<!-- Checking the right type helps keep automated SemVer releases and changelogs accurate. -->

- [ ] `feat:` New feature (bumps minor version)
- [ ] `fix:` Bug fix (bumps patch version)
- [ ] `style:` UI / Neumorphic polish (bumps patch version)
- [ ] `perf:` Performance improvement (bumps patch version)
- [ ] `refactor:` Code refactoring (bumps patch version)
- [ ] `docs:` Documentation / GitHub Pages update
- [ ] `test:` Unit or Robolectric test update
- [ ] `ci:` / `chore:` Build, Gradle, or GitHub Actions change
- [ ] `BREAKING CHANGE:` Breaking change (bumps major version)

## Related Issue

<!-- e.g., Closes #123 -->

## Checklist

- [ ] Unit tests pass locally (`./gradlew :app:testDebugUnitTest`)
- [ ] Debug APK builds cleanly (`./gradlew :app:assembleDebug`)
- [ ] Checked **light** and **dark** Neumorphic themes (if UI changed)
- [ ] Maintained `48 dp × 48 dp` minimum touch targets and content descriptions
- [ ] No hardcoded API keys, keystores, or `local.properties` committed
- [ ] `signingConfigs` and `debug.keystore` remain untouched
