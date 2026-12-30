# Bluetooth link test · 2.5.1

[Parked test steps and both editions](https://github.com/vijayindalkar/quiet-drive/releases/tag/v2.5.1)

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

The optional signal experiment is based on a [different Topway implementation](https://github.com/lordnordic-debug/StradaOS/releases/tag/v2.47.0). It is off by default. The receiver accepts bounded display text only. Other apps may send misleading text. Quiet Drive does not trust this signal for identity or commands. The test does not read notifications or upload phone data. Use only the readings above if sharing results.

## Engineering references

- [Google's media controller test application](https://developer.android.com/media/optimize/mct) checks both active sessions and browser services.
- [Android 8 media buttons](https://developer.android.com/media/legacy/media-buttons) explains when Android discards keys.
- Android 8.1 declares an optional [Bluetooth media service](https://android.googlesource.com/platform/packages/apps/Bluetooth/+/oreo-mr1-release/AndroidManifest.xml#314). The [base profile defaults](https://android.googlesource.com/platform/packages/apps/Bluetooth/+/oreo-mr1-release/res/values/config.xml#21) are manufacturer configurable.
- [Android automotive profiles](https://source.android.com/docs/automotive/ivi_connectivity) and [Apple Bluetooth profiles](https://support.apple.com/en-us/102842) separate music transport, remote controls and phonebook exchange. A vendor stereo may implement these outside the Android services.
- [A similar report on different hardware](https://github.com/IrvingGuerra/litedash/issues/68) describes a visible song and ignored keys. It does not establish compatibility with another controller. Quiet Drive sends no raw hardware commands.
