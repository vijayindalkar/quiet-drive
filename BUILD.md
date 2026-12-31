# Building Quiet Drive 3.1 · optional test

Use the [3.1 source](https://github.com/vijayindalkar/quiet-drive/tree/v3.1) and the [toolchain below](#tools). Run these commands in the launcher folder. Neither build connects to a stereo.

```sh
./build.sh
./build.sh --static
(
    cd dist
    cat QuietDrive-3.1.apk.sha256 QuietDrive-3.1-Static.apk.sha256 > SHA256SUMS
    shasum -a 256 -c SHA256SUMS
)
```

The signed outputs are `dist/QuietDrive-3.1.apk` and `dist/QuietDrive-3.1-Static.apk`. Both use `in.quietdrive.home`, version code 23 and the same local signing key, so each replaces the other. Classes, generated source, package reports and the R8 name map (`mapping.txt`) go to `build/` for Animated and `build/static/` for Static. Only the chosen APK goes on the stereo. An APK built with your own signing key cannot update a copy signed by the project.

## Home animations

`Dashboard` draws the button. `DashboardView` owns the short timer, speed check and cancellation. `KaChow` draws the cars on the dashboard canvas using the existing WebP assets and small wheel crops. The race loads the supplied McQueen pose at half resolution and reuses the WagonR artwork. The mask, moving tongue and checkered stripe share the same track coordinates. The still frame uses the midpoint of the race. During a theme change, `ThemePass` briefly holds the outgoing poster alongside the new one. It derives the wheels once for each moving car, uses a bounded layer to soften the edge beside the song and releases both sets of wheels at the end. Each decoded 544 × 306 poster uses about 650 KiB at four bytes per pixel. `CarMotion` and `CarEyes` reuse the selected image and the same paints, paths and gradients for five expressions. The overlay uses no video files or additional permissions.

[RaceClip](src/in/quietdrive/home/RaceClip.java) validates a single audio-only selection from Android’s file picker, up to 1,500 ms and 256 KiB. [DashboardView](src/in/quietdrive/home/DashboardView.java) uses one SoundPool stream for the selected clip or the [bundled spoken line](res/raw/ka_chow.mp3). Dismissing the race releases the stream. No audio focus or playback command is requested.

Use `./preview.sh --still` for layout checks and `python3 qa/run.py` for Android simulations, including `KaChowTest`. The [interactive 2.6.10 simulation](https://vijayindalkar.github.io/quiet-drive/#2.6.10) is built separately with the [Pages tools](https://github.com/vijayindalkar/quiet-drive/tree/gh-pages/tools).

## Tools

The project uses Bash, Python 3.9 or later, [libwebp](https://developers.google.com/speed/webp/download) with `cwebp` on PATH, JDK 21, Android SDK Platform 35 and Android Build Tools 36.0.0. It compiles Java 8 sources for devices running Android 6.0 or later, with Android 15 as its target. There are no app dependencies to download at build time.

Install [Temurin JDK 21](https://adoptium.net/temurin/releases/?version=21) and [Android SDK Manager](https://developer.android.com/tools/sdkmanager). Point `JAVA_HOME` at the JDK and `ANDROID_HOME` at the SDK. Set `QD_JAVA_HOME` or `QD_SDK_ROOT` to override the local tool directories. Use SDK Manager to install the two required Android packages.

```sh
sdkmanager "platforms;android-35" "build-tools;36.0.0"
```

[Android Asset Packaging Tool](https://developer.android.com/tools/aapt2) links resources and the manifest. The JDK compiles the Java sources. The script runs `com.android.tools.r8.R8` from `build-tools/36.0.0/lib/d8.jar` to shrink and optimize DEX, keeping the manifest entry points `HomeActivity`, `MediaAccess` and `UpdateProvider`. Save each edition’s `mapping.txt` with its build records to interpret crash traces. [zipalign](https://developer.android.com/tools/zipalign) aligns the archive. [apksigner](https://developer.android.com/tools/apksigner) signs and verifies the final package. File alignment, signature and package metadata are checked before replacing an earlier output. These checks do not exercise physical Bluetooth, audio or camera hardware.

### Original Mac toolchain

The 2.4 release build used Eclipse Temurin 21.0.13.1+2 for macOS ARM64, Android Platform 35 revision 2 and Build Tools 36.0.0. The downloads were checked against the [Adoptium release](https://github.com/adoptium/temurin21-binaries/releases/tag/jdk-21.0.13.1%2B2) and [Google SDK repository](https://dl.google.com/android/repository/repository2-3.xml). For reference, the SHA-256 digests of the downloaded archives are below.

```text
48067f2b7c958ed104a9d8a5749be7d25220b0a356b4d2d1bcfaab3e16ad0b14  OpenJDK21U-jdk_aarch64_mac_hotspot_21.0.13.1_2.tar.gz
0988cacad01b38a18a47bac14a0695f246bc76c1b06c0eeb8eb0dc825ab0c8e0  platform-35_r02.zip
04e7f3a72044de4926fa038fa0e251a37bba1e1c3fb8beab6f8401bfd9eb4bf3  build-tools_r36_macosx.zip
```

## Preserving app updates

Keep a private encrypted backup of the **entire** `../.tools/quietdrive-signing/` directory. The folder and files are owner-only on creation and are excluded from the project’s Git records. Do not include them in public archives. The signing key and password file are both needed for future updates. A source-only copy generates a different identity on its first build unless you restore this folder or point `QD_SIGNING_DIR` at the backup first.

For each release increase `android:versionCode`, change `android:versionName`, keep `in.quietdrive.home` as the package and sign with the same key. Android uses the package and signing identity to decide whether it can update an installed copy. Signing is local and independent of the Car Home publisher.

### Publish a compatible release

For the optional 3.1 test, keep version code `23`, version name `3.1`, channel `test` and tag `v3.1`. Keep [2.6.10](https://github.com/vijayindalkar/quiet-drive/releases/tag/v2.6.10) as the latest stable release.

1. Verify both APKs with the project certificate and confirm the Animated and Static manifest values.
2. Attach `QuietDrive-3.1.apk`, `QuietDrive-3.1-Static.apk` and `SHA256SUMS` to the draft. Publish as a **prerelease**. Check that GitHub supplies an SHA-256 digest for each APK and that both downloaded files match the checksums.
3. Check the [updater](src/in/quietdrive/home/GitHubRelease.java) from 2.6.10 and 3.0. **Latest including tests** should offer 3.1 for the installed edition. A normal stable check should stay on the stable channel.

The updater accepts APKs up to 8 MiB. It limits single-release metadata to 256 KiB and the seven newest releases to 512 KiB combined. Reinstall reads the installed version’s tag and requires the same name, code, edition and signing certificate. Preserve published tags and their original APKs and checksums.

After the parked checks pass and the owner approves promotion, keep the original tag and APKs. The updater recognizes the promotion when the same version appears as stable on GitHub. Before marking it stable, upload identical copies named `QuietDrive.apk` and `QuietDrive-Static.apk` to keep [latest download links](https://docs.github.com/en/repositories/releasing-projects-on-github/linking-to-releases) working in old HTML previews. Verify both aliases against the published checksums. Clear the prerelease flag, mark the complete release as latest and check both downloads anonymously.

## Artwork and motion

Use the bundled assets. The build runs `cwebp` on `assets/drive.webp` and `assets/garage/*.webp`, staging one resized image per car. The race texture `assets/mcqueen.webp` keeps its 633 × 484 aspect ratio. The APK also includes 13 small landscapes from `assets/scenery/`, Manrope and licence notices. Home opens just the selected landscape. The larger illustrations in [artwork](artwork/README.md) stay outside the APK. Desktop overlay frames, previews and videos stay out.

[Dashboard](src/in/quietdrive/home/Dashboard.java) defines colors and geometry. [DashboardView](src/in/quietdrive/home/DashboardView.java) handles Home drawing and long titles. [DriveFrames](src/in/quietdrive/home/DriveFrames.java) caches the active car image. Animated draws details on Android Canvas with [CarMotion](src/in/quietdrive/home/CarMotion.java) and [CarEyes](src/in/quietdrive/home/CarEyes.java). Static substitutes [a disabled implementation](static/CarMotion.java) at compile time and skips car and ribbon motion, title scrolling, shuffle and automatic slides.

[ThemeRotation](src/in/quietdrive/home/ThemeRotation.java) chooses a different theme after 30 seconds or 5, 10 or 15 minutes of uptime in Animated. Existing installations with shuffle enabled and no saved interval keep the 15-minute period. Changing the interval discards the suspended timer. Home suspends the callback during interactions, while another screen is visible and while a configured speed reader lacks a fresh zero-speed reading. Resuming skips missed intervals. [ThemePicker](src/in/quietdrive/home/ThemePicker.java) uses four columns on a landscape stereo.

If you edit [the audio bar SVG](assets/audio.svg), run `python3 test/import_svg.py` before building to regenerate [AudioMotion.java](src/in/quietdrive/home/AudioMotion.java).

The WagonR theme keeps the key `wagon`. The Android app uses `Dashboard.INTERVAL` and the browser uses `repeatMs`. Both start a gesture every 5,000 ms by default or every 3,000 ms with the shorter setting on the seven original themes. Tapping a visible car advances the expression immediately and replaces the next deadline. A zero-width, zero-height gesture rectangle marks the other five as stills. Only the initial entrance waits 950 ms. The offline preview packs the same seven gesture sets using local eyes.js and motion.js.

## Verification and desktop previews

After `./build.sh`, run `python3 qa/run.py` once to fetch dependencies verified against [dependencies.lock](qa/dependencies.lock). Repeat with `python3 qa/run.py --offline`. The [Robolectric suite](qa/) uses Animated classes and resources on simulated Android 9. See [performance and verification](PERFORMANCE.md) for measured results and [speed checks](OBD.md) for hardware limits.

For the browser demo, use the JDK, Python and the libwebp command-line tools. The optional video export also needs `img2webp` and FFmpeg with libx264.

```sh
./preview.sh --still
python3 preview/pack.py
PLAYWRIGHT=/path/to/node_modules/playwright node test/Browser.cjs
PLAYWRIGHT=/path/to/node_modules/playwright node test/Scenes.cjs
```

[Preview.java](test/Preview.java) checks geometry and renders stills with `dwebp`. The packer embeds those layouts and desktop overlays in `dist/QuietDrive.html`. The two Node.js commands use Playwright and Chrome to test the interactive app and build the 24-screen comparison. Run `./preview.sh` without `--still` to also generate the seven silent clips in `dist/animations/` and the `dist/QuietDrive-Themes.mp4` reel. Desktop rendering can differ from Android’s native drawing.

To render the 10-second WagonR Sport MP4 and transparent WebP from the supplied preview layers, run `PLAYWRIGHT=/path/to/node_modules/playwright node wink/character.cjs`.

The artwork needed to build both editions and the browser demo is included in `assets/`. The optional original-art import scripts in `wink/` require source images that are not included.
