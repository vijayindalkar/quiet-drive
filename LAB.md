# Quiet Drive Lab 3.0

Standalone prerelease for parked head-unit checks. The launcher in the ordinary build remains the 2.6.10 baseline. Only the following build creates the separate `in.quietdrive.lab` application with its own settings and signing key.

```sh
bash lab-build.sh
python3 qa/run.py --lab --offline
```

Use the [toolchain in BUILD.md](BUILD.md). For an empty dependency cache omit `--offline` once. To exercise the installed-file verifier, set `QD_BT_FIXTURE` to an absolute path to a reviewed Bluetooth APK for the test run. The tests use the file as bytes and simulate the system package record. Without that variable, the tests simulate a successful package match. Keep fixture APKs and keys outside this repository.

Transfer only `dist/QuietDrive-3.0-lab1.apk`. The test app has no Home role, internet access, notification listener, installer, contacts or call-log permissions. Do not use the ordinary builds from this branch as updates.

1. Keep stock Bluetooth and the existing launcher installed. In **Return test**, link the verified Bluetooth player. Try **Open music** and use Recent apps or the notification to return. Compare the phone timeline with speaker output after 15 seconds.
2. For a second run, enable the temporary button on Android 8–9. Approve display over other apps only if desired. Return to the test app and choose **Open with Home button**. Tap **Quiet Drive Home** within 45 seconds. It starts the dashboard without finishing the factory activity or claiming audio focus. The system grant persists after the button disappears. Revoke it in Android settings after testing.
3. While playing, try **iPhone** for a 45-second [Apple Media Service](https://developer.apple.com/library/archive/documentation/CoreBluetooth/Reference/AppleMediaService_Reference/Specification/Specification.html) check. Choose only your own paired phone. This test requests track metadata and playback snapshots. It sends no media commands. Leaving the page closes the LE client.
4. With music stopped, test **Phonebook** shortcuts and **Hardware**. Factory screens are firmware-dependent. The hardware page reports the Android view of audio. Listen at the speakers to verify actual routing.

Stop if Bluetooth calling, audio, sleep or camera return changes. Remove Quiet Drive Lab to discard the trial. This app does not modify the firmware or either installed player.
