# Quiet Drive 2.5 design review

[Compare all 24 Home screens](docs/QuietDrive-Scenes.png) · [Open the offline preview](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.5/QuietDrive-2.5.html) · [Illustrations and sources](artwork/README.md)

## Updates in Settings

**Check for updates** shows the installed edition and version. Quiet Drive verifies a new download before it offers installation. **Reinstall** shows the installed version so the user can keep it even when a newer release exists. **GitHub releases** opens the full list, including test builds. The HTML demo provides download links for the selected edition.

## Bluetooth and themes

A flat list of saved pairings made it hard to identify the phone currently connected. **Connected now** leads with live devices. **Saved** shows the number of remembered pairings. If Android cannot identify a live connection, the screen points to the factory Bluetooth app.

The landscape gallery fits 12 themes in four columns and three rows. In Animated, **Shuffle themes** displays the current timer. The picker offers 30 seconds and 5, 10 or 15 minutes, with a separate Off button. It preserves light or dark mode and leaves the controls, player and speed reader in place. The default is off.

## What needed work

The old Light switch replaced the selected car with Pearl. That broke the central promise of a car theme. Now the stereo remembers the car and brightness separately. Try switching from dark Flash Red to light Flash Red, then select Pacific. Pacific should open in light mode. In the interactive preview the sun or moon button changes brightness directly. On Android, open **Themes** with the striped button.

The top navigation and five separate playback actions competed with the song. Following [Zeeshan Ahmed’s design walkthrough](https://www.youtube.com/watch?v=oQ2-wrnXVT4&t=4s), Home uses an eight-unit grid and four type sizes. The 48-unit headline shows the song, or speed when enabled. The 24-unit song line, 20-unit labels and 16-unit captions support that headline. The car and landscape share one edge-to-edge scene. A translucent bar groups the controls below it. Turning playback controls off removes the empty center section.

## Findings from the interactive preview

| Car | Dark mode | Light mode | Change |
| --- | --- | --- | --- |
| WagonR | The tall roof and tires left too little room above the controls. | The white roof faded into the pale sky. | Raised the car slightly, kept clearance above the bar and moved a mint glow behind the roofline. |
| Flash Red | The extra nose badge distracted from the smile. | Bright red text competed with the bodywork. | Restored the original unbadged F1 image. Used a deeper red for daylight controls and darker amber for the status. |
| Storm Blue | The rear tire disappeared into the blue floor. | A flat shadow left daylight beneath the rear wheel. | Added cool light behind the tire and angled the shadow along the wheelbase. |
| Dinoco | The front tire had a visibly flat cutoff. | The high rear axle looked suspended over the track. | Rounded the tire contact area and placed separate shadows under the near and far wheels. |
| Copper | The truck’s narrow stance tempted a larger crop, which would crowd the tow boom. | The orange controls blended into the sandy ground. | Kept the entire boom visible, grounded the three wheels and deepened the copper and green accents. |
| Pacific | The blue body and backdrop were close in color. | The rear wheel appeared to hover above the road. | Set the car against a violet tint and added a short rear contact shadow that follows the perspective of the car. |
| Pearl | The rear wing sat closer to the edge than Flash Red’s. | The selected tab had the weakest contrast in the first pass. | Shifted the car left, darkened the rust accent and retained the brighter Porto Corsa scene for daylight. |

## Five additional portraits

The five new portraits stay still in both editions. Each has its own landscape. The backgrounds stay faint so the song and controls read clearly. The table shows the selected tab’s text contrast against its fill in each mode.

| Theme | Color pairing | Dark | Light |
| --- | --- | ---: | ---: |
| Doc Hudson | Blue and amber | 6.53 | 7.10 |
| Luigi | Yellow and green | 9.14 | 5.53 |
| Ramone | Magenta and orange | 6.26 | 6.52 |
| Fillmore | Green and violet | 8.14 | 6.15 |
| Flo | Turquoise and pink | 8.54 | 6.53 |

## What the checks cover

The selected tab’s text-to-fill contrast ranges from 5.18 to 9.14 across the 24 palettes. The play icon’s contrast against its button is at least 6.12. [The comparison test](test/Scenes.cjs) calculates these ratios from palette values. Glare, display calibration and viewing angle still need a parked test on the stereo.

The [browser test](test/Browser.cjs) checks the selected image, both theme switches, saved state after reload, long titles, replay timing, shuffle deferral, saved and connected device views, update and reinstall links, missing speed and controls on and off. Browser music, contacts and speed are simulated. [Performance and device limits](PERFORMANCE.md) explain the remaining hardware checks.
