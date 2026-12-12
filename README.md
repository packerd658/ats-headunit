# ATS Head Unit

Turns an old Android phone (a Pixel 4 XL) into an **Android Auto head unit** for an American Truck Simulator rig. The phone connects either **wirelessly through a Carsifi adapter**, the same way it would in a car, or **wired with a USB cable**.

This repo is a copy of [Headunit Revived](https://github.com/andreknieriem/headunit-revived) by André Rinas, which is based on Michael Reid's original Headunit. The changes are an ATS start screen (see [Start screen](#start-screen)) and a few defaults for a dedicated rig (see [Start on boot](#start-on-boot-and-fit-the-screen)); the original README, with every setting and option, is in [UPSTREAM-README.md](UPSTREAM-README.md).

## How it fits together

There are two ways to connect. Both use the same app; pick one in **Settings → Connection mode**.

**Wireless (Carsifi):**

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

**Wired (USB cable):**

```
Pixel 9 (phone, Android Auto)
   │  USB-A to USB-C cable
   ▼
Powered USB-C OTG hub  ◄── charger
   │  USB-C
   ▼
Pixel 4 XL running this app = the "car screen"
```

| | Wireless (Carsifi) | Wired (cable) |
|---|---|---|
| Phone stays on home Wi-Fi | Maybe not; it may join the Carsifi | Yes |
| Phone charges | No | Yes, slowly, from the hub |
| Picture and touch delay | A little more | Least |
| Plug in each time | No | Yes |

Wired is the simplest way to get started, and the companion apps reach your PC and Home Assistant without any fallback address.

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
- **Powered USB-C OTG hub** with a USB-A port and charging pass-through. The head unit has only one USB-C port, and the hub lets it act as the USB host while still charging.
- **For wireless:** a Carsifi, or another USB wireless Android Auto dongle. Upstream calls a dongle the most reliable wireless option.
- **For wired:** a good USB-A to USB-C data cable (not a charge-only one).
- **Phone:** any Android phone with Android Auto.

## Install

1. Download the APK from [Releases](https://github.com/packerd658/ats-headunit/releases) on the head unit device and install it (allow installs from your browser when asked).
2. Open the app, go to **Settings → Connection mode**, and tick **USB**. It covers both a direct cable and a USB wireless adapter, so you can switch between them without changing anything.
3. Turn on **Detect plugged-in phones/AA dongles** so Android offers the app when something is plugged in.
4. Plug the hub into the head unit and a charger into the hub.

### Wireless (Carsifi)

1. Plug the Carsifi into the hub.
2. When Android asks which app should open it, pick **Headunit Revived** and tick "always".
3. On your phone, pair with the Carsifi as you would in a car (see Carsifi's own instructions).
4. Android Auto starts on the head unit's screen.

### Wired (USB cable)

1. Plug the phone into the hub's USB-A port with the cable. Going through the hub makes sure the head unit is the USB host and the phone is the one being charged.
2. When the head unit asks which app should open the phone, pick **Headunit Revived** and tick "always".
3. If the phone asks what the USB connection is for, choose **Android Auto** (or file transfer if Android Auto isn't offered).
4. The first time, allow the connection in the head unit and on the phone. After that, plugging in connects by itself (**Connect when plugged in**).

To use ATS Drive and MA Remote inside Android Auto, they have to be installed from Google Play (an Internal testing track of your own is enough). Android Auto hides copies installed from an APK, and its **Unknown sources** setting [doesn't apply to apps of this kind](https://developer.android.com/training/cars/testing). Each repo's README explains how.

## Start screen

When no phone is connected, the unit shows its own start screen instead of the stock home screen. It's the home app, so it's what you see after boot and whenever you press Home. Android Auto opens over it as soon as the phone connects.

![Start screen with ATS running](docs/rig-start-live.png)

![Start screen waiting for the phone](docs/rig-start-waiting.png)

*Screenshots from an emulated Pixel 4 XL (3040×1440). The ATS card in the first one is fed sample telemetry.*

- **Clock and date.**
- **Connection status** from the head unit itself: waiting for your phone, a USB device or Carsifi plugged in, each connecting step, and "Android Auto is running". The big button is **Back to Android Auto** while a phone is connected.
- **American Truck Simulator card**, read live from TruckNav on your gaming PC: speed (red when over the limit), cruise, gear, truck, speed-limit sign, fuel and range, and the current job with miles to go, time left and pay. Tap **ATS PC** and enter the PC's address (it starts blank). It uses TruckNav's telemetry port, 30001; add `:port` to the address if yours differs.
- **Head unit menu** opens the stock Headunit Revived screen, with every option. **Settings** opens its settings.

## Start on boot and fit the screen

This build changes three defaults so the phone behaves like a car's head unit:

| Setting | Upstream default | This build |
|---|---|---|
| Car launcher (be the home app) | Off | **On** |
| Auto-start on boot | Off | **On** |
| Screen orientation | Follow the system | **Landscape** |

With the car launcher on, the app is what Android shows after every boot and every Home press, once it's chosen as the home app. The first time you press Home after installing, Android asks which home app to use: pick **Headunit Revived** and **Always**. The first time it opens, go through the app's setup wizard (permissions and video test) on the phone. Or run the setup script below, which does it for you.

**Fitting the screen needs no setup.** Resolution and DPI are on **Auto**, and the app works out margins so Android Auto's 16:9 picture fills a wider screen like the Pixel 4 XL's 19.5:9 without stretching, in immersive full screen. To make things bigger or smaller, use **Settings → Android Auto size** (DPI).

### One-time setup script

With the head unit phone plugged into a PC with USB debugging on:

```powershell
.\tools\rig-setup.ps1 -Apk .\ATS-HeadUnit-4.2.0-beta2-ats2.apk
```

It installs the APK, makes the app the home app, keeps the screen on while charging, and turns off the swipe lock screen (only possible with no PIN set), so a reboot goes straight to the head unit. Add `-Adb <path to adb.exe>` if adb isn't on your PATH, and `-Serial <serial>` if more than one device is connected.

To undo: **Settings → Apps → Default apps → Home app**, and pick the old launcher.

## If it doesn't connect

- **Wired: nothing happens when plugged in:** try another cable (many are charge-only), make sure the phone is in the hub's USB-A port rather than plugged straight into the head unit, and check **Settings → Connection mode** includes USB. The **USB** button on the home screen lists what's plugged in.
- **Wired: the phone tries to charge the head unit instead:** that happens with a direct USB-C to USB-C cable, where either phone can end up as the host. Use the hub, or on the phone pick "USB controlled by: connected device".
- **Carsifi USB mode:** in the Carsifi app, try the other USB modes and turn off **Intercept AA protocol**. This setup (a phone acting as the car) hasn't been tested by Carsifi.
- **Stuck on "Android Auto is starting":** set the video codec to **H.264** in the head unit's settings.
- **Adapter keeps dropping:** check the hub really is powering it; without a charger the head unit's battery runs it.
- **Companion apps say they can't reach the PC or Home Assistant:** with wireless Android Auto (not wired), the phone's Wi-Fi may be connected to the Carsifi instead of your home network. Set a fallback address (Tailscale, or Home Assistant's external URL) in each app's settings on the phone.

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

Built and released. On a real Pixel 4 XL (Android 13): the setup script runs, the phone boots straight to the start screen, the ATS card connects to TruckNav on the PC, and Android Auto works both over a wired USB connection and wirelessly through the Carsifi. Live game data on the card was only checked with sample telemetry. Not yet tested: returning to the start screen after Android Auto closes.

## License

GNU AGPL v3, same as the original. See [LICENSE](LICENSE) and [COPYRIGHT_MICHAEL_REID_GPLv3AFFERO.txt](COPYRIGHT_MICHAEL_REID_GPLv3AFFERO.txt). Android Auto is a trademark of Google LLC; this project isn't affiliated with Google or Carsifi.
