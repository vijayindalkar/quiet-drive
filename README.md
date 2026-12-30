# Quiet Drive dashboard archive

[Open the interactive archive](https://vijayindalkar.github.io/quiet-drive/) or [open stable 2.6](https://vijayindalkar.github.io/quiet-drive/#2.6). Select a release to change the preview, APK links and release notes. On a small screen, use the version picker above the dashboard.

The archive loads one dashboard at a time. Versions 2.1 through 2.6 use the original browser previews byte for byte. The sandbox keeps each dashboard’s temporary settings separate. Four additional test releases have links in **Other test builds** because they shipped without an interactive preview.

The default 2.6.3 test simulation uses the 2.6 renderer and a local model of compatible factory controls. Open **Audio player → Link Bluetooth → Use Bluetooth**. Try **Stereo Bluetooth → Return to Quiet Drive**, then **Request title → Request once**. The sample title expires after 30 seconds. The page cannot connect to phones, validate an installation, play audio or make calls.

Tap the amber bolt for a single race between Flash Red and WagonR. The page loads the two car images from the 2.6 release on demand. Press Escape or tap the bolt again to cancel. With reduced motion enabled, a still appears briefly instead. This is a website feature and does not change the APKs.

## Maintenance

GitHub Pages serves the root of this branch directly. Use `python3 -m http.server 8080 --bind 127.0.0.1` for a local preview. No server-side application or analytics are needed.

Run `python3 tools/build.py` to verify the six archived previews and rebuild the simulated one and two race images. To recover the inputs from public releases, use `python3 tools/build.py --fetch`. The builder verifies the recorded hashes before use.

With Node, Playwright and Chrome installed, run `node tools/test.cjs`. This serves an isolated copy under the project URL path and checks the controls, sizes, version history, downloads, factory simulation and race.
