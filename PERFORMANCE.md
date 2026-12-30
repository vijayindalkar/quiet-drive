# Quiet Drive 2.4 performance and verification

For the T3 p1, choose **Animated** for the WagonR wink or **Static** for the smallest install. Static keeps the car, ribbon and text still and never switches tabs automatically. Switching editions uses an ordinary app update and retains the selected theme.

| Version 2.4 | Signed APK bytes | Home motion |
| --- | ---: | --- |
| [Animated](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.4/QuietDrive-2.4.apk) | 206,598 | 10 seconds between gesture starts |
| [Static](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.4/QuietDrive-2.4-Static.apk) | 198,406 | None |

APK size measures the installer. Android allocates additional storage for compiled code and settings. The memory figures and Android screenshots below come from **2.1**. We still need to measure 2.4 on the 1 GB stereo.

## Version 2.4 checks

Both APKs passed signature, alignment and asset checks. The Android 9 simulation passed 79 tests, including release selection, rejected downloads, signing identity, permission and installer flows, theme selection in both modes, scenery fallback, gesture timing and speed rules. Desktop rendering passed 50,578 layout and shortcut checks. The offline browser test checked edition-specific update links, both editions, 14 appearances, layout, mode persistence, replay timing, hidden-tab pause, reduced motion and Bluetooth simulation. The public source reproduced the demo and the unsigned package contents of both editions.

Both APKs grew by 8,192 bytes compared with 2.3. The app uses a temporary worker for user-requested checks and streams the APK through an 8 KiB buffer. There is no recurring job. Tests exercise Android metadata parsing and simulated certificate matching. The Android build tools verify the actual signatures separately. Test the full Android installation flow on a parked stereo.

## How 2.4 keeps the size low

- [Google’s app size guide](https://developer.android.com/topic/performance/reduce-apk-size) recommends WebP and compact vector graphics. The app bundles seven car pictures and eight 160 × 90 landscapes. Android draws the icons, playback and speed widgets with native paths.
- [Android bitmap sizing](https://developer.android.com/topic/performance/graphics/load-bitmap) guided the car size. Home holds the selected car and one landscape. The eight landscapes total 13,868 bytes on disk. A decoded landscape needs about 28 KiB in RGB565 or 56 KiB in 32-bit color for pixels alone. The glass tray uses translucent fills and strokes. The ambient lights reuse radial gradients. The gallery decodes half-size thumbnails on a worker and releases the references on exit. Android controls when the memory is reclaimed.
- [R8 optimization](https://developer.android.com/topic/performance/app-optimization/enable-app-optimization) removes unused Java code from the release, including unreachable motion paths in Static. Both builds keep the same app ID and native entry points.
- Animated draws the gesture on the visible car. There is no video player, WebView, motion frame cache or downloaded animation library. The first gesture starts after 950 ms and repeats every 10 seconds while eligible. Pausing stops it. With speed configured, only a fresh stationary reading allows the gesture. Without a reader the app cannot tell whether the car is moving. Turn motion off if distracting.
- The desktop demo and clips stay outside the APK. Both standalone WagonR Sport files and each theme’s animated WebP use 10-second cycles. The dashboard MP4 samples run four seconds each.

## Historical Android 9 measurements for 2.1

| Signed build | APK bytes | Seven pictures | Compressed code | Cached car pixels¹ |
| --- | ---: | ---: | ---: | ---: |
| [Animated 2.1](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.1/QuietDrive-2.1.apk) | 185,555 | 100,888 B | 52,426 B | 0.64 MiB |
| [Static 2.1](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.1/QuietDrive-2.1-Static.apk) | 169,171 | 90,926 B | 45,190 B | 0.56 MiB |

¹ One decoded 32-bit WebP at 544 × 306 or 512 × 288. This estimate excludes drawing buffers and other allocations. The older local Quiet Drive 2.0 APK was 272,674 bytes. The two 2.1 files fit under the owner’s approximate 203,000-byte target. Their desktop master images totaled 466,176 bytes.

| Process RAM, MiB PSS | Animated | Static |
| --- | ---: | ---: |
| First settled Home after launch | 20.8 | 20.0 |
| Playing a simulated track on a separate launch | 20.3 | 19.6 |
| Long title during playback | 20.6 | 19.9 |
| Switching through Home, seven cars, gallery and controls, highest observed | 26.9 | 25.3 |
| End of that run, back on Home | 25.0 | 24.5 |

The emulator used Android 9 (API 28), ARM64, 1024 × 600, 160 dpi and software graphics. It raised the requested 1,024 MiB to 1,536 MiB. Android reported 1,458,800 KiB of total usable RAM. Take these numbers as a comparison on one virtual device. The 1 GB head unit's graphics driver, vendor Bluetooth service, radio, camera and memory pressure may change the result. The emulator reported zero graphics PSS separately. Sampled maxima can miss short spikes. This test did not measure battery draw, long-term memory growth or vehicle startup times.

[Android dumpsys](https://developer.android.com/tools/dumpsys#meminfo) reports proportional set size (PSS), which includes private memory and the app’s share of shared pages. We read the app summary total from `adb shell dumpsys meminfo in.quietdrive.home` and divided the KiB figure by 1,024. Each edition had 28 samples in the navigation run plus two in a separate media test. [Raw sample totals](qa/memory-2.1.csv) include the same time windows for the still edition. **Settings → Setup & checks → Refresh** samples the running process on your unit while that page is open. It will differ from a Home measurement.

## Historical verification for 2.1

Both signed 2.1 packages passed Android signature and alignment checks. Each replaced the other on the isolated emulator. In seven pairs of Home screenshots per edition, the animated samples changed and the static samples stayed identical. Two separate WagonR winks sampled 18 seconds apart matched, as did the two resting frames. Switching to light mode and back restored the selected dark theme. [Theme gallery](https://github.com/vijayindalkar/quiet-drive/blob/v2.1/docs/QuietDrive-Gallery.png) · [Wink on Android](https://github.com/vijayindalkar/quiet-drive/blob/v2.1/docs/QuietDrive-WagonR.png).

A temporary, silent Android media app published sample metadata and omitted the Next transport action. On both signed builds, Next reached that session as one key press and release. Pause and Previous also worked. The long title moved in Animated and truncated in Static. [Android media test](https://github.com/vijayindalkar/quiet-drive/blob/v2.1/docs/QuietDrive-OnAndroid.png) · [Setup status](https://github.com/vijayindalkar/quiet-drive/blob/v2.1/docs/QuietDrive-Checks.png). No actual iPhone, Spotify, call records or adapter were connected.

The build passed 63 Robolectric tests and 50,578 layout combinations. The offline browser test covers seven dark themes, light mode, motion, reduced motion, speed simulation, private Bluetooth mode, calls UI and navigation. See [build instructions](BUILD.md) and the [parked trial](SETUP.md) before changing the default launcher.
