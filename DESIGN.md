# Quiet Drive 2.4 design review

[Compare all 14 Home screens](docs/QuietDrive-Scenes.png) · [Open the offline preview](https://github.com/vijayindalkar/quiet-drive/releases/download/v2.4/QuietDrive-2.4.html) · [Illustrations and sources](artwork/README.md)

## Updates in Settings

The GitHub action lives near the top of Settings. Version, edition and progress are visible during a check. Installation requires another tap after verification. Home stays unchanged. The HTML demo offers an explicit link for the selected edition and labels the update check as an Android feature.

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

## What the checks cover

The selected tab’s text-to-fill contrast ranges from 5.18 to 8.32 across the 14 palettes. The play icon’s contrast against its button is at least 6.12. [The comparison test](test/Scenes.cjs) calculates these ratios from palette values. Glare, display calibration and viewing angle still need a parked test on the stereo.

The [browser test](test/Browser.cjs) checks the selected image, both theme switches, saved state after reload, long titles, replay timing, missing speed and controls on and off. Browser music, contacts and speed are simulated. [Performance and device limits](PERFORMANCE.md) explain the remaining hardware checks.
