# One-time setup of a phone (e.g. a Pixel 4 XL) as the ATS rig head unit, over adb.
#
#   .\tools\rig-setup.ps1 -Apk <path to APK> [-Serial <adb serial>] [-Adb <path to adb.exe>]
#
# 1. Installs the head unit APK.
# 2. Opens it once (this build turns on its car-launcher mode by default) and makes it the
#    home app, so the ATS start screen is what the phone shows after every boot and Home press.
#    The first time, the app's setup wizard opens on the phone: go through it there.
# 3. Keeps the screen on while the phone is charging.
# 4. Turns off the swipe lock screen, so a reboot goes straight to the head unit.
#    (Only works if the phone has no PIN, pattern or password; remove those first if you want this.)
#
# To undo: Settings > Apps > Default apps > Home app > pick the old launcher,
# and Settings > Display > turn "Stay awake" off in Developer options.

param(
    [Parameter(Mandatory = $true)][string]$Apk,
    [string]$Serial = "",
    [string]$Adb = "adb"
)

$ErrorActionPreference = "Stop"
$pkg = "com.andrerinas.headunitrevived"
$homeAlias = "$pkg/com.andrerinas.openheadunit.CarLauncherAlias"
$dev = if ($Serial) { @("-s", $Serial) } else { @() }

function Invoke-Adb { & $Adb @dev @args }

Write-Host "Device: $(Invoke-Adb shell getprop ro.product.model)"

Write-Host "Installing $Apk ..."
Invoke-Adb install -r $Apk

Write-Host "Opening the head unit once so it registers as a home app ..."
Invoke-Adb shell am start -n "$pkg/com.andrerinas.openheadunit.main.MainActivity" | Out-Null
Start-Sleep -Seconds 4   # the app turns on its own home-screen entry when it opens

Write-Host "Making it the home app ..."
$sdk = [int](Invoke-Adb shell getprop ro.build.version.sdk)
if ($sdk -ge 29) {
    Invoke-Adb shell cmd role add-role-holder android.app.role.HOME $pkg 0
} else {
    Invoke-Adb shell cmd package set-home-activity $homeAlias
}

Write-Host "Keeping the screen on while charging ..."
Invoke-Adb shell settings put global stay_on_while_plugged_in 7

Write-Host "Turning off the swipe lock screen (skipped by Android if a PIN is set) ..."
Invoke-Adb shell locksettings set-disabled true

Write-Host "Done. Press Home on the phone (or reboot it) and the head unit should come up."
