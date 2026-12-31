<img src="screenshots/icon-512.png" width="96" alt="">

# Medicine

Reminders for medicines, and a log of what was taken. For the [Mudita Kompakt](https://mudita.com/products/kompakt/) and other E Ink devices with Android 12 or later.

| | | | |
|---|---|---|---|
| ![Today's doses](screenshots/1-today.png) | ![The medicines](screenshots/2-medicines.png) | ![A dose due](screenshots/3-due.png) | ![The log](screenshots/4-log.png) |

## Features

- **Reminders:** ring like an alarm, with Taken, Skip and Snooze on the lock screen.
- **Schedules:** set times, certain days, every few hours, or only when needed.
- **Missed doses:** ring again, and every dose that comes due is logged.
- **Supply:** count what is left, then call or text the pharmacy.
- **The log:** every dose by day; the last 7 and 30 days, to share as text or save as CSV, are one press away.
- **Backup:** save everything to a file and restore it.
- **Other apps:** next dose on Glance, refills in Datebook, contacts from Connections.

Everything it does, in detail: [the guide](docs/GUIDE.md).

## Good to know

- It does not advise. What to take, how much and when is for a doctor or pharmacist to say.
- On a Kompakt, switch Medicine on in DuraSpeed, or reminders stop ringing. The first screen has a button for it.
- After the phone restarts, reminders start again only once it is unlocked.

## Install

Download [fukuyaku.apk](https://github.com/wanderwildwood/fukuyaku/releases/latest/download/fukuyaku.apk) and open it on the phone. For updates, use [InkWell](https://github.com/kongeskog/inkwell) or [Obtainium](https://github.com/ImranR98/Obtainium).

## Privacy

The app has no internet permission. Your medicines and log stay on the phone unless you share or save them. A ringing reminder shows the medicine's name on the lock screen, which you can turn off in Settings. The full list is in the [privacy policy](PRIVACY.md).

## Building

```
./gradlew assembleRelease
```

Without a signing key of your own in `signing/`, the APK comes out unsigned.

## Credits and license

Written from scratch, with Mudita's [MMD](https://github.com/mudita/MMD). Icons are from Material Symbols (Apache 2.0).

[GPL-3.0-only](LICENSE). Questions and ideas: [Discord](https://discord.gg/UMW8yJg7dQ).
