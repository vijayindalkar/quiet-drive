# Quiet Drive Lab 3.0

In the **3.0 test update** open **Settings → Stereo lab**. Your normal launcher, shortcuts, updater and music controls remain in place. Android 8–9 offers an optional overlay permission for one temporary Home button. Hardware reads Android network status only when the tab opens or you refresh it.

To keep the stable launcher installed instead, [download the original standalone Lab](https://github.com/vijayindalkar/quiet-drive/releases/download/v3.0-lab1/QuietDrive-3.0-lab1.apk). It omits the network check, installer, Home role, notification listener, contacts and call-log access. Only the separate package can be removed independently of your launcher.

## While parked

1. Keep stock Bluetooth and the existing launcher installed. In **Return test**, link the verified Bluetooth player. Try **Open music** and use Recent apps or the notification to return. Compare the phone timeline with speaker output after 15 seconds.
2. For a second run, enable the temporary button on Android 8–9. Approve display over other apps only if desired. Return to the test app and choose **Open with Home button**. Tap **Quiet Drive Home** within 45 seconds. It starts the dashboard without finishing the factory activity or claiming audio focus. The system grant persists after the button disappears. Revoke it in Android settings after testing.
3. While playing, try **iPhone** for a 45-second [Apple Media Service](https://developer.apple.com/library/archive/documentation/CoreBluetooth/Reference/AppleMediaService_Reference/Specification/Specification.html) check. Choose only your own paired phone. This test requests track metadata and playback snapshots. It sends no media commands. Leaving the page closes the LE client.
4. With music stopped, test **Phonebook** shortcuts and **Hardware**. Factory screens are firmware-dependent. The hardware page reports the Android view of audio. Listen at the speakers to verify actual routing.

Stop if Bluetooth calling, audio, sleep or camera return changes. If you installed the separate Lab, remove only that app to discard the trial. Normal 3.0 updates cannot downgrade in place. This app does not modify the firmware or either installed player.


## Building

See [BUILD.md](BUILD.md) for the regular editions. To reproduce the standalone prerelease, check out tag v3.0-lab1 and use its instructions. On the 3.0 test branch, `bash lab-build.sh` builds a separate development version with a different version code. Run `python3 qa/run.py --lab` to check that development package. Keep any optional reference files and signing keys outside the repository.
