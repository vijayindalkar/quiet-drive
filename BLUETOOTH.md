# Bluetooth player and tests · 2.6.2

[Stable downloads](https://github.com/vijayindalkar/quiet-drive/releases/tag/v2.6) · [Setup](SETUP.md)

## Try the player while parked

1. Select your factory app under **Settings → Bluetooth app**. On either audio tab, choose **Use Quiet Drive** if prompted. **Link Bluetooth** appears for the selected system app `com.tw.bt`.
2. In **Audio player**, choose **Link Bluetooth → Use Bluetooth**. This saves the player choice. Quiet Drive listens while it is open. It never starts playback on return.
3. Tap **Stereo Bluetooth** from Audio player. If the system offers an accessible dedicated music screen, Quiet Drive tries it first. Otherwise choose the music note in the original app. Play on the phone. The Devices tab always opens the usual pairing screen.
4. Swipe down and choose **Return to Quiet Drive** within two minutes on Android 8 through 12L. If unavailable, use Recent apps. Leave the original player in Recents. Back or Home may pause the phone. The normal return shortcut sends no keys.
5. Check whether playback continues through the speakers. Change the track on the phone. Does the title follow? If a player is available, tap **Next** once and check the phone separately. A command can be accepted without changing the song.
6. To restore local Android players, tap **Settings → Bluetooth details → BT player On**. The separate **Test audio** and **Test BT link** comparisons temporarily suspend the saved link.

### What the readings mean

**Settings → Bluetooth details** checks the selected factory app for its music screen, an exported media button receiver and an Android media browser. **Listed** describes a declaration. It cannot establish delivery, and runtime receivers may be invisible. A connected browser or media session is stronger evidence. The linked player targets Bluetooth sessions only. It skips unrelated music apps even if the Bluetooth player disappears.

**Stereo report** marks unverified track text. The optional **Request title → Request once** asks the selected factory package for a track. Some systems then share song titles with other apps until the Bluetooth app restarts. Skip it if that is a concern. Enabling the link never sends this request by itself. No caller details, address or pairing command are requested.

**Connected now** shows Android connections. Audio and headset profiles appear first. A Bluetooth LE **Data link** is separate from music playback. A reported name appears outside the Android count. Display reports expire after 30 seconds without a refresh or when the player link closes. Quiet Drive saves no report history. If no player is available, use the original player for controls.

## Compare the installed launcher

In **2.6.1 or 2.6.2**, tap **Settings → Theme check** while parked. No other APK is needed. Keep the factory launcher installed and leave your Home default unchanged. Results stay on the stereo. Use **Refresh** to repeat the comparison.

- The version comparison uses the 7.3.8 build name. A base match lacks the exact suffix. A separate signer check compares the current certificate with [Theme 9.7.2](https://github.com/cbkii/ts-theme/blob/main/docs/FEASIBILITY.md). Matching certificates do not imply identical features.
- The media permission belongs to the displayed app. A listener or service listed in the report may lack access. The custom Cardoor service and the Android media browser are distinct. A Bluetooth reference in a display configuration can mean an icon alone. The separate music shortcut check looks for the specific TS20 activity on a system Bluetooth app. A negative result says nothing about other screens.
- The check uses Android package information and looks for one Bluetooth package name in the known launcher's public display configuration. It never launches or binds to Theme, sends media commands, reads phone records or requests a new permission. Android can limit the results.
- To check live updates, leave the factory player open in Recent apps, switch to the original Theme dashboard and change tracks once on the phone. Watch whether the title changes. A theme preview cannot answer this. If a **Media mode** setting exists, note the current option without changing it. Compare with **Test BT link** below. Song titles, contacts and device IDs are unnecessary.

With **Stereo only** enabled, tap either audio tab and choose **Use Quiet Drive** to restore both tabs. **Open stereo** preserves Stereo only. The existing setting in **Bluetooth details** works on all three releases.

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

The test is scoped to the selected system app. It compares Android activity while away and after return before it connects a media browser. It tries an enabled, exported service in the factory package first. If absent, it checks the system Bluetooth package. An ambiguous endpoint, access refusal, timeout or unexpected token owner ends the attempt. In link mode, Audio player targets only the Bluetooth packages. It does not retry in another player. Normal mode retains standard Android key fallback and reports when a generic key was sent.

The optional signals are described on other units in [StradaOS](https://github.com/lordnordic-debug/StradaOS/releases/tag/v2.47.0) and [Centralis](https://github.com/sasj93/centralis-launcher/blob/main/app/src/main/java/com/centralis/launcher/core/bt/TopwayBtBridge.kt). Listening is off by default. The receiver accepts bounded display text only. Other apps may send misleading text. Quiet Drive does not trust this signal for identity or commands. The test does not read notifications or upload phone data. Use only the readings above if sharing results.

## Engineering references

- [Google's media controller test application](https://developer.android.com/media/optimize/mct) checks both active sessions and browser services.
- [Android 8 media buttons](https://developer.android.com/media/legacy/media-buttons) explains when Android discards keys.
- Android 8.1 declares an optional [Bluetooth media service](https://android.googlesource.com/platform/packages/apps/Bluetooth/+/oreo-mr1-release/AndroidManifest.xml#314). The [base profile defaults](https://android.googlesource.com/platform/packages/apps/Bluetooth/+/oreo-mr1-release/res/values/config.xml#21) are manufacturer configurable.
- [Android automotive profiles](https://source.android.com/docs/automotive/ivi_connectivity) and [Apple Bluetooth profiles](https://support.apple.com/en-us/102842) separate music transport, remote controls and phonebook exchange. A vendor stereo may implement these outside the Android services.
- [A similar report on different hardware](https://github.com/IrvingGuerra/litedash/issues/68) describes a visible song and ignored keys. It does not establish compatibility with another controller. Quiet Drive sends no raw hardware commands.
