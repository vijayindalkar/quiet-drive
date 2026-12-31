# Quiet Drive

A lightweight Android launcher with offline controls for aftermarket car stereos. Keep music on your phone, put the controls within reach and use the head unit’s original Bluetooth and equalizer apps.

[Try the interactive dashboard](https://vijayindalkar.github.io/quiet-drive/#2.6.10) · [Latest stable release](https://github.com/vijayindalkar/quiet-drive/releases/latest)

![Quiet Drive playing a sample track with the pearl WagonR](docs/wagon.webp)

## Stable and test releases

**[Stable 2.6.10](https://github.com/vijayindalkar/quiet-drive/releases/tag/v2.6.10)** remains the everyday release. For the [3.0 test](https://github.com/vijayindalkar/quiet-drive/releases/tag/v3.0), open **Settings → Check for updates → Latest including tests** on 2.6.10. Confirm 3.0 and review Android’s installer while parked. Both [Animated](https://github.com/vijayindalkar/quiet-drive/releases/download/v3.0/QuietDrive-3.0.apk) and [Static](https://github.com/vijayindalkar/quiet-drive/releases/download/v3.0/QuietDrive-3.0-Static.apk) update the same app. Returning to a lower version through Android’s normal installer is blocked.

To keep 2.6.10 on the stereo, use the [separate Lab APK](https://github.com/vijayindalkar/quiet-drive/releases/tag/v3.0-lab1) for Bluetooth checks only.

### New in the 3.0 test

- See both release channels under **Check for updates**. The optional test channel always requires a tap.
- Open **Settings → Stereo lab** to test the temporary Home shortcut, Apple Media Service on a paired iPhone, factory phone shortcuts and on-demand hardware and internet status. See the [parked test](LAB.md) before changing permissions.
- Hold an item in **All apps** to pin or unpin it. Hold **All apps** on Home to see up to three pinned apps. The drawer keeps the launch targets locally.

## Download Quiet Drive 2.6.10

Choose one edition. Both use the same app ID and signing key, so installing one replaces the other. Android 6.0 or later is required.

| Edition | Download | Home screen |
| --- | --- | --- |
| Animated | [QuietDrive-2.6.10.apk](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.6.10/QuietDrive-2.6.10.apk) · 383.6 kB | Seven rolling cars, 35 expressions, scrolling titles and optional timed shuffle |
| Static | [QuietDrive-2.6.10-Static.apk](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.6.10/QuietDrive-2.6.10-Static.apk) · 363.1 kB | All 12 themes with still artwork, fixed text and manual changes |

[Release notes](https://github.com/vijayindalkar/quiet-drive/releases/tag/v2.6.10) · [SHA-256 checksums](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.6.10/SHA256SUMS) · [Interactive demo](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.6.10/QuietDrive-2.6.10.html)

Open the downloaded HTML file locally to try both editions. The demo uses simulated devices, contacts, song titles and vehicle speeds. It plays no audio and makes no calls.

## Update from the stereo

While parked, connect the stereo to the internet. From 2.4 or later, including the 2.5.1 test build, tap **Settings → Check for updates**. Quiet Drive downloads a newer stable release of the installed edition and verifies it. Tap **Install update** and confirm in Android. If you installed the 2.6.10 test build, you already have this release.

From 2.6 onward, **Latest including tests** checks the seven most recent public releases for a newer stable or test build. It labels test builds before installation. This choice applies once. **Check again** always checks stable releases. **Reinstall** downloads the installed version and edition again. Android asks you to confirm installation in each case.

For manual installation, type **[v.gd/qdrive](https://v.gd/qdrive)** and check that you reach [GitHub Releases](https://github.com/vijayindalkar/quiet-drive/releases/latest). Open **Assets**, download the matching APK and open it on the stereo. Keep the current installation in place to preserve settings. See [update steps and troubleshooting](SETUP.md#update-quiet-drive).

## What’s new in 2.6.10

On a linked stereo showing **Factory controls**, **Next** and **Previous** on Home and Audio player now request a new title about 1.5 seconds after the last tap. This works with Auto titles off. To disable it, switch off **Settings → Bluetooth details → Refresh after skip**. Other installed apps may receive the title and artist.

While parked, tap a rolling car to see its next expression. **Settings → Expression timer** switches between 5 seconds (default) and 3 seconds in Animated. The interval restarts with each tap.

On Android 7 or later, choose **Settings → Recommended apps → EinkBro → Download APK** for a small [WebView browser](https://f-droid.org/en/packages/info.plateaukao.einkbro/). Then open **Settings → Default browser → Browser app** in Android and select EinkBro. [Wi-Fi checks](SETUP.md#check-a-slow-hotspot) can help diagnose slow browsing.

In Animated, open **Settings → Shuffle themes** and choose **30 sec**, **5 min**, **10 min**, **15 min** or **Off**. The timer starts when you return to Home. Your selection survives a restart. Previously enabled timers stay at 15 minutes. Shuffle stays off if you haven’t enabled it.

For a linked player showing **Factory controls**, enable **Settings → Bluetooth details → Auto titles**. Home and Audio player then check for title and artist about every ten seconds. Other apps may receive the response. After launching **Stereo Bluetooth** from Audio player, expand the silent notification and choose **Quiet Drive Home** to avoid pressing either factory Back arrow. Speaker output still needs testing on the stereo.

**Settings → Recommended apps → Termux → Download APK** opens the [F-Droid universal APK](https://f-droid.org/repo/com.termux_1002.apk) on Android 7 and later (108 MiB).

While parked, open **Settings → Recommended apps → Google Maps Go**. Tap **Play Store** to view the [official listing](https://play.google.com/store/apps/details?id=com.google.android.apps.mapslite). After installation the button changes to **Open**. Maps Go requires Chrome.

[Try the interactive dashboard](https://vijayindalkar.github.io/quiet-drive/#2.6.10). Choose a different car or set a shuffle timer. WagonR, Flash Red, Storm Blue, Dinoco, Copper, Pacific and Pearl roll out and in with turning tires. A checkered flag reveals the five stationary portraits. Use **Replay** in the browser or select the same rolling car on Android for its entrance.

While parked, tap the red **lightning bolt** between **Audio player** and **Wi-Fi**. Lightning McQueen stretches his tongue over the checkered stripe just ahead of WagonR. The race runs once on any theme. The regular Flash Red portrait stays the same. Tap again or press Back to stop early. Static and reduced motion skip the entrance and show a brief still for the race. Playback controls remain available.

## Quick access

Tap the **Wi-Fi** icon on Home to choose a network in Android. Hide it in **Settings → Wi-Fi shortcut**. **Settings → Recommended apps** opens Google Maps Go, Termux, EinkBro, NewPipe, Metrolist, Auxio or LocalSend if installed. Otherwise, choose Play Store for Maps Go, Download APK for Termux or EinkBro, or GitHub for the other apps. These optional apps are separate downloads.

## Bluetooth

Quiet Drive supports factory controls for two recognized T3 p1 Bluetooth 1.0 builds. Test speaker output on your own stereo. While parked, select the factory app under **Settings → Bluetooth app** and choose **Audio player → Link Bluetooth → Use Bluetooth**. Look for **Factory controls**. Start music in **Stereo Bluetooth** and switch back through the silent **Return to Quiet Drive** notification or Recent apps. The factory Back button can close the audio source. Quiet Drive sends no playback commands on return. [Setup and testing](BLUETOOTH.md) covers supported players, the optional title request and how to check speaker output.

**Bluetooth → Devices** opens **Connected now**. It shows only live connections Android reports. Tap **Saved** to see remembered pairings. Some stereos keep their phone connection and audio route inside the factory app. In that case, open **Stereo Bluetooth** to check the active phone.

The [Bluetooth link test](BLUETOOTH.md) from 2.5.1 is included in both editions. For a supported factory player, open **Settings → Bluetooth details**, turn off **Stereo only** and tap **Test BT link** while parked. It checks whether Android exposes playback controls, a track title, contacts and recent calls. Music may remain audible even when Android reports no player.

Use the [parked audio test](SETUP.md#bluetooth-audio-test) to compare playback when switching apps. If playback pauses when you press Home, try **Settings → Bluetooth details → Stereo only**. This stops Quiet Drive’s usual player monitoring. Version 2.6 opens the factory player from either audio tab. In 2.6.1 and later, choose **Open stereo** to keep this mode or **Use Quiet Drive** to restore the built-in tabs. The result depends on the stereo firmware.

## First drive

1. Park before installation. Keep the original launcher selected while testing. Open the APK from the stereo’s file manager and launch Quiet Drive from the app drawer. Keep Play Protect enabled.
2. Open **Settings → Setup & checks**. Choose the original Bluetooth and EQ shortcuts. Pair your phone in the usual stereo app and play a track.
3. If you want track details, review the optional notification access prompt. Try two tracks and check whether the reported title changes.
4. Check audio, steering controls, calls, camera switching and sleep recovery before changing the default Home app. To undo the change, restore the previous Home app before uninstalling.

[Setup and troubleshooting](SETUP.md) · [Optional OBD-II speed](OBD.md) · [Build and test](BUILD.md) · [Memory measurements](PERFORMANCE.md)

## Themes and controls

The **12 themes** include ten distinct characters from the Cars films, the custom WagonR and Pearl, an alternate finish for Lightning McQueen. Doc Hudson, Luigi, Ramone, Fillmore and Flo have still portraits. In 2.6.10 Animated, each of the seven rolling cars takes turns winking, looking mischievous, bouncing happily, teasing and performing a signature gesture. The default interval is five seconds. Tap a car to advance right away.

Tap the striped **Themes** button to choose a car and switch between **Light mode** and **Dark mode**. Both choices survive a restart. In Animated, use **Settings → Shuffle themes** to set the interval. Shuffle keeps the brightness mode and waits until Home is visible and idle. Picking a theme manually restarts the timer.

![Twelve themes in dark mode on the left and light mode on the right](docs/QuietDrive-Scenes.png)

[Design review](DESIGN.md) · [Artwork sources](artwork/README.md) · [Download the 13 backgrounds](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.5/QuietDrive-Backgrounds.zip)

[Seven original gestures](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.4/QuietDrive-Animations.zip) · [Watch the seven clips](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.4/QuietDrive-Themes.mp4) · [Flash Red loop](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.4/Flash-Red.webp) · [WagonR Sport video](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.4/WagonR-Sport.mp4) · [WagonR animated WebP](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.4/WagonR-Sport.webp)

**Home** has playback controls, the equalizer and the app drawer. **Bluetooth** provides device, contact, recent-call and dial-pad views where Android exposes that data. **Audio player** shows media details and seeking when supported.

Speed is opt-in and requires a compatible paired Bluetooth Classic ELM327 reader. With a reader configured, car gestures and shuffle require a fresh zero-speed reading. Without a reader the app cannot determine whether the vehicle is moving. Choose Static or switch off animation and shuffle if distracting.

## Privacy and readiness

Quiet Drive uses internet access only for on-demand GitHub downloads and update checks. Quiet Drive sends no contacts, calls, tracks, phone names, speed or adapter details to GitHub. On a linked factory player, other apps on the stereo may receive the title and artist in a local Bluetooth response. GitHub and its download host receive normal HTTPS requests, including the IP address. The install-request permission lets Quiet Drive open the system installer for a verified APK. There is no location, microphone or direct-call permission. Song access, contacts, call history and Bluetooth permissions are optional. The app keeps preferences and the selected adapter address locally. It saves no track, phonebook, call or speed history. See the [manifest](AndroidManifest.xml).

[Verification](PERFORMANCE.md) covers Android simulation and browser tests. The emulator memory measurements are from 2.1. Physical head units vary, especially in how they handle Bluetooth, reverse cameras and the Home button. This software does not modify firmware.

## Credits

Quiet Drive is an independent project. App lookup and media handling adapt [Tanmay Pandey’s Car Home 1.3.0](https://github.com/mrtanmaypandey/car-home/tree/v1.3.0) under its [MIT licence](assets/Car-Home-LICENSE.txt). The setup checklist was inspired by the [1.5.0 release notes](https://github.com/mrtanmaypandey/car-home/releases/tag/v1.5.0). The audio bars use [Sam Herbert’s SVG Loaders](assets/SVG-Loaders-LICENSE.txt). [Manrope](assets/Manrope-OFL.txt) and [Newsreader](assets/Newsreader-OFL.txt) are supplied with their SIL Open Font Licences.

The white WagonR character is a custom illustration. The [fan artwork and its sources](artwork/README.md#character-portraits) are separate from the code licences. Characters, vehicle designs and trademarks belong to their respective owners. No affiliation, endorsement or licence to third-party artwork is implied.
