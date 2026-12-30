# First parked trial

Quiet Drive uses its own Android package. You can leave Tanmay’s Car Home and the original stereo apps installed. Keep Play Protect enabled. Open **one** Quiet Drive APK from the stereo’s file manager and launch it from the app drawer. If Android flags the file, stop and verify the warning. Keep your existing default Home during testing.

## Bluetooth audio test in 2.4.1

Park first. With a song playing through the stereo’s built-in Bluetooth music tab, switch to Quiet Drive through **Recent apps** if available. Compare with opening Android Settings the same way. On [Android 9, Back can finish an activity](https://developer.android.com/guide/components/activities/tasks-and-back-stack#back-press) and the stereo app can respond differently to Home. Check whether the phone actually pauses or the song timer keeps moving.

The optional [test APK](https://github.com/vijayindalkar/quiet-drive/releases/tag/v2.4.1) replaces the installed Quiet Drive app. Choose the same edition. Leave the default launcher unchanged. The stable updater skips this build. Android typically blocks installing a lower version code over a higher one. Turn off Stereo only to restore the usual controls. Uninstalling to revert to 2.4 would erase Quiet Drive preferences.

1. In **Settings → Bluetooth app**, choose the built-in Bluetooth app you use for music.
2. In **Settings → Bluetooth details**, switch **Stereo only** on. On Home, Bluetooth and Audio player now open the factory app. Normal player monitoring, media keys in the dashboard and automatic slide are off. Your previous preferences are preserved.
3. Tap **Audio player**, select the music-note tab and start playback. On Android 8 through 12L, swipe down from the top and tap **Return to Quiet Drive**. This silent shortcut disappears on return or after two minutes. If notifications or the shade are unavailable, switch through Recent apps if possible. Leave the factory app in Recent apps.
4. Compare with using the stereo’s Home button. Check whether the phone pauses, and try Play once on the phone with the dashboard visible. Quiet Drive never resumes playback automatically.
5. For an Android comparison, prepare a track, open **Bluetooth details → Test audio → Start** and immediately select the stereo music tab. Leave it playing for 15 seconds. Switch back using the notification or Recent apps. Wait two seconds for the readings. A missing or delayed sample means retry. Changing screens or pressing Refresh clears the report.

**Away** is measured while Quiet Drive is in the background. **Back** is measured after it resumes. [Music](https://developer.android.com/reference/android/media/AudioManager#isMusicActive()) indicates activity Android can see from any app. Volume is Android’s media volume. [Players](https://developer.android.com/reference/android/media/session/MediaSessionManager#getActiveSessions(android.content.ComponentName)) counts Android media sessions excluding the system phone service. Zero can coexist with working Bluetooth audio. A player changing from playing to paused is evidence of a transition. The readings cannot identify who sent Pause or measure sound at the speakers.

The test makes two on-demand reads even with Stereo only enabled. It uses existing Android access and keeps results on this screen. It requires no microphone, USB debugging, network connection or firmware changes. Share just the two result lines and the Bluetooth app component if troubleshooting. Keep personal details private.

## Update Quiet Drive

1. Park and connect the stereo to Wi-Fi or a phone hotspot. For 2.3 and earlier, install a signed 2.4 or newer APK from the [latest GitHub release](https://github.com/vijayindalkar/quiet-drive/releases/latest) once. Choose the same edition to keep its behavior. Leave the existing installation in place so Android can retain your settings.
2. From 2.4 onwards tap **Settings → Check for updates**. This checks the latest stable GitHub version and downloads only a newer build of your current edition to private cache. Stay on the screen until verification finishes. Back cancels a pending check. If the stereo is offline, reconnect and tap **Try again**.
3. Quiet Drive checks the byte count, GitHub SHA-256 digest, Android package ID, edition, version name, higher version code and signing certificate. If verification fails, the rejected file is discarded. Do not install an unverified replacement.
4. If shown, **Review permission** opens [Android’s install-source settings](https://developer.android.com/reference/android/content/pm/PackageManager#canRequestPackageInstalls()). Return to Quiet Drive and tap **Install update**. Confirm only the expected Quiet Drive update in the Android installer. Revoke any temporary install permission after installation. Keep Play Protect enabled.
5. On Android 6 or a stereo without a compatible system installer, use **Open GitHub release** and install the matching APK manually through the browser or a USB drive. The HTML preview provides direct links only. Normal music and phone controls still work offline.

## Check Home while parked

Tap the striped icon to open **Themes**. Choose a car, then reopen **Themes** and switch between **Light mode** and **Dark mode**. The same car should stay selected. Check the title, time labels and controls outdoors and in a dim cabin. Switch cars while in light mode to check that the mode persists.

Select **WagonR** in **Themes** to see the pearl white sport design. In Quiet Drive 2.4 Animated, turn **Car animation** on and leave **Automatic slide** off. Stay on Home for 12 seconds to catch two winks, 10 seconds apart. If a speed reader is selected, motion requires a fresh reading of 0 km/h. Static keeps the car and text still.

## Start with your iPhone

1. **Open Settings → Setup & checks.** Choose the original Bluetooth app and the original equalizer from their app lists. A check mark means Android can resolve the shortcut. Confirm it opens the right screen.
2. **Play Spotify on your iPhone.** Use the stereo’s original Bluetooth connection. Check that the original music screen shows two successive track titles. The phone can stream or play its own downloads. The stereo can stay offline.
3. **Try optional Song access.** This opens Android notification access, a broad permission. Grant Quiet Drive media access only if comfortable. Return, tap Refresh and check Song title. The launcher consumes Android media sessions. It does not read notification content. [Android 10 and earlier can block this on devices marked low RAM](https://developer.android.com/reference/android/service/notification/NotificationListenerService). The 1 GB rating alone does not establish the flag.
4. **Open Settings → Bluetooth details.** Check the low-RAM flag, reported player, title, artist and supported commands. Try Previous, Pause and Next. If the stereo displays data only inside its own Bluetooth app, use **Bluetooth → Stereo Bluetooth**. Neither a phone hotspot nor an internet connection publishes the private track, phonebook or call data to Android.
5. **Check audio, EQ and camera.** Test the speakers, wheel or panel controls, a normal phone call, return to music, sleep and reconnect. Confirm the camera view and normal return from reverse before making any launcher permanent. The app leaves camera switching to the stereo.
6. **Leave speed off unless you have a reader.** [Vehicle speed](OBD.md) uses a compatible paired Bluetooth Classic ELM327 device and a supported OBD request. A dash means there is no fresh reading. Keep the car’s own speedometer as your reference.

If the optional checks work, **Settings → Default home app** opens Android's chooser. To roll back, select your previous launcher before removing Quiet Drive. No root, ADB, MCU update, system flash or factory reset is part of this trial.

## What carried over from Tanmay

[Car Home 1.5.0](https://github.com/mrtanmaypandey/car-home/releases/tag/v1.5.0) introduced guided setup and diagnostics. Quiet Drive combines those ideas into one optional screen, with a local RAM and APK readout. The [release guide](https://github.com/mrtanmaypandey/car-home/blob/v1.5.0/README.md) covers shortcuts, Home selection, engine readers and troubleshooting. This version focuses on Bluetooth and uses no background startup service, voice prompts, GPS or fault-code library. The [upstream licence](https://github.com/mrtanmaypandey/car-home/blob/v1.5.0/LICENSE) keeps 1.3.0 under MIT. The shared app lookup and media logic comes from that earlier version. We implemented the new checklist and diagnostics independently.

The [animated dashboard](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.4/QuietDrive-2.4.html) can simulate both visible and private Bluetooth and missing speed. It cannot determine what the actual stereo shares. [Measurements and test limits](PERFORMANCE.md) · [Controls and downloads](README.md).
