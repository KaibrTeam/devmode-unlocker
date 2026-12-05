# DevMode Unlocker 🔓

A free Android TV app by the **DevMode Unlocker Team**, built with **Jetpack Compose for TV (`androidx.tv`)** in Kotlin. It helps turn on Developer Options and USB / ADB Debugging on Android TV, Google TV and Fire OS devices running Android 8.0 or newer.

> **It will not work on every TV.** Some manufacturers lock or rearrange their Settings app. When automation fails, the app shows manual steps instead. Samsung (Tizen), LG (webOS), Roku and VIDAA TVs cannot run Android apps at all. Automatic clicking works best with the TV language set to English.

## Download

Get **`DevMode-Unlocker-v1.0.apk`** from the [Releases page](https://github.com/KaibrTeam/devmode-unlocker/releases/latest). Only download it from there.

To check that your copy is genuine, its SHA-256 fingerprint must be:

```
ADA121266CC4C716E7CBBF9E024EE0B1EB46530CE88422006D4D2C56CF721240
```

It is signed by **DevMode Unlocker Team**. The signing certificate's SHA-256 is `724c4bf0e07b18f0a2ce40ec0153c2da9f181d75d915ed40f8ca115769988bb9`.

---

## Read this first: safety

- **Turn debugging off when you are finished.** While ADB is on, a computer you approve can install apps and control the TV. Only use it on a home network you trust, and never approve a debugging prompt you did not start.
- **Turn off the accessibility service** (Settings > Accessibility > DevMode Unlocker) once Developer Mode is on. The app no longer needs it.
- **Be careful in factory menus.** Wrong values there can stop a TV from working. The app hides reset and update screens, but whatever you change in a factory menu is at your own risk.
- Only use this on a TV you own or have permission to change.

## What has been tested

| Device | Result |
|---|---|
| HiSilicon Hi3751V350 TV, Android 12, English | Auto-Click worked from fully locked, including turning on USB debugging, without root and without the special `WRITE_SECURE_SETTINGS` permission. The 7 Taps card also opened Developer Options without that permission. |

Other brands in the table below are supported in the code but have not been confirmed on real devices. Reports are welcome.

Some TVs close apps that stay in the background. If the app disappears during the unlock, open it again and check the status at the top right. Android may also turn the accessibility service off when this happens.

---
## Features

1. **Device Scanner**: Scans and displays `Build.MANUFACTURER`, `Build.BRAND`, `Build.MODEL`, `Build.DEVICE`, Android Version (`Build.VERSION.RELEASE`), SDK level (`Build.VERSION.SDK_INT`), and `Build.DISPLAY`. Displays real-time status of `Settings.Global.DEVELOPMENT_SETTINGS_ENABLED` and `Settings.Global.ADB_ENABLED`.
2. **Brand Profile Engine**: Bundled JSON engine (`brand_profiles.json`) supporting Sony, TCL, Hisense, Xiaomi / Mi, Philips, Nvidia Shield, Chromecast with Google TV, Amazon Fire TV, and Generic Android TV fallbacks.
3. **Accessibility Service Automation**: Deep-links to Accessibility Settings if needed. Automatically navigates TV Settings, traverses `AccessibilityNodeInfo` hierarchy, scrolls forward if needed, executes 7 clicks (~300ms delay), detects PIN prompts and pauses for user input, detects developer confirmation toasts/dialogs, re-verifies `DEVELOPMENT_SETTINGS_ENABLED`, and opens Developer Options to toggle USB Debugging. If the TV has no shortcut to its About page, it looks for it from the main Settings page. Success is only reported when the system settings confirm it.
4. **Live Console Log Panel**: Live terminal-style output displaying granular progress (`"Found Build row"`, `"Click 3/7"`, `"Done"`).
5. **Manual Fallback**: Automatically presents brand-specific step-by-step written instructions if automation encounters obstacles or fails after 2 retries.
6. **Safety & Privacy**: No analytics and no external servers. The app requests `android.permission.INTERNET` because Android requires it to check the TV's own ADB port and find its wireless debugging port on the local network. The Accessibility Service only triggers when the user presses the action button, limits itself to the TV's preinstalled Settings apps, and disarms itself immediately.
7. **TV-First UX**: Full D-pad remote navigation, high-contrast dark theme, large focusable buttons with visible focus rings, 320x180dp TV Leanback banner.
8. **"7 Taps: Open Developer Options" Card**: This is a shortcut and does not unlock most TVs by itself. It opens Developer Options where the TV allows it, and you turn on USB debugging there. Prominent focusable card on the main screen showing `Build.DISPLAY`. Each D-pad OK click updates the card count (toast-free, e.g. "6 taps to go"). On the 7th tap, it runs the Unlock Ladder, stopping at the first step that works:
   - **Step 1**: Checks `checkSelfPermission(WRITE_SECURE_SETTINGS)`. On a normal TV this is **not granted, which is expected and not a fault**. Auto-Click and the Manual Guide do not need it.
   - **Step 2**: Only if that permission was granted from a computer, calls `Settings.Global.putInt` for `DEVELOPMENT_SETTINGS_ENABLED=1` and `ADB_ENABLED=1` in `try/catch` and verifies.
   - **Step 3**: If that fails, attempts to launch Developer Options directly via `Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS`, known component targets (`com.android.tv.settings`, `com.android.tvsettings`, `com.android.settings`), and any exported activity containing `"evelopment"`.
   - **Step 4**: If Developer Options cannot be opened, opens the About page instead.
   - **Fallback**: If every step is blocked by TV firmware, displays an on-screen dialog with the exact one-time ADB grant command:
     `adb shell pm grant com.devmode.unlocker android.permission.WRITE_SECURE_SETTINGS`
9. **Network ADB & Capability Probe**:
   - **Connection Card**: Displays live TV IP address, dynamic mDNS wireless debugging port, exact PC connect command, and a live check every 3 seconds of whether network ADB is open. Not every TV uses port 5555, so the app shows the port your TV really uses.
   - **Capability Probe**: Audits `WRITE_SECURE_SETTINGS`, root (`su -c id` & `which su`), `Settings.Global` flags, system properties (`service.adb.tcp.port`, `persist.adb.tcp.port`, `init.svc.adbd`), and local socket connectivity.
   - **Network ADB Enable Ladder**: Executes a 5-step ladder (Settings.Global, privileged su port configuration, SELinux non-root fallback diagnostics, wireless debugging launcher, mDNS discovery), testing the ADB port after each step.
   - **Factory Menu Discovery**: Scans `PackageManager` for OEM engineering activities (`factory`, `debug`, `mstar`, `hisi`, `cvte`, `tvmenu`, `engineer`, `service`) and displays clickable launch buttons alongside remote codes (such as MENU + 1147) that only work on some HiSilicon / MStar / CVTE TVs. Wrong factory settings can stop a TV from working, so change nothing except the ADB option.

---

## Brand Compatibility & Profile Engine

| Brand / OS Profile | Match Criteria | Settings Package | Target Labels / Resource IDs |
|---|---|---|---|
| **Sony Bravia TV** | `Sony`, `BRAVIA`, `KD-`, `XR-` | `com.android.tvsettings` | "Android TV OS build", "Build", `build_number` |
| **TCL Android / Google TV** | `TCL`, `TTE`, `BeyondTV` | `com.android.tvsettings` | "Android TV OS build", "Build", `build_number` |
| **Hisense TV** | `Hisense`, `VIDAA` | `com.android.tvsettings` | "Android TV OS build", "Build", `build_number` |
| **Xiaomi / Mi / Redmi TV** | `Xiaomi`, `Mi`, `Redmi`, `MIBOX` | `com.android.tvsettings` | "MIUI TV version", "Build", `build_number` |
| **Philips Android TV** | `Philips`, `TPV`, `TPVision` | `com.android.tvsettings` | "Android TV OS build", "Build", `build_number` |
| **Nvidia Shield TV** | `NVIDIA`, `SHIELD` | `com.android.tvsettings` | "Build", "SHIELD Android TV build", `build_number` |
| **Chromecast with Google TV** | `Google`, `Chromecast`, `Sabrina` | `com.android.tvsettings` | "Android TV OS build", `build_number` |
| **Amazon Fire TV / Fire OS** | `Amazon`, `AFT*`, `Fire TV` | `com.amazon.tv.settings.v2` | Hardware device name (e.g. "Fire TV Stick 4K"), "Build Number" |
| **Generic Android TV** | Default Fallback | `com.android.tvsettings` | "Android TV OS build", "Build number", "Build" |

---

## TV Brands & Environments Where Label Matching May Fail

While the accessibility service matches view IDs (`android:id/build_number`, `build_number`), English text, and multilingual labels, automated label matching may encounter limitations on the following hardware/firmware:

1. **Samsung Smart TVs (Tizen OS) & LG Smart TVs (webOS)**:
   - **Reason**: These do **not** run Android TV! They use proprietary Linux OSes (Tizen and webOS). This APK cannot be installed on them directly (only on an external Android TV / Google TV / Fire TV stick plugged into an HDMI port).
2. **Amazon Fire TV (Fire OS 7.2.8.5+ & Fire OS 8)**:
   - **Reason**: On newer Fire OS updates, Amazon deliberately concealed Developer Options and replaced the "Build" row with the **dynamic device name** (e.g., "Fire TV Stick 4K Max", "Fire TV Cube", or a custom user-assigned name). If the stick was renamed or doesn't match predefined model patterns, text matching on "Build" fails.
   - **Workaround**: Use the app's **Manual Guide** or tap the first row in *Settings > My Fire TV > About* 7 times.
3. **Xiaomi TV with Chinese / PatchWall Non-Standard ROMs**:
   - **Reason**: PatchWall firmware in India / China uses deeply nested custom launchers where the target row is named `"MIUI TV version"` or localized Chinese strings (`"MIUI 版本"` or `"内部版本号"`) rather than AOSP `"Android TV OS build"`.
4. **Skyworth, Coocaa, & Metz TVs (Coolita OS / Custom Android skins)**:
   - **Reason**: Some budget models from these brands run customized forks with proprietary settings activities (`com.skyworth.settings`) where the row is labeled `"Core Version"` or `"Kernel Version"`.
5. **Non-English TV Language Settings (Arabic, Hebrew, Thai, Cyrillic, etc.)**:
   - **Reason**: If the TV's system language is configured in a language where the vendor translated "Build" into a custom localized string and the vendor stripped standard Android view IDs (`@android:id/build_number`), text-based matching will not find a match.
   - **Workaround**: The app includes built-in manual instructions with step-by-step navigation guides for every brand profile.

---

## How to Install

Download **`DevMode-Unlocker-v1.0.apk`** from this project's **Releases** page. Only install copies from there. The app is not on the Play Store, so your TV may ask you to allow unknown apps.

### Method 1: USB Flash Drive (Recommended for TV Sets)
1. Copy `DevMode-Unlocker-v1.0.apk` to a FAT32 or NTFS formatted USB flash drive.
2. Plug the USB flash drive into the USB port of your Android TV.
3. On your TV, install a free file explorer from the Google Play Store (e.g. **File Commander**, **X-plore File Manager**, or **AnExplorer**).
4. Open the file explorer, navigate to the USB drive, and click `DevMode-Unlocker-v1.0.apk`.
5. If prompted, allow the file manager permission to "Install unknown apps".
6. Confirm the installation and launch **DevMode Unlocker** from your TV apps row.

### Method 2: Send Files to TV (SFTV - Wireless Phone/PC Transfer)
1. Install **Send Files to TV** on both your Android TV and your Android phone or PC.
2. Ensure both devices are connected to the same Wi-Fi network.
3. Open **Send Files to TV** on your phone/PC, select "Send", and choose `DevMode-Unlocker-v1.0.apk`.
4. On your TV, select "Receive".
5. Once downloaded, open a TV file manager (or the SFTV file opener), navigate to the `Download` folder, and click the APK to install.

### Method 3: Downloader App by AFTVnews (Fire TV & Google TV)
1. From the TV app store, search for and install **Downloader by AFTVnews**.
2. Open Downloader, grant storage permissions.
3. In Downloader, enter the direct link to `DevMode-Unlocker-v1.0.apk` from the Releases page.
4. Downloader will download and prompt you to install the APK automatically.

### Method 4: Direct ADB Install (Emulator or Existing ADB Session)
```bash
# Connect over network if ADB is already active on another port:
adb connect 192.168.1.150:5555

# Install the downloaded APK:
adb install -r DevMode-Unlocker-v1.0.apk

# Launch the app directly:
adb shell am start -n com.devmode.unlocker/.MainActivity
```

---

## Testing on Android TV Emulator

1. In Android Studio, open **Virtual Device Manager**.
2. Click **Create Device**, select category **TV**, and choose **Television (1080p)**.
3. Select an Android TV or Google TV system image (API 26 to 34).
4. Launch the emulator.
5. In your terminal run:
   ```powershell
   .\gradlew.bat assembleDebug
   adb install -r app\build\outputs\apk\debug\app-debug.apk
   adb shell am start -n com.devmode.unlocker/.MainActivity
   ```
6. **Remote Control in Emulator**: Use arrow keys (Up, Down, Left, Right) to navigate and `Enter` / `Return` to click.

---

## Build Architecture

- **Language & Runtime**: Kotlin 1.9.22, OpenJDK 17, Android SDK 34 (Android 14)
- **UI Framework**: Jetpack Compose for TV (`androidx.tv:tv-material`, `androidx.tv:tv-foundation`)
- **Architecture**: Single module MVVM (`MainViewModel`, `StateFlow`, Coroutines)
- **Settings Automation**: `DevModeAccessibilityService` with `canRetrieveWindowContent="true"`, node hierarchy traversal, forward scrolling, click dispatcher, and PIN detection.
- **Brand Rules**: Configurable `brand_profiles.json` located in `assets/` with model heuristics and fallback rules.

---

## Reporting problems

Open an [issue](https://github.com/KaibrTeam/devmode-unlocker/issues) with your TV brand, model and Android version, and what the app's log showed. Reports from TVs not listed under "What has been tested" are especially welcome.

## License

MIT License. See [LICENSE](LICENSE). This app comes with no warranty: you use it on your own TV at your own risk.
