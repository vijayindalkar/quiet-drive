"""Build the eight self-contained previews from hash-verified public release assets.

Usage from this directory
    python3 build.py --releases /path/to/releases
    python3 build.py --fetch
Serve the repository from the root or any subdirectory. No backend or npm packages required.
"""
import argparse
import base64
import hashlib
import json
from pathlib import Path
import re
from urllib.request import urlopen

ROOT = Path(__file__).resolve().parent
OUT = ROOT.parent / 'previews'
REPO = 'https://github.com/vijayindalkar/quiet-drive'
DIGESTS = {
    '2.1': '99e206219cb9bb18067939044646619edab38cc3906001ab7b1f6d5ba10c21d2',
    '2.2': '91eee454038c6024b940480988790f77b569c9d1e5539bd5839e32e5e81c0781',
    '2.3': 'c3c31c1a4194735d68e88addb2c70a9910e340e549c7c96173eff6c921218b3c',
    '2.4': 'e3e66599f3bde9ca88119bda8648caf78076c87f2f3bc666eca6c7e1dd434f10',
    '2.5': 'e0c7745b1b2f61a83e12eea239b0615bd3b4b9c0103fc22646e424ac92a15b38',
    '2.6': 'bcd183fe93a635dbdfaa8575d57be58b79e9e686c40b3e6146ee902c4ef91008',
}


def patch(html, before, after):
    if html.count(before) != 1:
        raise ValueError('Unexpected source near ' + before[:55])
    return html.replace(before, after)


def race_posters(html):
    """Copy the two WebP files byte-for-byte from the 2.6 preview."""
    themes, _ = json.JSONDecoder().raw_decode(html.partition('<script>const THEMES=')[2])
    for key in ('flash', 'wagon'):
        source = next(t['poster'] for t in themes if t['id'] == key)
        encoded = source.partition('data:image/webp;base64,')[2]
        if not encoded:
            raise ValueError(f'Unexpected {key} poster')
        (ROOT.parent / f'{key}.webp').write_bytes(base64.b64decode(encoded, validate=True))


def simulation(html):
    """Keep the 2.6 layout, theme assets and renderer. Add only the new demo paths."""
    changes = [
        ('Quiet Drive · Interactive preview', 'Quiet Drive 2.6.3 · Bluetooth simulation'),
        ('id="version">2.6<', 'id="version">2.6.3<'),
        ('Simulated data <span>', 'Simulation <span>'),
        ('function player() {', 'function androidPlayer() {'),
        ('function doAction(key) {', 'function doAction(key) {\n  if (factoryAction(key)) return;'),
        ('function transport(action) {', 'function transport(action) {\n  if (factory.linked) return sendFactory(action);'),
        ('const known=state.session && !state.private;', 'const known=state.session && !state.private && !factory.linked && !factory.only;'),
        ("known?song:'Bluetooth'", "known?song:factory.title?song:'Bluetooth'"),
        ("known?artist:'Use the stereo music tab'", "known?artist:factory.title?artist:factory.linked?'Factory controls':'Use the stereo music tab'"),
        ("if (document.hidden || !state.playing || state.private) return;",
         "if (document.hidden || !state.playing || (state.private && !factory.linked)) return;"),
        ("state.track = (state.track+1)%tracks.length;", "clearReport();\n    state.track = (state.track+1)%tracks.length;"),
        ("link('system','System settings')", "link('theme-check','Theme check')+link('system','System settings')"),
        ("if (intro && mayMove()", "if (intro && !factory.only && mayMove()"),
        ("function home() {", "function home() {\n  const controls=preferences['Playback controls'] && !factory.only;"),
        ("preferences['Playback controls']?theme.dock", "controls?theme.dock"),
        ("(preferences['Playback controls'] ?", "(controls ?"),
        ("function updateMotion() {", (ROOT / 'factory.js').read_text(encoding='utf-8') + '\nfunction updateMotion() {'),
    ]
    for before, after in changes:
        html = patch(html, before, after)
    return protect_script(html)


def protect_script(html):
    # Protect the simulated player with the same policy as the original.
    script = html.split('<script>')[1].split('</script>')[0]
    digest = base64.b64encode(hashlib.sha256(script.encode()).digest()).decode()
    old = re.search("script-src 'sha256-([^']+)'", html).group(1)
    return patch(html, "script-src 'sha256-" + old + "'", "script-src 'sha256-" + digest + "'")


def home_preview(html):
    """Extend only the 2.6.4 dashboard. Embed wheel code and reuse its own car cutouts."""
    def read(name):
        return (ROOT.parent / name).read_text(encoding='utf-8')

    html = patch(html, 'Quiet Drive 2.6.3 · Bluetooth simulation', 'Quiet Drive 2.6.4 · Ka-Chow! simulation')
    html = patch(html, 'id="version">2.6.3<', 'id="version">2.6.4<')
    html = patch(html, '</style>', read('home.css') + '\n</style>')
    html = patch(html, 'function home() {', read('home.js') + '\nfunction home() {')
    html = patch(html, "still('Ribbon')+gauge()) + nav +\n    (preferences[wifiLabel]?hot('wifi'):'') +",
                 "still('Ribbon')+gauge()) + homeHeader() +")
    html = patch(html, '  cancel();\n  stopMotion();',
                 "  document.dispatchEvent(new Event('dashboard-change'));\n  cancel();\n  stopMotion();")
    html = patch(html, '</script>', '\n' + read('sprint.js') + '\n</script>')
    return protect_script(html)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument('--fetch', action='store_true', help='Download the public release previews')
    mode.add_argument('--releases', type=Path, help='Use an archive with vX.Y/QuietDrive-X.Y.html folders')
    args = parser.parse_args()
    OUT.mkdir(parents=True, exist_ok=True)
    for version, sha in DIGESTS.items():
        file = f'QuietDrive-{version}.html'
        asset = f'v{version}/{file}'
        target = OUT / f'{version}.html'
        if args.fetch:
            with urlopen(f'{REPO}/releases/download/{asset}', timeout=60) as response:
                data = response.read(8 * 1024 * 1024)
        else:
            data = ((args.releases / asset) if args.releases else target).read_bytes()
        if hashlib.sha256(data).hexdigest() != sha:
            raise ValueError(f'{asset} differs from the public release')
        if version == '2.6':
            race_posters(data.decode())
            bluetooth = simulation(data.decode())
            (OUT / '2.6.3.html').write_bytes(bluetooth.encode())
            (OUT / '2.6.4.html').write_bytes(home_preview(bluetooth).encode())
        if not target.is_file() or target.read_bytes() != data:
            target.write_bytes(data)
    print('Verified six releases and generated the 2.6.3 Bluetooth and 2.6.4 Home simulations.')


if __name__ == '__main__':
    main()
