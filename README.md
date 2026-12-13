# CircuitPad

CircuitPad turns an Android phone into a customizable Windows game controller. It supports tilt and touch steering, pedals and shift paddles, editable cockpit layouts, and a dashboard for supported game telemetry. The companion Windows receiver also includes Phone Studio for editing a connected phone over USB.

**Downloads:** [CircuitPad download page](https://circuitpad-rithikraj.vercel.app/#download)

## Get started

1. Install the Android APK directly over the same app to preserve saved layouts. Do not uninstall it first. A separately signed build does not update the distributed APK.
2. Install the Windows x64 receiver on the gaming PC. The downloadable MSI is unsigned. Keep Windows security protections enabled.
3. For USB, install [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools), connect a data cable, and approve USB debugging only on a PC you trust. Select **USB Connect** on Windows. Wi-Fi uses a pairing code.
4. Xbox 360 / DualShock virtual output also needs a compatible ViGEmBus driver, installed separately. ViGEmBus is [retired](https://docs.nefarius.at/projects/ViGEm/End-of-Life/). Without it, Monitor Only can show input, but the game won't receive a virtual controller.
5. On the phone, **Connect → PC download page** and **Copy PC link** remain available after first-run setup. The app does not start a download automatically.

## Repository

- **android/** — Android Java app, resources, build script and host tests.
- **windows/** — C# Windows Forms receiver, Phone Studio, and compiled-in self-tests.
- **setup/** — native MSI build script.
- **vendor/** — MIT-licensed ViGEm client DLL used at compile time. This is not the Windows driver. Third-party notices are in **docs/**.
- **site/** — static download page source. Build artifacts are hosted separately, not stored in Git.
- **docs/** — setup notes and English user guide (TXT).

## Build on Windows

Use PowerShell. For Android, install JDK 21, SDK Platform 36 and Build-Tools 36.1.0; set JAVA_HOME and, if needed, ANDROID_HOME.

    .\android\build.ps1
    .\windows\build.ps1
    .\setup\build-native.ps1

The Android command defaults to unsigned output. To sign with your own key, supply CIRCUITPAD_KEYSTORE, CIRCUITPAD_KEY_ALIAS, CIRCUITPAD_STOREPASS and CIRCUITPAD_KEYPASS through your local environment. Keep the key outside this repo. Production signing material is not included.

The Windows scripts use the Windows .NET Framework 4.x compiler and built-in MSI tooling. The Windows build runs self-tests and renders dashboard previews in dist/. The installer packages the receiver, the client DLL and notices, not ADB or ViGEmBus.

To serve the website, host the contents of site/ as static files and provide the named APK, MSI, guide PDF and checksums under site/downloads/. See site/index.html for exact paths. If you host a fork at a different URL, update PC_DOWNLOAD_URL in MainActivity.java before rebuilding Android.

## Assets and compatibility

The distributed APK uses original CircuitPad cockpit badges rather than official racing team logos. CircuitPad is not affiliated with any game publisher or racing organization. Game names identify compatibility. Telemetry and controller availability vary by game and PC configuration.

Third-party components retain their own notices. No general open-source license for CircuitPad is declared in this package.