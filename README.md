# Sohoj Keyboard

A tiny local keyboard for Android: English QWERTY, Bangla phonetic, and an opt-in Bangla BSTI layout. No network access, no dictionary, no ads.

<img src="images/sohoj-keyboard-screenshot.png" alt="Sohoj Keyboard showing the Bangla phonetic layout" width="500" />

![Sohoj Keyboard demo](images/sohoj-keyboard-demo.gif)

## Install

Get the latest signed APK from [GitHub Releases](https://github.com/ashik-maybe/sohoj-keyboard/releases).

1. Install the APK and allow installation from unknown sources when prompted.
2. Open Android **Settings → Languages & Input → Keyboards**, enable **Sohoj Keyboard**.
3. Switch to Sohoj Keyboard from your keyboard switcher (usually a long-press on the space bar).

See [RELEASE.md](RELEASE.md) for versioning and the automated release process.

## Keyboards

| Layout | Default | Notes |
| :--- | :--- | :--- |
| English (US) QWERTY | Active | Standard Latin typing. |
| Bangla (Phonetic) | Enabled | Type Bangla with roman letters; case-sensitive, with automatic conjuncts. |
| Bangla (BSTI) | Opt-in | Fixed BDS 1738:2018 layout with a real Shift layer and long-press overlays. |

To add **Bangla (BSTI)**, open Sohoj Keyboard settings → **Languages**, add Bengali (BSTI), then select it from the keyboard switcher.

## Features

**Typing**
- English QWERTY and Bangla phonetic typing
- Opt-in Bangla BSTI layout with Shift layer and vowel/conjunct long-press overlays
- Bengali punctuation (দারি) and currency (৳) with Latin popups
- Number row and adjustable keyboard height

**Dictation (on-device)**
- Mic button on the alphabet keyboard (tap to start/stop)
- English dictation for English layout
- Bangla dictation for Bangla Phonetic and Bangla BSTI layouts
- Runs locally with bundled models (no network, no cloud speech service)

**Control**
- Swipe space to move the pointer
- Delete swipe
- Custom theme colors

**Privacy**
- Keeps all typing and dictation on your device
- No network permission, no dictionary download, no analytics
- Minimal permissions (vibrate, and microphone only when you use dictation)
- Ads-free

## Not included

- Emojis
- GIFs
- Spell checker
- Swipe typing

## Build and develop

A self-contained Podman image is defined in [`Containerfile`](Containerfile). Repository rules for contributors and AI agents are in [`AGENTS.md`](AGENTS.md).

```bash
podman build -f Containerfile -t sohoj-dev:latest .
podman run --rm \
  -v "$PWD:/workspace:Z" \
  -v "$HOME/.gradle:/root/.gradle:Z" \
  sohoj-dev:latest \
  sh -c './gradlew testDebugUnitTest assembleDebug assembleRelease --no-daemon'
```

## Credits and license

Sohoj Keyboard is licensed under [GNU GPL v3.0 only](LICENSE). Portions derived from AOSP LatinIME and Simple Keyboard remain Apache-2.0; see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

Thanks to Raimondas Rimkus ([rkkr](https://github.com/rkkr)) and the Simple Keyboard contributors, and to the AOSP LatinIME project, for the upstream keyboard this project builds on.

On-device dictation uses [tinyasr](https://github.com/dkaraush/tinyasr) by Dmytro Karaush (`dkaraush`, Apache-2.0) for speech recognition and the [Silero VAD](https://github.com/snakers4/silero-vad) model (MIT) for voice activity detection.

The BSTI layout follows Ekushey's Bangla BSTI Mobile specification (BDS 1738:2018, CC BY 4.0). The original AOSP LatinIME source is available at [android.googlesource.com](https://android.googlesource.com/platform/packages/inputmethods/LatinIME/).
