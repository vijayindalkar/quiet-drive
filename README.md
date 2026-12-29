# Quiet Drive

A lightweight, offline Android launcher for aftermarket car stereos. Keep music on your phone, put the controls within reach and use the head unit’s original Bluetooth and equalizer apps.

![Quiet Drive playing a sample track with the pearl WagonR](docs/wagon.webp)

## Download 2.3

Choose one edition. Both use the same app ID and signing key, so installing one replaces the other. Android 6.0 or later is required.

| Edition | Download | Home screen |
| --- | --- | --- |
| Animated | [QuietDrive-2.3.apk](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.3/QuietDrive-2.3.apk) · 198.4 kB | Short gestures every 10 seconds, scrolling long titles and an optional slide to Bluetooth |
| Static | [QuietDrive-2.3-Static.apk](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.3/QuietDrive-2.3-Static.apk) · 190.2 kB | Still artwork, fixed text and manual tab changes |

[Release notes](https://github.com/vijayindalkar/quiet-drive/releases/tag/v2.3) · [SHA-256 checksums](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.3/SHA256SUMS) · [Download the interactive demo](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.3/QuietDrive-2.3.html) · [Watch the themes](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.3/QuietDrive-Themes.mp4)

Open the downloaded HTML file locally to try both editions. The demo uses simulated contacts, song titles and vehicle speeds. It plays no audio and makes no calls.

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

[Design review](DESIGN.md) · [Landscape references](artwork/README.md) · [Download the eight backgrounds](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.3/QuietDrive-Backgrounds.zip) · [Flash Red loop](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.3/Flash-Red.webp)

[WagonR Sport video](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.3/WagonR-Sport.mp4) · [Transparent animated WebP](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.3/WagonR-Sport.webp) · [All theme animations](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.3/QuietDrive-Animations.zip)

**Home** has playback controls, the equalizer and the app drawer. **Bluetooth** provides device, contact, recent-call and dial-pad views where Android exposes that data. **Audio player** shows media details and seeking when supported.

Speed is opt-in and requires a compatible paired Bluetooth Classic ELM327 reader. When a reader is configured, a moving vehicle or missing speed reading pauses the Home animation. Without a reader the app cannot determine whether the vehicle is moving. Use Static or disable motion if distracting.

## Privacy and readiness

There is no internet, location, microphone or direct-call permission. Song access, contacts, call history and Bluetooth permissions are optional. The app keeps preferences and the selected adapter address locally. It saves no track, phonebook, call or speed history. See the [manifest](AndroidManifest.xml).

Version 2.3 passed Android simulation and browser tests. The emulator measurements in the performance guide are from 2.1. Physical head units vary, especially in how they handle Bluetooth, reverse cameras and the Home button. This software does not modify firmware.

## Credits

Quiet Drive is an independent project. App lookup and media handling adapt [Tanmay Pandey’s Car Home 1.3.0](https://github.com/mrtanmaypandey/car-home/tree/v1.3.0) under its [MIT licence](assets/Car-Home-LICENSE.txt). The setup checklist was inspired by the [1.5.0 release notes](https://github.com/mrtanmaypandey/car-home/releases/tag/v1.5.0). The audio bars use [Sam Herbert’s SVG Loaders](assets/SVG-Loaders-LICENSE.txt). [Manrope](assets/Manrope-OFL.txt) and [Newsreader](assets/Newsreader-OFL.txt) are supplied with their SIL Open Font Licences.

The white WagonR character is a custom illustration. Other fan themes adapt supplied artwork depicting [Disney and Pixar characters](https://www.pixar.com/cars). Characters, vehicle designs and trademarks belong to their respective owners. No affiliation, endorsement or licence to third-party artwork is implied.

