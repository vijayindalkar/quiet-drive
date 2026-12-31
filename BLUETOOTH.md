# Bluetooth player and tests · 3.1 optional test

[3.1 test downloads](https://github.com/vijayindalkar/quiet-drive/releases/tag/v3.1) · [Stable downloads](https://github.com/vijayindalkar/quiet-drive/releases/latest) · [Setup](SETUP.md)

## Try the player while parked

1. Keep the original Bluetooth app and firmware installed. On a fresh 3.1 install Quiet Drive checks for two reviewed T3 p1 builds. If **Audio player** shows **Factory controls**, skip manual linking. The defaults are **BT player On**, **Stereo only Off**, **Auto titles On** and **Refresh after skip On**. Other apps may see title and artist replies.
2. To link manually, select the factory player in **Settings → Bluetooth app**. If prompted, choose **Use Quiet Drive** to turn off Stereo only. Tap **Audio player → Link Bluetooth → Use Bluetooth**. No notification access is needed for the verified player. If Spotify already advances silently, try the [input test](#when-the-phone-is-playing-but-the-speakers-are-silent) before opening the factory player.
3. Tap **Stereo Bluetooth** in Audio player. On a match, this opens the original music tab. Start playback on the phone and confirm that the speakers are audible. Leave the factory app open. The Devices section keeps the regular pairing shortcut.
4. Within two minutes, swipe down and expand **Return to Quiet Drive** (Android 8 through 12L). Tap **Quiet Drive Home** to go straight to the dashboard, or tap the notification body to return to Audio player. If unavailable, use Recent apps and select Quiet Drive. Avoid both factory Back arrows and its Home button. They may pause the phone. Neither shortcut presses a media key or requests audio focus. Android can still reclaim a [background process](https://developer.android.com/guide/components/activities/process-lifecycle).
5. Tap **Next** once in Quiet Drive. Check the phone for a track change. Try **Previous** and **Play / pause** separately. Successful commands show no pop-up. An error can still appear if the player is unavailable. Check the phone timer and speakers again after switching to Quiet Drive’s **Home** tab.
6. In **Settings → Bluetooth details**, confirm **Auto titles On** and **Refresh after skip On**. Restart the stereo and play music on the connected iPhone. Leave Quiet Drive Home untouched for 20 seconds. Check the title and artist. Start a different track on the phone after 30 seconds and repeat. Expect no song request prompt. Tap **Audio player → Refresh title** once only if the title fails to appear.
7. To restore other Android players, tap **Settings → Bluetooth details → BT player On**. If the system player changed, turn BT player off and back on to recheck. **Test audio** and **Test BT link** are separate diagnostics that suspend this player temporarily.

### When the phone is playing but the speakers are silent

This 3.1 test requires **Factory controls**. Park with the volume low and no call, navigation, projection or other audio source active. Stop if another source needs the speakers.

1. After starting the stereo, keep Quiet Drive Home open. Leave the factory player closed. Confirm the phone’s output is the stereo. Play Spotify on the phone and watch the timer for five seconds. Continue only if the timer advances and the speakers stay silent.
2. Open **Audio player → No sound?** to see the test. Tap **Use Bluetooth audio** once and wait 15 seconds without touching playback controls. Quiet Drive asks the factory player to select the input once. The stereo may start or pause playback when switching inputs.
3. Record whether Spotify’s timer kept moving, whether the factory app opened and whether sound returned. If audible, return to Quiet Drive Home and listen for another 15 seconds. A title alone cannot confirm sound.
4. If still silent or paused, try **Open music** and start playback manually if needed. Return through **Recent apps → Quiet Drive**. The factory Back arrows can still pause Spotify.

### Optional iPhone check

With music playing, open **Settings → Stereo lab → iPhone → Choose iPhone**. If listed, select your own paired phone and allow up to 45 seconds for an Apple Media Service reading. If the stereo has no eligible paired Bluetooth LE phone, skip this check. Factory controls and automatic titles work independently of this test.

### Refresh after skip

For verified **Factory controls**, the default **Refresh after skip** setting sends one title request after a successful Next or Previous dispatch. This works on Home and Audio player even when **Auto titles** is off. Other apps may receive the stereo’s reply. To disable, open **Settings → Bluetooth details → Refresh after skip**.

To isolate this test while parked, tap **Auto titles On** to turn it off. Tap Next once on Home and Previous once in Audio player. Check the title and artist each time. Each tap sends one transport command. Rapid skips clear the previous title and request the final track once, about 1.5 seconds after the last tap. A cancelled request can extend this wait to the end of its four-second reply window. Turn Auto titles back on afterward. With automatic titles on and a blank title, a Play / pause tap can bring the next check forward. No title request can confirm that the phone changed tracks or that the speakers are audible.

### Automatic titles

On **3.1**, a linked, verified factory player starts with **Auto titles On**. Quiet Drive saves the choice on the stereo. Version 3.0 stored only an explicit On, so a previous Off and an untouched setting both start On after this upgrade. To opt out, tap **Settings → Bluetooth details → Auto titles On**. Tap it again to re-enable. The choice survives app and stereo restarts. If still running **3.0**, use **Auto titles Off → Turn on** to enable periodic checks.

Home and Audio player request the song about 1.5 seconds after verification and focus. Quiet Drive waits up to four seconds for a reply and checks again ten seconds after a response or timeout. Phone changes can take a full cycle to appear. A Bluetooth reconnect can resume the checks. Quiet Drive sends no automatic playback command. **Refresh title** makes a single request without changing the saved setting. Keep **Refresh after skip** on for quicker updates after Next or Previous. Turn both settings off for manual updates only.

Other apps may receive the title and artist in the stereo’s reply. Quiet Drive keeps the text in memory for up to 30 seconds after a valid reply, clearing it on disconnect or leaving the app. The choice is local to the app. Clearing app data or uninstalling removes it. Choosing another player or enabling Stereo only breaks the current link. To start checks on vehicle startup Quiet Drive must open to Home or Audio player, for example as the default Home app. No boot service or new Android permission is needed.

### What the readings mean

**Factory controls** uses the [factory music component](src/in/quietdrive/home/FactoryMusic.java) only for an enabled, selected, preinstalled Bluetooth 1.0 app with a matching SHA-256 digest. Verification runs off the UI thread. Version 1.0 alone cannot identify a compatible build. The app sends one package-scoped command per tap. It never retries through another player. The stereo offers a single toggle and no time or seek feedback through this interface. The combined button and track hint reflect those limits. Real speaker behavior still needs a parked test.

**No factory match** means the Bluetooth 1.0 file could not be verified. Other builds keep the Android Bluetooth session and browser path. Separate music activity, Android media buttons and Browser in **Bluetooth details** describe Android declarations. The factory music tab can work with all three unavailable. A title report cannot enable controls. Linked mode skips unrelated players.

**Stereo report** marks unverified display text on other firmware. Some systems may share titles with other apps until the Bluetooth app restarts after a title request. These unverified players keep the **Request title → Request once** warning. Automatic checks are unavailable for them. No contact, call or pairing commands are part of the music interface.

**Connected now** shows Android connections. Audio and headset profiles appear first. A Bluetooth LE **Data link** is separate from music playback. A reported name appears outside the Android count. Display reports expire after 30 seconds without a refresh or when the player link closes. Quiet Drive saves no report history. If no player is available, use the original player for controls.

## Compare the installed launcher

In **2.6.1 and later**, tap **Settings → Theme check** while parked. No other APK is needed. Keep the factory launcher installed and leave your Home default unchanged. Results stay on the stereo. Use **Refresh** to repeat the comparison.

- The version comparison uses the 7.3.8 build name. A base match lacks the exact suffix. A separate signer check compares the current certificate with [Theme 9.7.2](https://github.com/cbkii/ts-theme/blob/main/docs/FEASIBILITY.md). Matching certificates do not imply identical features.
- The media permission belongs to the displayed app. A listener or service listed in the report may lack access. The custom Cardoor service and the Android media browser are distinct. A Bluetooth reference in a display configuration can mean an icon alone. The separate music shortcut check looks for the specific TS20 activity on a system Bluetooth app. A negative result says nothing about other screens.
- The check uses Android package information and looks for one Bluetooth package name in the known launcher's public display configuration. It never launches or binds to Theme, sends media commands, reads phone records or requests a new permission. Android can limit the results.
- To check live updates, leave the factory player open in Recent apps, switch to the original Theme dashboard and change tracks once on the phone. Watch whether the title changes. A theme preview cannot answer this. If a **Media mode** setting exists, note the current option without changing it. Compare with **Test BT link** below. Song titles, contacts and device IDs are unnecessary.

With **Stereo only** enabled, tap either audio tab and choose **Use Quiet Drive** to restore both tabs. **Open stereo** preserves Stereo only. Enabling Stereo only unlinks the Bluetooth player. Link it again after this comparison.

## Diagnostic comparison while parked

1. In **Settings → Bluetooth app**, select the factory Bluetooth app. Open **Settings → Bluetooth details**. Turn **Stereo only** off. **Test BT link** appears when the selected system app is `com.tw.bt`.
2. Tap **Test BT link → Start**. Leave **Also request track info** unchecked. Select the music note in the stereo app, play a track on the phone and wait 15 seconds.
3. Swipe down and tap **Return to Quiet Drive** or use Recent apps. The stereo’s Back button can stop playback. Leave **Test Next once** alone on the first pass.
4. Wait seven seconds. Compare **Away**, **Back**, **Browser**, **Notification**, **Android contacts** and **Android recent calls** with what you hear. No names, numbers or titles are needed. **End BT test** closes the temporary link.
5. On a second run you can try **Test Next once** in the notification before returning. It sends one Android media command and may skip a track in another player. Verify whether the phone actually changes tracks. **Also request track info** is a separate optional check. Some firmware can broadcast titles to other apps until the factory app restarts.

The factory Bluetooth app may receive music on a hardware module while Android sees no local player. The test separates those two possibilities. The existing **Test audio** comparison also works with other Bluetooth apps and with Stereo only enabled.

| Reading | Meaning | Useful next check |
|---|---|---|
| Players 0 while away and back | Android exposed no usable non-call session at the sample times. | Check the browser after the second sample. |
| BT with keys listed while away only | A Bluetooth player advertised playback actions before the return. | Compare returning through the notification and Recent apps. Check whether the phone paused or kept playing silently. |
| Notification says Android Next sent | Android accepted a key down and key up for dispatch. There is no delivery acknowledgement. | Check for a real skip in the factory player or on the phone. |
| Browser connected | A matching Android service granted a controller token. | Check the player actions. Try Previous, Play or pause, and Next in Audio player before leaving Quiet Drive. |
| Browser not offered | No usable browser was listed under the two checked packages. | Use the stereo music tab. Ask the supplier for a documented playback interface for the specific firmware. |
| Song signal seen with no player | The optional test observed title data without a control session. | Check whether it follows a second song. Text alone never enables control or confirms sound. |
| Android contacts or recent calls show none visible | The Android query returned no visible rows. Some firmware hides entries. | Verify contact sharing on the phone and download the phonebook in the original Bluetooth app. If that is empty too, fix sync there first. |

The test is scoped to the selected system app. It compares Android activity while away and after return before it connects a media browser. It tries an enabled, exported service in the factory package first. If absent, it checks the system Bluetooth package. An ambiguous endpoint, access refusal, timeout or unexpected token owner ends the attempt. In link mode, Audio player targets only the Bluetooth packages. It does not retry in another player. Normal mode retains the Android media key fallback. Successful key presses show no pop-up.

The optional signals are described on other units in [StradaOS](https://github.com/lordnordic-debug/StradaOS/releases/tag/v2.47.0) and [Centralis](https://github.com/sasj93/centralis-launcher/blob/main/app/src/main/java/com/centralis/launcher/core/bt/TopwayBtBridge.kt). Listening is off by default. The receiver accepts bounded display text only. Other apps may send misleading text. Quiet Drive does not trust this signal for identity or commands. The test does not read notifications or upload phone data. Use only the readings above if sharing results.

## Engineering references

- [Google's media controller test application](https://developer.android.com/media/optimize/mct) checks both active sessions and browser services.
- [Android 8 media buttons](https://developer.android.com/media/legacy/media-buttons) explains when Android discards keys.
- Android 8.1 declares an optional [Bluetooth media service](https://android.googlesource.com/platform/packages/apps/Bluetooth/+/oreo-mr1-release/AndroidManifest.xml#314). The [base profile defaults](https://android.googlesource.com/platform/packages/apps/Bluetooth/+/oreo-mr1-release/res/values/config.xml#21) are manufacturer configurable.
- [Android automotive profiles](https://source.android.com/docs/automotive/ivi_connectivity) and [Apple Bluetooth profiles](https://support.apple.com/en-us/102842) separate music transport, remote controls and phonebook exchange. A vendor stereo may implement these outside the Android services.
- [A similar report on different hardware](https://github.com/IrvingGuerra/litedash/issues/68) describes a visible song and ignored keys. It does not establish compatibility with another controller. Quiet Drive sends no raw hardware commands.
