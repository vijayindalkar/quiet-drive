# First parked trial

Quiet Drive uses its own Android package. You can leave Tanmay’s Car Home and the original stereo apps installed. Keep Play Protect enabled. Open **one** Quiet Drive APK from the stereo’s file manager and launch it from the app drawer. If Android flags the file, stop and verify the warning. Keep your existing default Home during testing.

## Update Quiet Drive

**[2.6.10 is stable](https://github.com/vijayindalkar/quiet-drive/releases/tag/v2.6.10). [3.1 is an optional test](https://github.com/vijayindalkar/quiet-drive/releases/tag/v3.1).** Each update replaces the installed launcher. Android blocks an ordinary in-place downgrade. Keep the current installation to preserve settings.

1. Park and connect to Wi-Fi or a hotspot. Open **Settings → Check for updates**. The initial check looks for a newer stable build.
2. To try 3.1 from 2.6.10 or 3.0, tap **Latest including tests** and check for **3.1 (test build)**. This includes tests for one check only. **Reinstall** downloads the exact installed version and edition again.
3. Wait for verification. Quiet Drive checks the file size, GitHub SHA-256 digest, package ID, edition, signing certificate and version. Back cancels a pending check. If offline, reconnect and tap **Try again**.
4. If prompted, tap **Review permission** to open [Android’s install-source settings](https://developer.android.com/reference/android/content/pm/PackageManager#canRequestPackageInstalls()). Return to Quiet Drive. Tap **Install test build**, **Install update** or **Confirm reinstall** as appropriate. Confirm Android’s installer and revoke any temporary install permission afterward.

**Manual download.** On Android 6 or an older launcher without the test option, open the release link above for your chosen version. Under **Assets**, pick the APK matching your edition. Static includes `-Static` in the filename. Open it from the browser or file manager, or transfer it by USB. The short link [v.gd/qdrive](https://v.gd/qdrive) goes to the latest stable release.

## Wi-Fi and recommended apps

The **Wi-Fi** icon on Home opens Android’s Wi-Fi chooser or settings. Enter passwords there. Quiet Drive never saves them. Toggle **Settings → Wi-Fi shortcut** to hide the icon.

In **Settings → Recommended apps**, choose **Play Store** beside **Google Maps Go**. If the store is unavailable, Quiet Drive tries the same [Google Play listing](https://play.google.com/store/apps/details?id=com.google.android.apps.mapslite) in a browser. Install while parked and return here to tap **Open**. Google Maps Go requires Chrome. Device compatibility is shown by Google Play. The full Google Maps app is separate.

On Android 7 and later **Termux → Download APK** opens [F-Droid’s universal Termux 0.118.3 APK](https://f-droid.org/repo/com.termux_1002.apk) in your browser (108 MiB). Install while parked. For future updates use [the same F-Droid source](https://f-droid.org/packages/com.termux/) for Termux and its plugins. A terminal alone does not enable wireless debugging. On Android 8.1 the [standard ADB over Wi-Fi procedure](https://developer.android.com/tools/adb#wireless) requires an authorized initial USB connection. No debugging is required for Bluetooth playback.

On Android 7 and later, **EinkBro → Download APK** opens [F-Droid’s 4.6 MiB build](https://f-droid.org/en/packages/info.plateaukao.einkbro/). The [browser](https://github.com/plateaukao/einkbro/releases/tag/v16.8.0) uses the stereo’s Android WebView. After installation, tap **Settings → Default browser** in Quiet Drive, then **Browser app → EinkBro** in Android. If the system only opens Settings, look under Apps → Default apps. Some firmware hides this menu. Quiet Drive never changes the default itself. [Google Maps Go](https://play.google.com/store/apps/details?id=com.google.android.apps.mapslite) still requires Chrome. For browser navigation, try [Google Maps on the web](https://www.google.com/maps).

The list also includes [Tanmay’s four recommendations](https://github.com/mrtanmaypandey/car-home/blob/v1.5.0/README.md#recommended-apps). Tap **Open** for an installed app, or **GitHub** to review its publisher and release assets. Choose [NewPipe](https://github.com/TeamNewPipe/NewPipe/releases/latest) for video while parked, [Metrolist](https://github.com/MetrolistGroup/Metrolist/releases/latest) for streaming, [Auxio](https://github.com/OxygenCobalt/Auxio/releases/latest) for local music, or [LocalSend](https://github.com/localsend/localsend/releases/latest) to transfer files on the same network. These apps are optional and update independently.

## Check a slow hotspot

While parked, compare the same site on the stereo and a second device connected to the same hotspot, one at a time. If both are slow, check cellular reception and the phone’s hotspot allowance. If only the stereo is slow, bring the phone closer, reconnect with the Home Wi-Fi button and compare again. If the iPhone offers **Maximize Compatibility**, try it off first and switch it back on if the stereo loses the network. [Apple notes that compatibility mode may reduce performance](https://support.apple.com/en-us/119837).

For optional diagnostics, [WiFiAnalyzer 3.3.1](https://github.com/VREMSoftwareDevelopment/WiFiAnalyzer/releases/tag/V3.3.1-F-DROID) is about 2 MiB and shows signal and channel congestion. A scan can require location access. [personalDNSfilter 1.50.61.5](https://github.com/IngoZenz/personaldnsfilter/releases/tag/1.50.61.5) is about 0.6 MiB and can block unwanted requests through a local VPN. Filtering may interfere with sites. Neither changes the mobile data rate. Quiet Drive runs no speed test, VPN or background Wi-Fi scan.

## Try the photo finish and rolling themes

While parked, turn on **Show car** and **Car animation** in Animated. Choose **Themes → Flash Red**, then **Themes → Storm Blue**. Flash Red rolls away first. Storm Blue drives in and settles. Choosing the same rolling car again replays its entrance. Automatic shuffle uses the same transition at the interval you choose. Changing the light or dark setting alone skips the motion. Back finishes a change immediately and leaves the selected car in place.

WagonR, Flash Red, Storm Blue, Dinoco, Copper, Pacific and Pearl have five expressions. Tap the car itself to play the next expression immediately. With Animated selected, **Settings → Expression timer** switches between 5 seconds and 3 seconds. Tapping restarts this timer. During a race or rolling transition, wait for the car to settle. When an OBD reader is configured, wait for a fresh zero-speed reading. The other five themes use a moving checkered flag over a fixed portrait. With motion disabled, themes switch immediately.

While parked, tap the red **lightning bolt** next to **Audio player**. Animated runs one 2.85-second race. WagonR leads until Lightning McQueen stretches his tongue across the line. Static and reduced motion show a still. Tap the bolt again or press Back to dismiss the race. No Bluetooth setup is needed to try it.

With OBD speed enabled, animations require a fresh zero reading and stop if it changes. The entrance is skipped if the adapter is reconnecting when you choose a car. With OBD off, the app cannot detect movement. Use the button only while parked.

### Race sound

In 3.1, the red bolt plays a single “Ka-Chow!” by default in both editions, including the still view. The engine starts with the badge. The voice comes in as it reaches full size. Try it while parked with the volume low. **Settings → Race sound** mutes the clip independently of the visual. Automatic expressions and theme changes stay silent.

To replace the sound, use **Settings → Choose race sound → Choose file**. Select a playable audio-only file such as an MP3 or WAV, up to **1.5 seconds and 256 KB**. A successful import turns race sound on and saves a local copy. **Choose race sound → Remove clip** deletes that copy and restores the default. The original file stays in place.

## Bluetooth player

On a fresh 3.1 installation with one of the two verified T3 p1 players, look for **Factory controls**. Quiet Drive selects the player and starts with **Stereo only Off**, **BT player On**, **Auto titles On** and **Refresh after skip On**. Existing app and player selections are preserved. To link manually, choose the original player under **Settings → Bluetooth app**, keep **Stereo only** off and tap **Audio player → Link Bluetooth → Use Bluetooth**. To switch back to local Android players, tap **Settings → Bluetooth details → BT player On**.

If the phone is playing but the stereo is silent, see the [parked input test](BLUETOOTH.md#when-the-phone-is-playing-but-the-speakers-are-silent). The optional Apple Media test requires a Bluetooth LE phone visible to Android. Skip it if the list is empty. It reads playback details and sends no playback commands.

On a recognized T3 p1 system, **Factory controls** appears in Audio player. Start playback through **Stereo Bluetooth** once and leave that app open. Return using the notification or Recent apps. Try **Next** once, then use Quiet Drive’s **Home** tab. Check the phone timer and the speakers separately. If **No factory match** appears in Bluetooth details, Quiet Drive keeps the Android player path. Keep the factory software installed.

**Refresh after skip** is on by default for verified factory players. Press Next or Previous in Quiet Drive. The title clears and a new request follows the last tap by about 1.5 seconds. If a previous request was still waiting, allow its four-second response window to finish. Other apps may receive the stereo’s reply. Turn off **Settings → Bluetooth details → Refresh after skip** to disable these extra requests.

In **3.1**, linked players showing **Factory controls** automatically request the title and artist on Home and Audio player. This starts when the dashboard opens and repeats about every ten seconds. An upgrade from 3.0 starts with **Auto titles On** even if it was off. Change it under **Settings → Bluetooth details**. Your new choice survives restarts. **Refresh title** is an optional one-tap check. To use fully manual updates, turn off both **Auto titles** and **Refresh after skip**. Other apps may receive the stereo’s reply. On **3.0**, tap **Auto titles Off → Turn on** to enable periodic requests.

From **Audio player → Stereo Bluetooth**, expand the return notification and choose **Quiet Drive Home** to bypass both factory Back arrows. The [parked walkthrough](BLUETOOTH.md) covers the music screen and the tests. Ordinary Bluetooth launches also offer a silent return shortcut on Android 8 through 12L where available. It disappears after two minutes or on return. Leave the stereo app open in Recent apps.

## Factory Bluetooth data

Use [Test BT link](BLUETOOTH.md) on supported stereos to see what Android shares. If the stereo has call history but Quiet Drive is empty, use the factory lists. The dial pad’s **Continue to dialer** passes the number to an Android dialer for confirmation. If none is available, enter it in the factory app. Quiet Drive cannot place a call directly.

## Find the connected phone

With **Stereo only** off, open **Bluetooth → Devices**. **Connected now** shows the devices Android reports as connected. If prompted, allow nearby devices to read this list. **Saved (3)**, for example, means three remembered pairings. Tap it to inspect the saved list and **Connected** to switch back. Tap **Manage devices** to open Android’s Bluetooth settings.

From 2.6.2 onward, audio and headset links appear first. A **Data link** can belong to a Bluetooth LE device. An unverified stereo report appears separately and never adds to the count. A connection can exist without music playing. If the phone works in the built-in music tab but Android reports no live connection, open **Stereo Bluetooth**. Some head units keep their connection or speaker route private. Granting internet, contacts or call history access will not expose that route.

## Bluetooth audio test

Park first. With a song playing through the stereo’s built-in Bluetooth music tab, switch to Quiet Drive through **Recent apps** if available. Compare with opening Android Settings the same way. On [Android 9, Back can finish an activity](https://developer.android.com/guide/components/activities/tasks-and-back-stack#back-press) and the stereo app can respond differently to Home. Check whether the phone actually pauses or the song timer keeps moving.

Use this separate comparison only if you need to isolate player monitoring. Leave the default launcher unchanged. Enabling **Stereo only** unlinks the Bluetooth player. Switch it off after the test and [link the player again](#bluetooth-player).

1. In **Settings → Bluetooth app**, choose the built-in Bluetooth app you use for music.
2. In **Settings → Bluetooth details**, switch **Stereo only** on. In 2.6, Bluetooth and Audio player now open the factory app. In 2.6.1 and later, choose **Open stereo** from the prompt for the same test. **Use Quiet Drive** turns Stereo only off and opens the chosen in-app tab. **Cancel** leaves the preference unchanged. Normal player monitoring, dashboard media keys and automatic slide are off.
3. Tap **Audio player**, select the music-note tab and start playback. On Android 8 through 12L, swipe down from the top and tap **Return to Quiet Drive**. This silent shortcut disappears on return or after two minutes. If notifications or the shade are unavailable, switch through Recent apps if possible. Leave the factory app in Recent apps. Back may pause the phone.
4. Compare with using the stereo’s Home button. Check whether the phone pauses, and try Play once on the phone with the dashboard visible. Quiet Drive never resumes playback automatically.
5. For an Android comparison, prepare a track, open **Bluetooth details → Test audio → Start** and immediately select the stereo music tab. Leave it playing for 15 seconds. Switch back using the notification or Recent apps. Wait two seconds for the readings. A missing or delayed sample means retry. Changing screens or pressing Refresh clears the report.

**Away** is measured while Quiet Drive is in the background. **Back** is measured after it resumes. [Music](https://developer.android.com/reference/android/media/AudioManager#isMusicActive()) indicates activity Android can see from any app. Volume is Android’s media volume. [Players](https://developer.android.com/reference/android/media/session/MediaSessionManager#getActiveSessions(android.content.ComponentName)) counts Android media sessions excluding the system phone service. Zero can coexist with working Bluetooth audio. A player changing from playing to paused is evidence of a transition. The readings cannot identify who sent Pause or measure sound at the speakers.

The test makes two on-demand reads even with Stereo only enabled. It uses existing Android access and keeps results on this screen. It requires no microphone, USB debugging, network connection or firmware changes. Share just the two result lines and the Bluetooth app component if troubleshooting. Keep personal details private.

## Check Home while parked

Tap the striped icon to open **Themes**. Choose a car, then reopen **Themes** and switch between **Light mode** and **Dark mode**. The same car should stay selected. Check the title, time labels and controls outdoors and in a dim cabin. Switch cars while in light mode to check that the mode persists.

Select **WagonR** in **Themes** to see the pearl white sport design. In 2.6.10 Animated, turn **Car animation** on and leave **Automatic slide** off. Tap the car for an immediate reaction. Watch it change expressions at the default five-second interval, then try three seconds under **Settings → Expression timer**. If a speed reader is selected, motion requires a fresh reading of 0 km/h. Doc Hudson, Luigi, Ramone, Fillmore and Flo are still portraits. Static keeps every car and the text still.

In Animated, open **Settings → Shuffle themes** and pick **30 sec**, **5 min**, **10 min**, **15 min** or **Off**. A check mark shows the current choice. The timer is off by default. Upgrading keeps the existing 15-minute setting if shuffle was on. Changing the interval starts a full countdown on return to Home. Back leaves your choice unchanged.

The timer uses device uptime. The app waits for Home to be visible and idle and, with a speed reader configured, for a fresh zero-speed reading. It keeps your light or dark mode. Picking a theme manually restarts the timer. You can turn off car animation and still shuffle themes. Static has no shuffle timer.

## Start with your iPhone

1. **Open Settings → Setup & checks.** Choose the original Bluetooth app and the original equalizer from their app lists. A check mark means Android can resolve the shortcut. Confirm it opens the right screen.
2. **Play Spotify on your iPhone.** Use the stereo’s original Bluetooth connection. Check that the original music screen shows two successive track titles. The phone can stream or play its own downloads. The stereo can stay offline.
3. **Skip Song access for verified Factory controls.** For other Android players, optional Song access opens Android notification access, a broad permission. Grant Quiet Drive media access only if comfortable. Return, tap Refresh and check Song title. The launcher consumes Android media sessions. It does not read notification content. [Android 10 and earlier can block this on devices marked low RAM](https://developer.android.com/reference/android/service/notification/NotificationListenerService). The 1 GB rating alone does not establish the flag.
4. **Open Settings → Bluetooth details.** Check the low-RAM flag, reported player, title, artist and supported commands. Try Previous, Pause and Next. If the stereo displays data only inside its own Bluetooth app, use **Bluetooth → Stereo Bluetooth**. Neither a phone hotspot nor an internet connection publishes the private track, phonebook or call data to Android.
5. **Check audio, EQ and camera.** Test the speakers, wheel or panel controls, a normal phone call, return to music, sleep and reconnect. Confirm the camera view and normal return from reverse before making any launcher permanent. The app leaves camera switching to the stereo.
6. **Leave speed off unless you have a reader.** [Vehicle speed](OBD.md) uses a compatible paired Bluetooth Classic ELM327 device and a supported OBD request. A dash means there is no fresh reading. Keep the car’s own speedometer as your reference.

If the optional checks work, **Settings → Default home app** opens Android's chooser. To roll back, select your previous launcher before removing Quiet Drive. No root, ADB, MCU update, system flash or factory reset is part of this trial.

## What carried over from Tanmay

[Car Home 1.5.0](https://github.com/mrtanmaypandey/car-home/releases/tag/v1.5.0) introduced guided setup and diagnostics. Quiet Drive combines those ideas into one optional screen, with a local RAM and APK readout. The [release guide](https://github.com/mrtanmaypandey/car-home/blob/v1.5.0/README.md) covers shortcuts, Home selection, engine readers and troubleshooting. This version focuses on Bluetooth and uses no background startup service, GPS or fault-code library. The [upstream licence](https://github.com/mrtanmaypandey/car-home/blob/v1.5.0/LICENSE) keeps 1.3.0 under MIT. The shared app lookup and media logic comes from that earlier version. We implemented the new checklist and diagnostics independently.

The [animated dashboard](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.6.10/QuietDrive-2.6.10.html) can simulate both visible and private Bluetooth and missing speed. It cannot determine what the actual stereo shares. [Measurements and test limits](PERFORMANCE.md) · [Controls and downloads](README.md).
