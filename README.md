# Quiet Drive

A lightweight Android launcher with offline controls for aftermarket car stereos. Keep music on your phone, put the controls within reach and use the head unit’s original Bluetooth and equalizer apps.

![Quiet Drive playing a sample track with the pearl WagonR](docs/wagon.webp)

## Optional Bluetooth test build

The [2.4.1 pre-release](https://github.com/vijayindalkar/quiet-drive/releases/tag/v2.4.1) adds **Settings → Bluetooth details → Stereo only** and a parked audio comparison. It can help isolate a pause when returning to Home. Hardware playback still needs checking on the affected stereo. Read the [test instructions](SETUP.md#bluetooth-audio-test-in-241) before installing. The stable updater skips pre-releases.

## Stable download 2.4

Choose one edition. Both use the same app ID and signing key, so installing one replaces the other. Android 6.0 or later is required.

| Edition | Download | Home screen |
| --- | --- | --- |
| Animated | [QuietDrive-2.4.apk](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.4/QuietDrive-2.4.apk) · 206.6 kB | Short gestures every 10 seconds, scrolling long titles and an optional slide to Bluetooth |
| Static | [QuietDrive-2.4-Static.apk](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.4/QuietDrive-2.4-Static.apk) · 198.4 kB | Still artwork, fixed text and manual tab changes |

[Release notes](https://github.com/vijayindalkar/quiet-drive/releases/tag/v2.4) · [SHA-256 checksums](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.4/SHA256SUMS) · [Download the interactive demo](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.4/QuietDrive-2.4.html) · [Watch the themes](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.4/QuietDrive-Themes.mp4)

Open the downloaded HTML file locally to try both editions. The demo uses simulated contacts, song titles and vehicle speeds. It plays no audio and makes no calls.

## Update from the stereo

Install 2.4 once while parked. To open the [latest release](https://github.com/vijayindalkar/quiet-drive/releases/latest) on a small keyboard, type **v.gd/qdrive**. Check that you land on `github.com/vijayindalkar/quiet-drive` before downloading.

For later releases, connect the stereo to the internet and tap **Settings → Check for updates**. Quiet Drive automatically downloads a newer stable APK of the installed edition and verifies it. Tap **Install update** and confirm in Android. See [update steps and troubleshooting](SETUP.md#update-quiet-drive). There are no scheduled network checks. The offline HTML preview offers direct download links for the selected edition.

## First drive

1. Park before installation. Keep the original launcher selected while testing. Open the APK from the stereo’s file manager and launch Quiet Drive from the app drawer. Keep Play Protect enabled.
2. Open **Settings → Setup & checks**. Choose the original Bluetooth and EQ shortcuts. Pair your phone in the usual stereo app and play a track.
3. If you want track details, review the optional notification access prompt. Try two tracks and check whether the reported title changes. Some stereos keep music, calls and contacts inside their own Bluetooth module. **Stereo Bluetooth** opens that interface.
4. Check audio, steering controls, calls, camera switching and sleep recovery before changing the default Home app. To undo the change, restore the previous Home app before uninstalling.

[Setup and troubleshooting](SETUP.md) · [Optional OBD-II speed](OBD.md) · [Build and test](BUILD.md) · [Memory measurements](PERFORMANCE.md)

## Themes and controls

All seven cars now have **light and dark modes**. Use the striped **Themes** button on the stereo or the sun and moon shortcut in the interactive preview. Switching modes keeps the current car. Both choices survive a restart.

![Seven cars in dark mode on the left and light mode on the right](docs/QuietDrive-Scenes.png)

The default WagonR keeps its pearl-white sport finish and 10-second wink. Flash Red uses the original unbadged Formula 1 car. Each car has a related landscape. The background stays faint, the playback controls share a glass bar and the headline shows the track or optional speed.

[Design review](DESIGN.md) · [Landscape references](artwork/README.md) · [Download the eight backgrounds](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.4/QuietDrive-Backgrounds.zip) · [Flash Red loop](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.4/Flash-Red.webp)

[WagonR Sport video](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.4/WagonR-Sport.mp4) · [Transparent animated WebP](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.4/WagonR-Sport.webp) · [All theme animations](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.4/QuietDrive-Animations.zip)

**Home** has playback controls, the equalizer and the app drawer. **Bluetooth** provides device, contact, recent-call and dial-pad views where Android exposes that data. **Audio player** shows media details and seeking when supported.

Speed is opt-in and requires a compatible paired Bluetooth Classic ELM327 reader. When a reader is configured, a moving vehicle or missing speed reading pauses the Home animation. Without a reader the app cannot determine whether the vehicle is moving. Use Static or disable motion if distracting.

## Privacy and readiness

Quiet Drive uses internet access only for on-demand GitHub updates. It sends no contacts, calls, tracks, speed, or adapter details. GitHub and its download host receive normal HTTPS requests, including the IP address. The install-request permission lets Quiet Drive open the system installer for a verified update. There is no location, microphone or direct-call permission. Song access, contacts, call history and Bluetooth permissions are optional. The app keeps preferences and the selected adapter address locally. It saves no track, phonebook, call or speed history. See the [manifest](AndroidManifest.xml).

Version 2.4 passed Android simulation and browser tests. The emulator measurements in the performance guide are from 2.1. Physical head units vary, especially in how they handle Bluetooth, reverse cameras and the Home button. This software does not modify firmware.

## Credits

Quiet Drive is an independent project. App lookup and media handling adapt [Tanmay Pandey’s Car Home 1.3.0](https://github.com/mrtanmaypandey/car-home/tree/v1.3.0) under its [MIT licence](assets/Car-Home-LICENSE.txt). The setup checklist was inspired by the [1.5.0 release notes](https://github.com/mrtanmaypandey/car-home/releases/tag/v1.5.0). The audio bars use [Sam Herbert’s SVG Loaders](assets/SVG-Loaders-LICENSE.txt). [Manrope](assets/Manrope-OFL.txt) and [Newsreader](assets/Newsreader-OFL.txt) are supplied with their SIL Open Font Licences.

The white WagonR character is a custom illustration. Other fan themes adapt supplied artwork depicting [Disney and Pixar characters](https://www.pixar.com/cars). Characters, vehicle designs and trademarks belong to their respective owners. No affiliation, endorsement or licence to third-party artwork is implied.

