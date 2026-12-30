# Quiet Drive dashboard archive

[Open the interactive archive](https://vijayindalkar.github.io/quiet-drive/) to try **2.6.10**, the latest stable release. [Download 2.6.10 from GitHub](https://github.com/vijayindalkar/quiet-drive/releases/tag/v2.6.10) or [revisit 2.6, the previous stable release](https://vijayindalkar.github.io/quiet-drive/#2.6).

Select a release to change the preview, APK links and release notes. On a small screen, use the version picker above the dashboard.

The archive loads one dashboard at a time. All thirteen previews preceding 2.6.10 are unchanged. Versions 2.1 through 2.6 use the original browser previews byte for byte. The sandbox keeps each dashboard’s temporary settings separate. Four additional test releases have links in **Other test builds** because they shipped without an interactive preview.

The simulated previews from 2.6.3 to 2.6.10 use the 2.6 renderer and a local model of compatible factory controls. Open **Audio player → Link Bluetooth → Use Bluetooth**. Try **Stereo Bluetooth → Return to Quiet Drive**, then **Request title → Request once**. The sample title expires after 30 seconds. The page cannot connect to phones, validate an installation, play audio or make calls.

## Skip refresh and expressions

In [2.6.10](https://vijayindalkar.github.io/quiet-drive/#2.6.10), link the sample Bluetooth player and tap **Next** or **Previous** on Home or Audio player. The old title clears right away. Each tap changes tracks and the preview requests one fresh title 1.5 seconds after the last tap. Play and pause leave the title alone. Leaving the preview cancels a pending request.

**Bluetooth details → Refresh after skip** starts on for the linked player. It works even when **Auto titles** is off. Turn off **Refresh after skip** to keep only the regular ten-second checks if you enabled Auto titles. On compatible stereos, other apps may receive the song title and artist. This preview uses sample data only.

In Animated mode, tap the body of a parked car on Home to try its next expression. Each tap restarts the timer. **Settings → Expression timer** switches between five seconds by default and three seconds. The seven animated themes retain their five expressions each. The other five portraits stay still. Reduced motion, hidden tabs, racing, theme transitions and missing or positive speed readings suspend the gestures.

**Settings → Recommended apps** includes [EinkBro on F-Droid](https://f-droid.org/repo/info.plateaukao.einkbro_160800.apk), a 4.6 MiB WebView browser, after Maps Go and Termux. **Settings → Default browser** explains how to select EinkBro on the stereo. The preview leaves your browser unchanged.

## Shuffle timer and Auto titles

In [2.6.9](https://vijayindalkar.github.io/quiet-drive/#2.6.9), choose **Animated → Settings → Shuffle themes**. Pick 30 seconds, 5 minutes, 10 minutes, 15 minutes or Off. A check marks the current choice. The browser remembers this interval across reloads when storage is available. The default is Off. An earlier enabled shuffle setting keeps its 15-minute interval. Still mode hides the picker and stops the timer.

To try automatic sample reports, link the Bluetooth player and open **Settings → Bluetooth details → Auto titles**. This starts off. After confirmation, the demo requests the title and artist on Home and Audio player, then checks every ten seconds. A skip clears the old title and requests the new one after 1.5 seconds. Reports expire after 30 seconds without a response. The demo forgets the link, consent and sample titles on reload.

**Stereo Bluetooth** shows two simulated notification actions for two minutes. **Return to Quiet Drive** returns to Audio player. **Quiet Drive Home** goes straight to Home. Neither action changes the simulated playback state. On a stereo, the factory app may pause phone audio when you press Back.

## Termux

In 2.6.9, **Settings → Recommended apps** includes **Termux** after Google Maps Go. **Download APK** opens the [108 MiB universal Termux APK on F-Droid](https://f-droid.org/repo/com.termux_1002.apk). The preview does not install it.

## Google Maps Go

In [2.6.8](https://vijayindalkar.github.io/quiet-drive/#2.6.8), open **Settings → Recommended apps**. The first option is [Google Maps Go](https://play.google.com/store/apps/details?id=com.google.android.apps.mapslite), which requires Chrome. It opens Google Play in a new tab. The other four links still open the latest GitHub releases. The browser preview does not install apps on your stereo.

## Photo finish

In [2.6.7](https://vijayindalkar.github.io/quiet-drive/#2.6.7), tap the red lightning button on Home to race Lightning McQueen and WagonR. Watch the tongue reach the checkered line first. Tap again or press Escape to cancel. Still mode and reduced motion show the finish as a single frame. The ordinary Flash Red theme, rolling entrances and expressions keep their original artwork.

## Theme relay

Open [2.6.6](https://vijayindalkar.github.io/quiet-drive/#2.6.6) and select a theme, or turn on **Settings → Shuffle themes · 15 min**. Flash Red, WagonR, Pearl, Storm Blue, Pacific, Copper and Dinoco drive out and roll into place. A checkered flag reveals the five still portraits. **Replay** repeats a rolling entrance. Changing light or dark mode keeps the car parked.

Each of the seven moving cars cycles through five expressions. The first starts just under a second after parking. Each lasts two seconds and the next starts ten seconds after the previous one. Shuffle waits while Home is hidden, the race is active, a control is held, or a speed reading is missing or above zero.

## Flash Red

The [2.6.5 test dashboard](https://vijayindalkar.github.io/quiet-drive/#2.6.5) opens on Flash Red. A standalone preview with a saved theme keeps that selection. Choose **Flash Red** or **WagonR** to see the wheels turn as the car rolls into place. **Replay** repeats the entrance for either car. Automatic shuffle and palette changes skip the entrance.

In 2.6.5 and 2.6.6 the red circle on Home starts the original Flash Red and WagonR race. Tap again or press Escape to cancel. The button is labelled **Ka-Chow!** in [2.6.4](https://vijayindalkar.github.io/quiet-drive/#2.6.4). Earlier previews keep the race button outside the dashboard. The archive loads the two car images from the 2.6 release on demand.

With the speed display enabled, a zero reading is required. Still mode and reduced motion skip the entrance and show a brief picture in place of the race.

## Maintenance

GitHub Pages serves the root of this branch directly. Use `python3 -m http.server 8080 --bind 127.0.0.1` for a local preview. No server-side application or analytics are needed.

Run `python3 tools/build.py` to verify the six archived previews and rebuild all eight simulated previews and two archive race images. To recover the inputs from public releases, use `python3 tools/build.py --fetch`. The builder verifies the recorded hashes before use. Each older preview has a pinned digest. Version 2.6.7 embeds the same race-only McQueen texture as the Android package from `tools/mcqueen.webp`. The standalone preview does not fetch extra files. The 2.6.6 build reuses the existing posters and sprint renderer, replaces unused sprite frames with `tools/eyes.js`, `tools/motion.js` and `tools/expressions.js`, and adds `tools/wheels.js` and `tools/relay.js` for theme changes.

With Node, Playwright and Chrome installed, run `node tools/test.cjs`. This serves an isolated copy under the project URL path and checks the controls, sizes, version history, downloads, factory simulation and race.

Run `node tools/relay-test.cjs` to check all 132 directed theme changes with both manual selection and the 15-minute timer, all 35 expressions and interruption handling. The test uses a virtual browser clock.

Run `node tools/shuffle-test.cjs` to check all shuffle intervals, persistence, migration, Still mode, speed and interaction guards. Run `node tools/titles-test.cjs` to check title consent, polling, expiry and the temporary return actions on sample data.

Run `node tools/skip-test.cjs` to exercise rapid skips across Home and Audio player, long title scrolling, privacy, cancellation and independent refresh settings. Run `node tools/tap-test.cjs` to check touchscreen coordinates, transparent margins, all 35 immediate expressions, both timer settings, storage, still portraits and motion guards.
