CircuitPad | Android 0.5.16 / Windows 0.5.4
Use the stable downloads page: https://circuitpad-rithikraj.vercel.app/#download
Install over that version to keep your layouts. Do not uninstall the Android app. The original CircuitPad 0.2.0 and Race Dash builds are separate.

- Close the old Windows receiver. Install the MSI over the earlier receiver. Run only one receiver at a time. The installer is unsigned; the publisher label is Rithikraj.
- For no-code USB: use a USB data cable, unlock the phone, permit USB debugging, and click USB Connect. Google Android Platform Tools (adb.exe) must be available. Xbox virtual output also requires a compatible installed ViGEmBus driver. The bundle does not install either one.
- On Android, use Edit Layout to drag or resize controls and change shapes and mapping. Close the compact inspector or press Done before driving. The single lever goes up for throttle and down for brake; release returns to neutral.
- For F1 25 UDP: enable telemetry, set Broadcast Off, IP 127.0.0.1, rate 20 Hz, format 2025, and use the same free port in the game and the receiver (20778 in the tested setup). For Forza, match the receiver's port (default 5300) and select Dash / Car Dash where offered.
- In the app, speed, gear and RPM appear only with live game data.


## Phone Studio (Windows 0.5.4 + Android 0.5.16)

1. Install the Android update over the existing Futuristic app. Do not uninstall it first.
2. Open CircuitPad on the unlocked phone; connect it by USB and allow USB debugging.
3. On Windows, wait for USB LINKED, then select **Phone Studio** and **Refresh phone**.
4. Choose **Appearance** for the cockpit style, **Layout** to drag or edit a control, or **Telemetry** for visibility, labels, and supported positions or colors. Select **Apply on phone**. Saving affects the currently active layout and cockpit; selecting another style loads its own layout.
5. Keep CircuitPad open on the phone while applying. If the phone changed in the meantime, refresh before applying. Phone Studio is intentionally unavailable over Wi-Fi.
6. To restore a missing cockpit badge, use **Settings > Appearance > Choose cockpit badge** on the phone. Select an original badge or choose **Show selected badge** when available.

Windows setup is unsigned. The publisher label is not a digital signature.