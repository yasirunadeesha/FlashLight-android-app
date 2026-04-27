# FlashLight Android App

A simple Android flashlight app built with Java in Android Studio. It focuses on quick torch access with a clean UI and includes extra tools like SOS mode, timer-based auto-off, brightness control on supported devices, and an optional foreground-service mode to improve torch behavior while the phone is locked.

## What This App Is For

This app is useful when you want:

- A dedicated flashlight app with a simple on/off experience
- Adjustable torch strength on supported Android versions and hardware
- A timer to turn the flashlight off automatically
- An SOS flash mode for emergency signaling
- A setting to try keeping the flashlight active while the device is locked

## Features

- Main flashlight power toggle
- Torch brightness control on supported devices
- SOS blinking mode
- Timer with countdown and auto turn-off
- Optional auto-on at app launch
- Optional sound effects
- Optional low-battery auto-off at 10%
- Optional foreground-service mode for lock-screen torch persistence
- Real torch-state syncing so the UI reflects hardware state changes

## Screenshots

Add screenshots to your repository and update these paths if needed.

![Home Screen](docs/screenshots/home.png)
![Settings Screen](docs/screenshots/settings.png)
![Timer Overlay](docs/screenshots/timer.png)

If screenshots are not added yet, you can remove these lines or create the files later.

## APK Download

Sample APK link:

`https://github.com/yasirunadeesha/FlashLight-android-app/releases/latest`

If you publish APK files under GitHub Releases, this link will be the easiest one to share.

## Requirements

- Android Studio
- JDK 8 or newer
- Android SDK with:
- `compileSdk = 36`
- `targetSdk = 36`
- `minSdk = 24`
- Android device or emulator with camera flash support for torch features

## Build And Run

### Android Studio

1. Clone the repository.
2. Open the project in Android Studio.
3. Let Gradle sync finish.
4. Connect a physical Android device or start an emulator.
5. Click `Run`.

### Command Line

Build debug APK:

```bash
./gradlew assembleDebug
```

On Windows:

```powershell
.\gradlew.bat assembleDebug
```

## Permissions Used

- `android.permission.CAMERA`
  Used to control the flashlight through the camera hardware API.

- `android.permission.FOREGROUND_SERVICE`
  Used when the optional keep-on-lock feature starts a foreground service.

- `android.permission.FOREGROUND_SERVICE_CAMERA`
  Used on newer Android versions for the foreground camera-related service type.

## Compatibility And Limitations

### Compatibility

- Android 7.0+ because `minSdk` is 24
- Brightness control works best on Android 13+ with supported hardware
- Foreground-service torch support depends on Android version and OEM behavior

### Limitations

- Some phones may still turn the flashlight off when the screen locks or the app backgrounds
- Torch brightness control is not available on all devices
- Emulators usually do not support real flashlight hardware behavior
- SOS mode is a simple flashing pattern and not a certified emergency tool

## Privacy

This app does not include analytics, account login, cloud sync, or internet-based data collection in the current project code.

What it uses:

- Camera flash access to control the torch
- SharedPreferences to store local app settings on the device

What it does not do:

- Upload personal data
- Track location
- Send usage data to a server

You should still review the code and any future changes before publishing to production app stores.

## Project Structure

```text
flashlight/
├── app/
│   ├── build.gradle.kts
│   ├── src/
│   │   ├── androidTest/
│   │   ├── main/
│   │   │   ├── AndroidManifest.xml
│   │   │   ├── ic_launcher-playstore.png
│   │   │   ├── java/com/yasiru/flashlight/
│   │   │   │   ├── AppPreferences.java
│   │   │   │   ├── FragmentLight.java
│   │   │   │   ├── FragmentSetting.java
│   │   │   │   ├── MainActivity.java
│   │   │   │   └── TorchForegroundService.java
│   │   │   └── res/
│   │   │       ├── drawable/
│   │   │       ├── layout/
│   │   │       ├── mipmap-*/
│   │   │       ├── raw/
│   │   │       ├── values/
│   │   │       ├── values-night/
│   │   │       └── xml/
│   │   └── test/
├── gradle/
├── build.gradle.kts
├── gradle.properties
├── gradlew
├── gradlew.bat
└── settings.gradle.kts
```

## File Guide

### Root Files

- `build.gradle.kts`
  Root Gradle configuration for the project.

- `settings.gradle.kts`
  Declares the project modules.

- `gradle.properties`
  Gradle and Android build properties.

- `gradlew` and `gradlew.bat`
  Wrapper scripts for building the project without a separate Gradle install.

## Main Java Files

- `MainActivity.java`
  Hosts the app navigation and switches between the Light and Settings screens.

- `FragmentLight.java`
  Core flashlight logic. Handles torch control, SOS mode, timer mode, brightness control, battery behavior, UI updates, and torch-state synchronization.

- `FragmentSetting.java`
  Displays app settings and saves them through `SharedPreferences`.

- `AppPreferences.java`
  Central place for preference keys and app-level settings storage.

- `TorchForegroundService.java`
  Optional foreground service used when the user enables the keep-on-lock behavior.

## Layout Files

- `activity_main.xml`
  Main container layout with fragment host and bottom navigation.

- `fragment_light.xml`
  UI for the flashlight screen.

- `fragment_setting.xml`
  UI for settings options.

- `layout_timer_overlay.xml`
  Timer input and countdown overlay UI.

## Resource Folders

- `res/drawable/`
  Icons, PNG assets, and XML drawables for backgrounds, sliders, and UI styling.

- `res/mipmap-*`
  Launcher icons for different screen densities.

- `res/raw/`
  Sound resources such as tap/click effects.

- `res/values/`
  Strings, colors, IDs, and theme values.

- `res/values-night/`
  Night-related theme resources.

- `res/xml/`
  Backup and data extraction configuration files.

## If You Want To Change The Code

### Common Customization Points

- Change flashlight behavior in `FragmentLight.java`
- Add or edit settings in `FragmentSetting.java` and `AppPreferences.java`
- Update app navigation in `MainActivity.java`
- Adjust lock-screen persistence behavior in `TorchForegroundService.java`
- Modify visuals in `res/layout/`, `res/drawable/`, and `res/values/`

### Good Things To Know Before Editing

- Torch behavior can vary by manufacturer and Android version
- Some features depend on real device hardware and cannot be fully tested in an emulator
- The foreground-service option improves persistence, but OEM restrictions may still override it

## Contributing

Contributions are welcome.

1. Fork the repo
2. Create a feature branch
3. Commit with clear messages
4. Open a Pull Request

## License

This project is licensed under the MIT License.

See the [LICENSE](LICENSE) file for details.

