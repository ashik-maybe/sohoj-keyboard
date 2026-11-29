# AGENTS.md

Instructions for AI agents and automated contributors working in this repository.

## Project

Sohoj Keyboard is a small, local Android keyboard. It is GPL-3.0-only. Some inherited files remain Apache-2.0; those notices must be preserved. Keep the repository focused on a small, fast, low-resource app.

## Working rules

- Work on `main` unless the user explicitly asks for another branch.
- Keep changes small and atomic, one logical change per commit.
- Use conventional commit messages.
- Do not commit build outputs, Gradle caches, keystores, passwords, or local configuration files.
- Do not add dependencies without an explicit reason and user approval.
- Prefer the existing style and structure over introducing new patterns.
- If a task is ambiguous, ask before making a large or hard-to-reverse change.

## Building and testing

A self-contained development image is defined in `Containerfile`. Build or reuse it:

```bash
podman build -f Containerfile -t sohoj-dev:latest .
```

Run Gradle through the container, mounting the repository and Gradle cache:

```bash
podman run --rm \
  -v "$PWD:/workspace:Z" \
  -v "$HOME/.gradle:/root/.gradle:Z" \
  sohoj-dev:latest \
  sh -c './gradlew testDebugUnitTest assembleDebug assembleRelease --no-daemon'
```

Before declaring a change complete:

- Unit tests pass.
- Debug and release builds pass.
- If minSdk or targetSdk changed, verify with `aapt dump badging` on a built APK.
- For user-visible changes, install on a connected device with `adb install -r`, launch the app, and check logcat for FATAL/crashes.

## Versioning

- The version lives in `app/build.gradle`: `versionCode` and `versionName`.
- Bump both together, in a dedicated commit.
- Release tag format is `vX.Y`, matching `versionName`.
- Do not change a version without committing it first.

## Releasing

Releases are automated by `.github/workflows/release.yml`. Pushing a `v*` tag builds, signs, checksums, and publishes the GitHub Release.

- Signing material is stored as encrypted GitHub Secrets. Never add a keystore, password, or decoded secret to the repository.
- **Ask the user for explicit approval before pushing a release tag.**
- Never edit generated release assets by hand.
- `RELEASE.md` documents the release process; keep it accurate.

## Licensing and attribution

- Root `LICENSE` is GPL-3.0-only.
- `THIRD_PARTY_NOTICES.md` contains inherited Apache-2.0 notices and attribution.
- Preserve existing copyright/license headers in all files.
- Keep README, PRIVACY.md, RELEASE.md, and store metadata aligned with actual behavior.

## Communication

- Do not open pull requests or post comments on PRs/issues unless the user explicitly asks.
- Report findings and verification evidence plainly; do not claim success without a command you actually ran.

## Change policy

- Ask before broad refactors, architecture changes, stack changes, re-adding removed functionality, or changes that affect many files.
- Respect deliberate prior decisions in the repository; do not reverse them without instruction.
- Keep the app small and dependency-light.
