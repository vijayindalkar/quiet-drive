"""Build the offline interactive preview from Preview.java output and WebP overlays."""
from pathlib import Path
from concurrent.futures import ThreadPoolExecutor
from xml.etree import ElementTree
import hashlib, base64, json, subprocess, re

here=Path(__file__).resolve().parent
root=here.parent
assets=root/'assets'
out=root/'dist'
plates=root/'build'/'preview'
def encode(data):
    return base64.b64encode(data).decode('ascii')
def url(blob,mime='image/webp'):
    return 'data:'+mime+';base64,'+encode(blob)

# Preserve sharp edges on the navigation rows. Ship just the active overlay
# regions for motion, never the full-frame MP4s or repeated dashboard shots.
def compress(path,*opts):
    return url(subprocess.check_output(['cwebp','-quiet','-m','3',*opts,str(path),'-o','-']))

def artwork(path):
    return compress(path,'-q','83','-alpha_q','80')

def package(t):
    key=t['key']
    if not re.fullmatch('[a-z]+',key) or t['id']!=key+('-light' if t['light'] else ''):
        raise ValueError('Unknown theme key')
    for variant in ('plate','Player','Bluetooth','Ribbon'):
        path=plates/(variant+'-'+t['id']+'.png')
        opts=['-lossless'] if variant in ('Player','Bluetooth') else ['-sharp_yuv','-q','90' if variant=='plate' else '74']
        t[variant]=compress(path,*opts)
    for variant in ('dock','shortcuts'):
        t[variant]=compress(plates/(variant+'-'+t['id']+'.png'),'-lossless')
    if not t['light']:
        still=assets/('drive.webp' if key=='pearl' else 'garage/'+key+'.webp')
        patches=assets/('wink' if key=='pearl' else 'garage/'+key)
        t['poster']=artwork(still)
        if t['rect'][2]:
            t['frames']=[artwork(patches/f'{idx:03}.webp') for idx in range(10 if t['mirror'] else 20)]
    return t

html=(here/'index.html').read_text()
js=(here/'preview.js').read_text()
css=(here/'preview.css').read_text().replace('../assets/Manrope.ttf',url((assets/'Manrope.ttf').read_bytes(),'font/ttf'))
themes=json.loads((plates/'themes.json').read_text())
with ThreadPoolExecutor(max_workers=4) as pool:
    themes=list(pool.map(package,themes))
manifest=ElementTree.parse(root/'AndroidManifest.xml').getroot()
version=manifest.get('{http://schemas.android.com/apk/res/android}versionName')
html=html.replace('id="version"></small>',f'id="version">{version}</small>')
js='const LAYOUT='+(plates/'layout.json').read_text()+';\n'+js
js='const THEMES='+json.dumps(themes,separators=(',',':'))+';\n'+js
script_hash=encode(hashlib.sha256(js.encode()).digest())
csp="default-src 'none'; img-src data:; script-src 'sha256-"+script_hash+"'; font-src data:; style-src 'unsafe-inline'; base-uri 'none'; form-action 'none'"
start=html.index("default-src")
end=html.index('"',start)
html=html[:start]+csp+html[end:]
html=html.replace('<link rel="stylesheet" href="preview.css">','<style>'+css+'</style>')
html=html.replace('<script src="preview.js" defer></script>','')
html=html.replace('</body>','<script>'+js+'</script>\n</body>')
notices='\n'.join((assets/name).read_text() for name in ('Manrope-OFL.txt','SVG-Loaders-LICENSE.txt'))
html=html.replace('</html>','<!-- '+notices.replace('--','—')+' -->\n</html>')
out.mkdir(exist_ok=True)
(out/'QuietDrive.html').write_text(html)
print(f"{len(themes)} appearances, {len(html.encode()):,} bytes, offline interactive demo")
