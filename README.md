<img src="screenshots/icon-512.png" width="96" alt="">

# Cycle

A cycle tracker where you mark each day of a period yourself and a calendar shows what to expect. For the [Mudita Kompakt](https://mudita.com/products/kompakt/) and other E Ink devices with Android 9 or later.

| | | | |
|---|---|---|---|
| ![Today](screenshots/1-today.png) | ![The calendar](screenshots/2-calendar.png) | ![One day](screenshots/3-day.png) | ![About](screenshots/4-about.png) |

## Features

- **Periods:** confirm each day by hand, with how heavy it is.
- **Each day:** add mood, symptoms, cervical mucus, an ovulation test or a note.
- **Calendar:** the expected next period, fertile window and ovulation, as estimates.
- **Nothing made up:** no day is ever filled in for you.
- **Ending:** a period ends by itself when you stop confirming it.
- **Backup:** save the whole record to a file, or import a Period Tracker export.

Everything it does, in detail: [the guide](docs/GUIDE.md).

## Good to know

- It is a record-keeping aid, not medical advice.
- It is not contraception or a pregnancy test. Do not rely on it to prevent or plan a pregnancy.
- A backup file is not encrypted, so keep it somewhere only you can open.

## Install

Download [cycle.apk](https://github.com/wanderwildwood/cycle/releases/latest/download/cycle.apk) and open it on the phone. For updates, use [InkWell](https://github.com/kongeskog/inkwell) or [Obtainium](https://github.com/ImranR98/Obtainium).

## Privacy

The app has no permissions and no internet access. No account, no ads and no tracking. What you record stays on the phone unless you save or send it yourself. The full list is in the [privacy policy](PRIVACY.md).

## Building

```
./gradlew assembleRelease
```

Without a signing key of your own in `signing/`, the APK comes out unsigned.

## Credits and license

Written from scratch. The behavior follows Period Tracker by GP International LLC, which is proprietary; it was matched by using the app, not from its code. AndroidX, Compose and Room are Apache-2.0. The Lato font is under the [SIL Open Font License 1.1](LICENSES/OFL-1.1.txt).

[GPL-3.0-only](LICENSE). Questions and ideas: [Discord](https://discord.gg/UMW8yJg7dQ).
