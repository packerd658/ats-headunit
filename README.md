# ATS Head Unit

Turns an old Android phone (a Pixel 4 XL) into an **Android Auto head unit** for an American Truck Simulator rig, with a **Carsifi** adapter so the phone connects wirelessly, the same way it would in a car.

This repo is a copy of [Headunit Revived](https://github.com/andreknieriem/headunit-revived) by André Rinas, which is based on Michael Reid's original Headunit. The app code is **unchanged from upstream** for now; the original README, with every setting and option, is in [UPSTREAM-README.md](UPSTREAM-README.md).

## How it fits together

```
Pixel 9 (phone, Android Auto)
   │  Bluetooth + Wi-Fi
   ▼
Carsifi wireless Android Auto adapter
   │  USB
   ▼
Powered USB-C OTG hub  ◄── charger
   │  USB-C
   ▼
Pixel 4 XL running this app = the "car screen"
```

Inside Android Auto, two companion apps run on the phone:

| App | What it shows |
|---|---|
| [ATS Drive](https://github.com/packerd658/ats-drive) | TruckNav's ATS map, speed and speed limit, fuel, route, truck and job info |
| [MA Remote](https://github.com/packerd658/ma-remote) | Music Assistant speakers: play/pause, skip, volume, favourites, play everywhere |

## Screenshots

The head unit app itself (screenshots from [Headunit Revived](https://github.com/andreknieriem/headunit-revived)):

<img width="640" alt="Headunit Revived home screen" src="https://github.com/user-attachments/assets/6ed31626-480e-404f-ba7a-753b14230a02" />
<img width="640" alt="Headunit Revived screen" src="https://github.com/user-attachments/assets/ce67584e-fcf6-4308-b11a-116780df47f7" />
<img width="640" alt="Headunit Revived screen" src="https://github.com/user-attachments/assets/fc2870be-a173-4113-8187-4835bd564842" />

The companion apps inside Android Auto (mockups until the rig is running):

| ATS Drive | MA Remote |
|---|---|
| ![ATS Drive map](https://raw.githubusercontent.com/packerd658/ats-drive/main/docs/ats-map.png) | ![MA Remote speakers](https://raw.githubusercontent.com/packerd658/ma-remote/main/docs/ma-speakers.png) |

## What you need

- **Head unit device:** any Android phone or tablet with USB host (OTG) support. Built for a Pixel 4 XL.
- **Wireless adapter:** a Carsifi, or another USB wireless Android Auto dongle. Upstream calls a dongle the most reliable wireless option.
- **Powered USB-C OTG hub:** the head unit has to power the adapter through its only USB-C port, so it needs a hub with charging pass-through to stay charged.
- **Phone:** any Android phone with Android Auto.

## Install

1. Download the APK from [Releases](https://github.com/packerd658/ats-headunit/releases) on the head unit device and install it (allow installs from your browser when asked).
2. Plug the Carsifi into the OTG hub, the hub into the head unit, and a charger into the hub.
3. When Android asks which app should open the USB device, pick **Headunit Revived** and tick "always".
4. On your phone, pair with the Carsifi as you would in a car (see Carsifi's own instructions).
5. Android Auto should start on the head unit's screen.

To use ATS Drive and MA Remote, install them on your phone from their own repos, then in Android Auto go to **Settings → tap Version 10 times → ⋮ → Developer settings** and turn on **Unknown sources**. Android Auto hides sideloaded apps without it.

## If it doesn't connect

- **Carsifi USB mode:** in the Carsifi app, try the other USB modes and turn off **Intercept AA protocol**. This setup (a phone acting as the car) hasn't been tested by Carsifi.
- **Stuck on "Android Auto is starting":** set the video codec to **H.264** in the head unit's settings.
- **Adapter keeps dropping:** check the hub really is powering it; without a charger the head unit's battery runs it.
- **Companion apps say they can't reach the PC or Home Assistant:** with wireless Android Auto, the phone's Wi-Fi may be connected to the Carsifi instead of your home network. Set a fallback address (Tailscale, or Home Assistant's external URL) in each app's settings on the phone.

More troubleshooting is in the [upstream wiki](https://github.com/andreknieriem/open-headunit/wiki).

## Build

```
# local.properties
sdk.dir=C\:\\path\\to\\Android\\Sdk
```

With JDK 21:

```
gradlew assembleDebug
```

Gradle downloads the NDK and CMake it needs. The APK ends up in `app/build/outputs/apk/github/debug/`.

## Status

Built and released, but the Carsifi + Pixel 4 XL combination has **not been tested yet**.

## License

GNU AGPL v3, same as the original. See [LICENSE](LICENSE) and [COPYRIGHT_MICHAEL_REID_GPLv3AFFERO.txt](COPYRIGHT_MICHAEL_REID_GPLv3AFFERO.txt). Android Auto is a trademark of Google LLC; this project isn't affiliated with Google or Carsifi.
