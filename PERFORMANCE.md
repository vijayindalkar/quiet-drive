# Quiet Drive 2.1 on Android 9

For the T3 p1, try **Animated** first if you want the WagonR wink. **Static** is the smallest install and has no animated car, moving ribbon, automatic tab switch or scrolling text. The difference in measured RAM was small. Switching editions uses an ordinary app update and retains the selected theme.

## Measured builds

| Signed build | APK bytes | Seven pictures | Compressed code | Cached car pixels¹ |
| --- | ---: | ---: | ---: | ---: |
| [Animated](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.1/QuietDrive-2.1.apk) | 185,555 | 100,888 B | 52,426 B | 0.64 MiB |
| [Static](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.1/QuietDrive-2.1-Static.apk) | 169,171 | 90,926 B | 45,190 B | 0.56 MiB |

¹ One decoded 32-bit WebP at 544 × 306 or 512 × 288. This estimate excludes drawing buffers and other allocations. The older local Quiet Drive 2.0 APK was 272,674 bytes. The two new files fit under the 203,000-byte size target. APK size measures the installer. Android also allocates storage for compiled code and settings.

| Process RAM, MiB PSS | Animated | Static |
| --- | ---: | ---: |
| First settled Home after launch | 20.8 | 20.0 |
| Playing a simulated track on a separate launch | 20.3 | 19.6 |
| Long title during playback | 20.6 | 19.9 |
| Switching through Home, seven cars, gallery and controls, highest observed | 26.9 | 25.3 |
| End of that run, back on Home | 25.0 | 24.5 |

The emulator used Android 9 (API 28), ARM64, 1024 × 600, 160 dpi and software graphics. It raised the requested 1,024 MiB to 1,536 MiB. Android reported 1,458,800 KiB of total usable RAM. Take these numbers as a comparison on one virtual device. The 1 GB head unit's graphics driver, vendor Bluetooth service, radio, camera and memory pressure may change the result. The emulator reported zero graphics PSS separately. Sampled maxima can miss short spikes. This test did not measure battery draw, long-term memory growth or vehicle startup times.

[Android dumpsys](https://developer.android.com/tools/dumpsys#meminfo) reports proportional set size (PSS), which includes private memory and the app’s share of shared pages. We read the app summary total from `adb shell dumpsys meminfo in.quietdrive.home` and divided the KiB figure by 1,024. Each edition had 28 samples in the navigation run plus two in a separate media test. [Raw sample totals](qa/memory-2.1.csv) include the same time windows for the still edition. **Settings → Setup & checks → Refresh** samples the running process on your unit while that page is open. It will differ from a Home measurement.

## How the size stays low

- [Google's app size guide](https://developer.android.com/topic/performance/reduce-apk-size) recommends WebP and compact vector graphics. Only seven resized WebP pictures enter the app. Desktop masters total 466,176 bytes. Android draws the icons, playback and speed widgets with native paths.
- [Android bitmap sizing](https://developer.android.com/topic/performance/graphics/load-bitmap) guided the car size. Home holds one selected picture. The gallery decodes half-size thumbnails on a worker and releases the references on exit. Android controls when the memory is reclaimed.
- [R8 optimization](https://developer.android.com/topic/performance/app-optimization/enable-app-optimization) removes unused Java code from the release, including unreachable motion paths in Static. Both builds keep the same app ID and native entry points.
- Each motion uses the visible car, paths and small local effects. There is no video player, WebView, motion frame cache or downloaded animation library. The short gesture starts after 950 ms and repeats every 18 seconds while eligible. Pausing stops it. With speed configured, only a fresh stationary reading allows the gesture. No speed reader means the app cannot tell whether the car is moving. Turn motion off if distracting.
- The browser demo, MP4s, source ZIP and desktop WebP previews are separate. Copy only one APK to the stereo. The downloadable clips condense the wait to four seconds so the gesture is easy to review.

## Verification

Both signed packages passed Android signature and alignment checks. Each replaced the other on the isolated emulator. In seven pairs of Home screenshots per edition, the animated samples changed and the static samples stayed identical. Two separate WagonR winks sampled 18 seconds apart matched, as did the two resting frames. Switching to light mode and back restored the selected dark theme. [Theme gallery](docs/QuietDrive-Gallery.png) · [Wink on Android](docs/QuietDrive-WagonR.png).

A temporary, silent Android media app published sample metadata and omitted the Next transport action. On both signed builds, Next reached that session as one key press and release. Pause and Previous also worked. The long title moved in Animated and truncated in Static. [Android media test](docs/QuietDrive-OnAndroid.png) · [Setup status](docs/QuietDrive-Checks.png). No actual iPhone, Spotify, call records or adapter were connected.

The build passed 63 Robolectric tests and 50,578 layout combinations. The offline browser test covers seven dark themes, light mode, motion, reduced motion, speed simulation, private Bluetooth mode, calls UI and navigation. See [build instructions](BUILD.md) and the [parked trial](SETUP.md) before changing the default launcher.

