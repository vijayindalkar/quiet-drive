#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
jdk="../.tools/toolchains/temurin-21/Contents/Home"
if [[ ! -x "$jdk/bin/javac" ]]; then jdk="${JAVA_HOME:-}"; fi
jdk="${QD_JAVA_HOME:-$jdk}"
mkdir -p dist build/preview dist/animations
for backdrop in assets/scenery/*.webp; do
  dwebp -quiet "$backdrop" -o "build/preview/land-$(basename "$backdrop" .webp).png"
done
for key in wagon flash storm king tow coast pearl doc luigi ramone fillmore flo; do
  asset="assets/garage/$key"
  still="$asset.webp"
  if [[ "$key" == pearl ]]; then asset="assets/wink"; still="assets/drive.webp"; fi
  dwebp -quiet "$still" -o build/preview/"$key".png
  # Still portraits don't need any overlay frames.
  if [[ ! -d "$asset" ]]; then continue; fi
  for file in "$asset"/*.webp; do
    dwebp -quiet "$file" -o "build/preview/$key-$(basename "$file" .webp).png"
  done
done
"$jdk/bin/javac" -Xlint:-options --release 8 -encoding UTF-8 -d build/preview src/in/quietdrive/home/{Dashboard,Shortcuts,AudioMotion}.java test/Preview.java
preview_java() {
  "$jdk/bin/java" -Djava.awt.headless=true -ea -cp build/preview in.quietdrive.home.Preview "$@"
}
preview_java --still
if [[ "${1:-}" != "--still" ]]; then
  python3 preview/export.py
  for theme in wagon day; do
    suffix=""
    if [[ "$theme" == day ]]; then suffix="-Light"; fi
    preview_java --movie "$theme" | ffmpeg -nostdin -hide_banner -loglevel error -y \
      -f rawvideo -pixel_format bgr24 -video_size 1280x720 -framerate 25 -i pipe:0 \
      -vf "scale=out_color_matrix=bt709" -c:v libx264 -preset medium \
      -crf 14 -pix_fmt yuv420p -colorspace bt709 -color_primaries bt709 -color_trc bt709 \
      -movflags +faststart -an "dist/QuietDrive-motion${suffix}.mp4"
  done
fi
