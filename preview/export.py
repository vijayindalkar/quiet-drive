"""Export ten-second WebP loops and four-second silent video samples from Preview.java's rendered PNGs."""
import json
import re
import subprocess
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
PREVIEW = ROOT / "build/preview"
DIST = ROOT / "dist"
CLIPS = DIST / "animations"
LOOP = 10000
LENGTH = 4000
LEAD = 950
FPS = 60


def ffmpeg(*args):
    subprocess.run(["ffmpeg", "-nostdin", "-loglevel", "error", "-y", *args], check=True)


def webp(frames, target, length=LENGTH):
    if sum(ms for ms, _ in frames) != length:
        raise ValueError(f"Wrong duration for {target.name}")
    args = ["img2webp", "-loop", "0", "-min_size", "-lossy", "-q", "94", "-m", "5"]
    for ms, frame in frames:
        args.extend(["-d", str(ms), frame])
    subprocess.run([*args, "-o", target], check=True)


def concat(manifest, frames):
    # Keep millisecond timestamps until FFmpeg samples the 60 Hz timeline.
    # The extra final poster marks the end of the closing hold.
    with manifest.open("w", encoding="utf-8") as file:
        file.write("ffconcat version 1.0\n")
        for ms, frame in frames:
            file.write(f"file '../{frame.name}'\noption framerate 1000\nduration {ms / 1000:.3f}\n")
        file.write(f"file '../{frames[-1][1].name}'\noption framerate 1000\n")


def export(theme, tmp):
    key, step = theme["id"], int(theme["step"])
    if not re.fullmatch(r"[A-Za-z0-9_-]+", key) or not 0 < step * 20 < LENGTH - LEAD:
        raise ValueError(f"Invalid theme or step for {key!r}")
    poster = PREVIEW / f"demo-{key}.png"
    # Preview.java already includes the return trip for mirrored animations.
    frames = [(LEAD, poster)]
    frames.extend((step, PREVIEW / f"demo-{key}-{i:03}.png") for i in range(20))
    frames.append((LENGTH - LEAD - 20 * step, poster))
    manifest = tmp / f"{key}.ffconcat"
    concat(manifest, frames)
    loop = frames[:-1] + [(LOOP - LEAD - 20 * step, poster)]
    webp(loop, CLIPS / f"{key}.webp", LOOP)
    clip = CLIPS / f"{key}.mp4"
    ffmpeg("-f", "concat", "-safe", "0", "-i", manifest,
           "-vf", f"fps={FPS},scale=1280:720:out_color_matrix=bt709,format=yuv420p",
           "-frames:v", str(FPS * LENGTH // 1000), "-an",
           "-c:v", "libx264", "-preset", "medium", "-crf", "14",
           "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709",
           "-movflags", "+faststart", clip)
    return clip


def montage(clips, tmp):
    # A 2×2 sample for inline playback. The full MP4 below includes every theme.
    inputs, tiles = [], []
    for i, clip in enumerate(clips[:4]):
        inputs += ["-f", "concat", "-safe", "0", "-i", tmp / f"{clip.stem}.ffconcat"]
        tiles.append(f"[{i}:v]fps=25,scale=640:360:flags=lanczos[t{i}]")
    tiles.append("[t0][t1][t2][t3]xstack=inputs=4:layout=0_0|640_0|0_360|640_360")
    ffmpeg(*inputs, "-filter_complex", ";".join(tiles), "-an",
           "-frames:v", str(LENGTH // 40), "-start_number", "0", tmp / "tile-%03d.png")
    frames = [(40, tmp / f"tile-{index:03}.png") for index in range(LENGTH // 40)]
    webp(frames, DIST / "QuietDrive-Themes.webp")


def main():
    themes = json.loads((PREVIEW / "themes.json").read_text(encoding="utf-8"))
    CLIPS.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=PREVIEW, prefix="export-") as scratch:
        tmp = Path(scratch)
        clips = [export(theme, tmp) for theme in themes if not theme["light"] and theme["rect"][2]]
        if not clips:
            raise ValueError("No animated dark themes to export")
        playlist = tmp / "themes.ffconcat"
        playlist.write_text("ffconcat version 1.0\n" + "".join(
            f"file '../../../dist/animations/{clip.name}'\n" for clip in clips), encoding="utf-8")
        ffmpeg("-f", "concat", "-safe", "0", "-i", playlist, "-an",
               "-c:v", "copy", "-movflags", "+faststart", DIST / "QuietDrive-Themes.mp4")
        if len(clips) >= 4:
            montage(clips, tmp)


if __name__ == "__main__":
    main()
