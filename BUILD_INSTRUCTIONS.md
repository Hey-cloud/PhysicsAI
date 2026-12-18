# Build and install PhysicsAI

## This Windows PC

Open File Explorer, go to C:\PhysicsAi, click the address bar, type powershell and press Enter. Run the commands below one line at a time. You can use the existing debug APK without rebuilding.

The verified installer is `C:\PhysicsAi\artifacts\PhysicsAI-0.10.0-debug.apk`. Earlier debug installers are retained separately. Avoid downgrading a device with newer experiments. See [test results](TESTING.md) for the checksum.

```powershell
.\physicsai.bat
.\physicsai.bat :app:lintDebug
```

The first command runs the JVM tests and builds the app. Wait for BUILD SUCCESSFUL. The APK is at **C:\PhysicsAi\app\build\outputs\apk\debug\app-debug.apk**. Building again replaces this file. The launcher script selects the local JDK, SDK and Gradle cache for its process. It does not change system Java, PATH or registry settings.

- Windows 11 Home x64, build 26300, with Git 2.56.1 and Windows Hypervisor Platform available.
- The system Java 8 runtime lacks a suitable compiler. This project uses Amazon Corretto JDK 17.0.21.1 under .tools\jdk.
- The SDK in .tools\sdk includes command line tools, platform-tools, Android platform 35, Build Tools 35.0.0 and emulator. PhysicsAI30 uses a standard Android 11 x86_64 image with a simulated camera.
- The wrapper pins Gradle 8.11.1 and its SHA-256. AGP 8.9.2, Kotlin 2.1.21, KSP 2.1.21-2.0.1 and all library versions are in the Gradle scripts. Minimum device Android 8.0 (API 26). Target and compile API 35.
- .tools is private to the workspace and excluded from Git. Preserve its debug signing key if you want subsequent debug updates to use the same signature. Never distribute the key.

## Android Studio or another computer

1. Install [Android Studio](https://developer.android.com/studio) with Android SDK and emulator components. Android Studio was not required for the command-line build here.
2. From the welcome screen choose More Actions → SDK Manager. In SDK Platforms enable Android 15 (API 35). In SDK Tools enable Android SDK Platform-Tools, Android SDK Build-Tools 35.0.0 (Show Package Details), Command-line Tools and Android Emulator. Click Apply, review the terms and complete installation.
3. Choose Open, select the folder containing settings.gradle.kts and trust it only if it is your own checkout. Wait for Gradle sync. Under File → Settings → Build, Execution, Deployment → Build Tools → Gradle choose a JDK 17 installation. On this PC you can select C:\PhysicsAi\.tools\jdk and the SDK path C:\PhysicsAi\.tools\sdk.
4. From a fresh checkout without .tools, set JAVA_HOME to a JDK 17 folder and ANDROID_HOME to the SDK or let Studio create local.properties. Run `.\gradlew.bat :core:test :app:assembleDebug :app:lintDebug`. The first build needs internet for the wrapper and libraries. Later cached builds can use --offline. Do not commit local.properties.
5. For a new emulator, open Tools → Device Manager → Create Virtual Device, choose a Pixel, select an installed x86_64 image and click Finish. Start it with the triangle. Select the device and app in the toolbar, then click Run.

## Existing project emulator

For an interactive run in Windows PowerShell, use these commands in C:\PhysicsAi. The existing virtual device is stored outside Android Studio's default device list.

```powershell
$env:ANDROID_HOME = "$PWD\.tools\sdk"
$env:ANDROID_AVD_HOME = "$PWD\.tools\android\avd"
.\.tools\sdk\emulator\emulator.exe -avd PhysicsAI30 -port 5562 -no-snapshot -camera-back emulated
```

Wait for Android to boot. Open another PowerShell window in the same folder and run the following.

```powershell
.\.tools\sdk\platform-tools\adb.exe -s emulator-5562 install -r .\app\build\outputs\apk\debug\app-debug.apk
.\.tools\sdk\platform-tools\adb.exe -s emulator-5562 shell am start -W -n org.physicsai.lab/.MainActivity
```

For automated testing, keep the disposable PhysicsAI30 emulator running and use `.\physicsai.bat :core:test :app:assembleDebug :app:assembleDebugAndroidTest` followed by `.\tools\test-emulator.bat`. The launcher checks the emulator name and port before installing test packages. Do not run the connected test suite on a personal phone.

## Install on a phone without writing code

1. Connect an Android 8.0 or newer phone by USB, unlock it and choose File transfer from its USB notification. In File Explorer, copy PhysicsAI-0.10.0-debug.apk from the artifacts folder to the phone's Download folder.
2. On the phone open Files → Downloads and tap PhysicsAI-0.10.0-debug.apk. If prompted, open Settings and temporarily allow installation from that file manager only. Return, choose Install or Update, then Open. Turn that permission off again after installation. Respect any device management or security warnings.
3. Start with Lab. Camera access is optional. To test tracking, open Live → Allow camera → While using the app. See USER_GUIDE.md.
4. For USB debugging instead, enable Developer options by tapping Build number seven times in Settings → About phone (sometimes under Software information). Enable USB debugging, authorize only your own computer, then select the phone in Android Studio and click Run. Disable USB debugging when finished.

## Updating, troubleshooting and release

- Before upgrading, open Journal, select each important entry and choose Export JSON. Save copies outside app storage. Local camera images are excluded. Study and scene files can be opened in their own tools. Full journal restoration is unavailable. Installing an update with the same application ID and signing key normally retains data. Android Studio and the project-local SDK may use different debug keys.
- If installation says signature mismatch, return to the original signing setup. Uninstalling removes local records. Export first. Do not uninstall as a first troubleshooting step.
- If Gradle says Java 17 required, use physicsai.bat from this folder or set the Studio Gradle JDK. If SDK location is missing, check the SDK path and install Android 35. If a library cannot download, check internet access and proxy settings, then retry without --offline.
- If Windows says another process has a generated JAR open, close running build tasks and use `.\physicsai.bat --stop`. Then run `.\physicsai.bat clean --no-daemon` and `.\physicsai.bat`. Clean removes the Gradle build outputs, including the original debug APK.
- If no device appears, check adb devices, the USB authorization dialog and the cable. For a slow emulator verify virtualization is enabled and try software graphics. A busy virtual device may already be running. For a black camera, close other camera apps, check permissions and return to Live.
- For a production candidate first update the version, review compatibility and release requirements, run the full suite and test a real device. In Studio choose Build → Generate Signed Bundle / APK, choose Android App Bundle or APK, select app, then use a protected keystore outside Git, select release and finish. Back up the key securely. No release key or production artifact is included.

## Check production packaging

With this workspace open in PowerShell, run the following commands.

```powershell
.\physicsai.bat :core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug :app:assembleRelease :app:bundleRelease :app:lintRelease --no-daemon
.\tools\check-packages.ps1
```

The unsigned outputs are `app/build/outputs/apk/release/app-release-unsigned.apk` and `app/build/outputs/bundle/release/app-release.aab`. Keep them local. Use only the signed debug APK for development updates. Signing a production release needs a separate protected key and a distribution plan. Never uninstall the development app to solve a signature mismatch if you need its journal.

## Check study calculations locally

After running the core tests, verify the generated synthetic field records. These commands require Python 3 and use only its standard library.

```powershell
python examples/test_field.py
python examples/check_field.py core/build/reports/example/synthetic-field/attempts.csv
```

See the [field protocol](FIELD_PROTOCOL.md) for instructions on private prospective sessions.

## OpenCV packaging

The build resolves `org.opencv:opencv:4.12.0` from Maven Central. No OpenCV Manager app or separately installed OpenCV SDK is needed. The universal debug installer is substantially larger because it includes native binaries for four Android architectures. Keep both APKs and the bundle out of source control. After the package checks, run this additional standard-library Python check on the built files.

```powershell
python tools/check_native.py app/build/outputs/apk/debug/app-debug.apk app/build/outputs/apk/release/app-release-unsigned.apk app/build/outputs/bundle/release/app-release.aab
```
