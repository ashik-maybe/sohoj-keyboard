# Releasing Sohoj Keyboard

Releases are fully automated by GitHub Actions. You do **not** need the keystore on your computer to publish an update — the signing key is stored encrypted in this repository's GitHub Secrets.

## How to publish

Option A — push a version tag (recommended):

```bash
git tag v1.0.1
git push origin v1.0.1
```

Any tag matching `v*` starts `.github/workflows/release.yml`. It builds the APKs, signs them, writes `SHA256SUMS.txt`, and publishes a GitHub Release automatically.

Option B — run manually from GitHub:

1. Open **Actions → Release → Run workflow**.
2. Enter the tag (for example `v1.0.1`).
3. Enable **Publish GitHub release**.
4. Click **Run workflow**.

With **Publish** disabled, the workflow builds and signs the APKs and uploads them as the `signed-apks` artifact without creating a release.

## Signing

The workflow uses these encrypted repository Secrets (values are never stored in the repo):

- `SOHOJ_KEYSTORE_BASE64`
- `SOHOJ_STORE_PASSWORD`
- `SOHOJ_KEY_ALIAS`
- `SOHOJ_KEY_PASSWORD`

Do not delete or rotate these secrets unless you intend to change the app's signing identity. Changing them means existing users must uninstall and reinstall to update.

Signing certificate SHA-256:

```text
7D:70:9E:0F:BA:7B:69:7C:73:26:9B:82:34:CA:F1:4B:46:46:A0:2B:5A:2F:3B:A2:C9:00:09:AD:83:E5:07:3E
```

## Release assets

Each release contains five signed APKs:

- `app-universal-release.apk` — works on all devices
- `app-armeabi-v7a-release.apk`
- `app-arm64-v8a-release.apk`
- `app-x86-release.apk`
- `app-x86_64-release.apk`

plus `SHA256SUMS.txt` so users can verify downloads.

The app has no native libraries, so the ABI builds are functionally identical; the universal APK is recommended for most users.
