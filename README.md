<p align="center">
  <img src="docs/icon.svg" width="96" height="96" alt="RecordX icon: a white camera outline with a red record dot on black">
</p>

<h1 align="center">RecordX</h1>

<p align="center">A screen recorder for Android with real internal audio.<br>No ads, no tracking, no root.</p>

<p align="center"><a href="https://github.com/sbjbiz/RecordX/releases/latest">Download the latest APK</a></p>

## Two ways to record

| | Standard | Stealth |
| --- | --- | --- |
| Starts with | Android's screen capture prompt | No prompt |
| Sound | Internal audio, microphone or both | Speaker sound through the microphone, or none |
| Setup | None | Pair once with Wireless debugging |
| Length | Until storage runs low | 170-second parts, joined into one video |

Screens that apps mark as secure, such as banking and DRM video, record as black in both.

## Features

- 720p up to the screen's own resolution, up to 120 FPS
- Microphone boost, vocal filter, and game sound that lowers while you talk
- Floating controls, Quick Settings tile, countdown, shake to stop
- Drawing on screen and screenshots
- Library with a player and a trimmer
- English, Spanish, Russian, Ukrainian and Hindi

## Stealth setup

1. Turn on Developer options and connect to Wi-Fi.
2. In RecordX, open Stealth setup and tap Start Pairing Helper.
3. In Wireless debugging, tap Pair device with pairing code. Type the 6 digits into the RecordX notification, so the dialog stays open.

Wireless debugging has to be on when a stealth recording starts. It turns itself off after a restart.

## Why it targets Android 16

Android 17 blocks apps that target it from the local network unless they ask for another permission, and that includes the phone's own Wireless debugging. RecordX targets Android 16 and connects over 127.0.0.1, so pairing works on Android 17 without that permission.

## Network

RecordX asks GitHub for the latest version when it opens. You can turn that off in Settings. Stealth recording talks to the phone's own Wireless debugging. Nothing else is sent anywhere.

## Build

Every push to `main` builds the APK on GitHub and attaches it to the release for the version in `gradle.properties`. Signing needs two repository secrets, `KEYSTORE_B64` and `KEYSTORE_PASSWORD`. Without them the build still runs, but nothing is published.

## Credits

Made by sbjbiz, with Claude. Based on [ScreenX](https://github.com/gtxPrime/screen-x) by gtxPrime.

## License

MIT, see `LICENSE`. Parts from other projects are listed in `NOTICE.md`.
