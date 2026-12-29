# First parked trial

Quiet Drive uses its own Android package. You can leave Tanmay’s Car Home and the original stereo apps installed. Keep Play Protect enabled. Open **one** Quiet Drive APK from the stereo’s file manager and launch it from the app drawer. If Android flags the file, stop and verify the warning. Keep your existing default Home during testing.

## Check Home while parked

Tap the striped icon to open **Themes**. Choose a car, then reopen **Themes** and switch between **Light mode** and **Dark mode**. The same car should stay selected. Check the title, time labels and controls outdoors and in a dim cabin. Switch cars while in light mode to check that the mode persists.

Select **WagonR** in **Themes** to see the pearl white sport design. In Quiet Drive 2.3 Animated, turn **Car animation** on and leave **Automatic slide** off. Stay on Home for 12 seconds to catch two winks, 10 seconds apart. If a speed reader is selected, motion requires a fresh reading of 0 km/h. Static keeps the car and text still.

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

The [animated dashboard](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.3/QuietDrive-2.3.html) can simulate both visible and private Bluetooth and missing speed. It cannot determine what the actual stereo shares. [Measurements and test limits](PERFORMANCE.md) · [Controls and downloads](README.md).
