# ats-headunit

A copy of [Headunit Revived](https://github.com/andreknieriem/headunit-revived) by André Rinas (based on Michael Reid's Headunit), used to turn a Pixel 4 XL into an Android Auto head unit for an American Truck Simulator rig.

Setup: the phone (Pixel 9) connects wirelessly to a Carsifi adapter, which plugs into the Pixel 4 XL through a powered USB-C OTG hub. Android Auto then shows [ATS Drive](https://github.com/packerd658/ats-drive) and [MA Remote](https://github.com/packerd658/ma-remote).

The code is currently unchanged from upstream. Licensed under the GNU AGPL v3, same as the original; see `LICENSE`.

Build: set `sdk.dir` in `local.properties`, use JDK 21, run `gradlew assembleDebug`. Gradle installs the NDK and CMake it needs.
