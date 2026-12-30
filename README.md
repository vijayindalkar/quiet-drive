# Quiet Drive dashboard archive

[Open the interactive archive](https://vijayindalkar.github.io/quiet-drive/) or [open stable 2.6](https://vijayindalkar.github.io/quiet-drive/#2.6). Select a release to change the preview, APK links and release notes. On a small screen, use the version picker above the dashboard.

The archive loads one dashboard at a time. Versions 2.1 through 2.6 use the original browser previews byte for byte. The sandbox keeps each dashboard’s temporary settings separate. Four additional test releases have links in **Other test builds** because they shipped without an interactive preview.

The 2.6.3, 2.6.4 and 2.6.5 test simulations use the 2.6 renderer and a local model of compatible factory controls. Open **Audio player → Link Bluetooth → Use Bluetooth**. Try **Stereo Bluetooth → Return to Quiet Drive**, then **Request title → Request once**. The sample title expires after 30 seconds. The page cannot connect to phones, validate an installation, play audio or make calls.

## Flash Red

The [2.6.5 test dashboard](https://vijayindalkar.github.io/quiet-drive/#2.6.5) opens on Flash Red. A standalone preview with a saved theme keeps that selection. Choose **Flash Red** or **WagonR** to see the wheels turn as the car rolls into place. **Replay** repeats the entrance for either car. Automatic shuffle and palette changes skip the entrance.

Tap the red circle with the yellow lightning bolt on Home to race Flash Red and WagonR in any theme. Tap again or press Escape to cancel. The button is labelled **Ka-Chow!** in [2.6.4](https://vijayindalkar.github.io/quiet-drive/#2.6.4). Earlier previews keep the race button outside the dashboard. The archive loads the two car images from the 2.6 release on demand.

With the speed display enabled, a zero reading is required. Still mode and reduced motion skip the entrance and show a brief picture in place of the race.

## Maintenance

GitHub Pages serves the root of this branch directly. Use `python3 -m http.server 8080 --bind 127.0.0.1` for a local preview. No server-side application or analytics are needed.

Run `python3 tools/build.py` to verify the six archived previews and rebuild all three simulated previews and two race images. To recover the inputs from public releases, use `python3 tools/build.py --fetch`. The builder verifies the recorded hashes before use. The 2.6.4 Home files and wheel renderer remain frozen. The builder adds `tools/arrival.js` and `tools/arrival.css` to the new standalone HTML, reusing its two cutouts and wheel geometry.

With Node, Playwright and Chrome installed, run `node tools/test.cjs`. This serves an isolated copy under the project URL path and checks the controls, sizes, version history, downloads, factory simulation and race.
