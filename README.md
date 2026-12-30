# Quiet Drive

A lightweight Android launcher with offline controls for aftermarket car stereos. Keep music on your phone, put the controls within reach and use the head unit’s original Bluetooth and equalizer apps.

[Try the interactive dashboard](https://vijayindalkar.github.io/quiet-drive/) · [Open stable 2.6](https://vijayindalkar.github.io/quiet-drive/#2.6)

Try the [2.6.10 dashboard](https://vijayindalkar.github.io/quiet-drive/#2.6.10) with sample data or install the [optional 2.6.10 Android test build](https://github.com/vijayindalkar/quiet-drive/releases/tag/v2.6.10) while parked. In Animated, tap one of the seven expressive cars or choose a 3- or 5-second **Expression timer**. **Recommended apps** now includes EinkBro, a small browser. Use **Settings → Default browser** to choose it in Android. [Check a slow hotspot](https://github.com/vijayindalkar/quiet-drive/blob/v2.6.10/SETUP.md#check-a-slow-hotspot).

With **Factory controls** linked, **Next** and **Previous** on Home or Audio player request the new title about 1.5 seconds after the last tap. Other apps may receive the title and artist. **Settings → Bluetooth details → Refresh after skip** lets you disable this even when periodic **Auto titles** is off. To return from Stereo Bluetooth, expand the notification and tap **Quiet Drive Home**. The factory Back arrows can pause playback. [Test the audio return while parked](https://github.com/vijayindalkar/quiet-drive/blob/v2.6.10/BLUETOOTH.md).

Tap the red lightning button on Home to start the race. WagonR leads until Lightning McQueen sticks out his tongue to cross the finish line first. Flash Red is still available as a dashboard theme. Switch cars to see the rolling transitions and expressions.

![Quiet Drive playing a sample track with the pearl WagonR](docs/wagon.webp)

## Download Quiet Drive 2.6

Choose one edition. Both use the same app ID and signing key, so installing one replaces the other. Android 6.0 or later is required.

| Edition | Download | Home screen |
| --- | --- | --- |
| Animated | [QuietDrive-2.6.apk](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.6/QuietDrive-2.6.apk) · 305.7 kB | Seven car gestures, scrolling titles, optional 15-minute shuffle and automatic slide |
| Static | [QuietDrive-2.6-Static.apk](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.6/QuietDrive-2.6-Static.apk) · 293.4 kB | All 12 themes with still artwork, fixed text and manual changes |

[Release notes](https://github.com/vijayindalkar/quiet-drive/releases/tag/v2.6) · [SHA-256 checksums](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.6/SHA256SUMS) · [Interactive demo](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.6/QuietDrive-2.6.html)

Open the downloaded HTML file locally to try both editions. The demo uses simulated devices, contacts, song titles and vehicle speeds. It plays no audio and makes no calls.

## Update from the stereo

While parked, connect the stereo to the internet. From 2.4 or later, including the 2.5.1 test build, tap **Settings → Check for updates**. Quiet Drive downloads a newer stable release of the installed edition and verifies it. Tap **Install update** and confirm in Android.

**Latest including tests** in 2.6 checks the seven most recent public releases for a newer stable or test build. It labels test builds before installation. This choice applies once. **Check again** always checks stable releases. **Reinstall 2.6** downloads the installed version and edition again. Android asks you to confirm installation in each case.

For manual installation, type **[v.gd/qdrive](https://v.gd/qdrive)** and check that you reach [GitHub Releases](https://github.com/vijayindalkar/quiet-drive/releases/latest). Open **Assets**, download the matching APK and open it on the stereo. Keep the current installation in place to preserve settings. See [update steps and troubleshooting](SETUP.md#update-quiet-drive).

## Quick access

Tap the **Wi-Fi** icon on Home to choose a network in Android. Hide it in **Settings → Wi-Fi shortcut**. **Settings → Recommended apps** opens NewPipe, Metrolist, Auxio or LocalSend if installed, or links to the developer’s release page. These optional apps are separate downloads.

## Bluetooth in 2.6

**Bluetooth → Devices** opens **Connected now**. It shows only live connections Android reports. Tap **Saved** to see remembered pairings. Some stereos keep their phone connection and audio route inside the factory app. In that case, open **Stereo Bluetooth** to check the active phone.

The [Bluetooth link test](BLUETOOTH.md) from 2.5.1 is included in both editions. For a supported factory player, open **Settings → Bluetooth details**, turn off **Stereo only** and tap **Test BT link** while parked. It checks whether Android exposes playback controls, a track title, contacts and recent calls. Music may remain audible even when Android reports no player.

Use the [parked audio test](SETUP.md#bluetooth-audio-test) to compare playback when switching apps. If playback pauses when you press Home, try **Settings → Bluetooth details → Stereo only**. This opens the factory player from either audio tab and stops Quiet Drive’s usual player monitoring. The result depends on the stereo firmware.

## First drive

1. Park before installation. Keep the original launcher selected while testing. Open the APK from the stereo’s file manager and launch Quiet Drive from the app drawer. Keep Play Protect enabled.
2. Open **Settings → Setup & checks**. Choose the original Bluetooth and EQ shortcuts. Pair your phone in the usual stereo app and play a track.
3. If you want track details, review the optional notification access prompt. Try two tracks and check whether the reported title changes.
4. Check audio, steering controls, calls, camera switching and sleep recovery before changing the default Home app. To undo the change, restore the previous Home app before uninstalling.

[Setup and troubleshooting](SETUP.md) · [Optional OBD-II speed](OBD.md) · [Build and test](BUILD.md) · [Memory measurements](PERFORMANCE.md)

## Themes and controls

The **12 themes** include ten distinct characters from the Cars films, the custom WagonR and Pearl, an alternate finish for Lightning McQueen. Doc Hudson, Luigi, Ramone, Fillmore and Flo have still portraits. The original seven designs keep their gestures in Animated, including the pearl-white WagonR’s wink every ten seconds.

Tap the striped **Themes** button to choose a car and switch between **Light mode** and **Dark mode**. Both choices survive a restart. In Animated, turn on **Settings → Shuffle themes · 15 min** for a different theme every 15 minutes. Shuffle keeps the brightness mode and waits until Home is visible and idle. Picking a theme manually restarts the timer.

![Twelve themes in dark mode on the left and light mode on the right](docs/QuietDrive-Scenes.png)

[Design review](DESIGN.md) · [Artwork sources](artwork/README.md) · [Download the 13 backgrounds](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.5/QuietDrive-Backgrounds.zip)

[Seven original gestures](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.4/QuietDrive-Animations.zip) · [Watch the seven clips](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.4/QuietDrive-Themes.mp4) · [Flash Red loop](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.4/Flash-Red.webp) · [WagonR Sport video](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.4/WagonR-Sport.mp4) · [WagonR animated WebP](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.4/WagonR-Sport.webp)

**Home** has playback controls, the equalizer and the app drawer. **Bluetooth** provides device, contact, recent-call and dial-pad views where Android exposes that data. **Audio player** shows media details and seeking when supported.

Speed is opt-in and requires a compatible paired Bluetooth Classic ELM327 reader. With a reader configured, car gestures and shuffle require a fresh zero-speed reading. Without a reader the app cannot determine whether the vehicle is moving. Choose Static or switch off animation and shuffle if distracting.

## Privacy and readiness

Quiet Drive uses internet access only for on-demand GitHub downloads and update checks. It sends no contacts, calls, tracks, phone names, speed or adapter details. GitHub and its download host receive normal HTTPS requests, including the IP address. The install-request permission lets Quiet Drive open the system installer for a verified APK. There is no location, microphone or direct-call permission. Song access, contacts, call history and Bluetooth permissions are optional. The app keeps preferences and the selected adapter address locally. It saves no track, phonebook, call or speed history. See the [manifest](AndroidManifest.xml).

[Verification](PERFORMANCE.md) covers Android simulation and browser tests. The emulator memory measurements are from 2.1. Physical head units vary, especially in how they handle Bluetooth, reverse cameras and the Home button. This software does not modify firmware.

## Credits

Quiet Drive is an independent project. App lookup and media handling adapt [Tanmay Pandey’s Car Home 1.3.0](https://github.com/mrtanmaypandey/car-home/tree/v1.3.0) under its [MIT licence](assets/Car-Home-LICENSE.txt). The setup checklist was inspired by the [1.5.0 release notes](https://github.com/mrtanmaypandey/car-home/releases/tag/v1.5.0). The audio bars use [Sam Herbert’s SVG Loaders](assets/SVG-Loaders-LICENSE.txt). [Manrope](assets/Manrope-OFL.txt) and [Newsreader](assets/Newsreader-OFL.txt) are supplied with their SIL Open Font Licences.

The white WagonR character is a custom illustration. The [fan artwork and its sources](artwork/README.md#character-portraits) are separate from the code licences. Characters, vehicle designs and trademarks belong to their respective owners. No affiliation, endorsement or licence to third-party artwork is implied.
