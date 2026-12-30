"""Build the fourteen self-contained previews from verified assets.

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


def arrival_preview(html):
    """Add explicit Home entrances and the Flash Red bolt to 2.6.5 alone."""
    html = patch(html, 'Quiet Drive 2.6.4 · Ka-Chow! simulation', 'Quiet Drive 2.6.5 · Flash Red simulation')
    html = patch(html, 'id="version">2.6.4<', 'id="version">2.6.5<')
    html = patch(html, 'let theme = themes[0];', "let theme = byId('flash');")
    html = patch(html, """title="Ka-Chow!"><span>'+bolt+'Ka-Chow!</span>""",
                 """aria-label="Race Flash Red and WagonR" title="Race Flash Red and WagonR"><i>'+bolt+'</i>""")
    # Archive frames intentionally use session-only state. Avoid covering playback controls there.
    message = "toast('Theme changed for this visit only')"
    html = patch(html, message, "if(window===window.top)" + message)
    # The launcher's inline bolt is also the one in the archive toolbar.
    site = (ROOT.parent / 'index.html').read_text(encoding='utf-8')
    button = site.split('<button id="race"', 1)[1].split('</button>', 1)[0]
    glyph = button[button.index('<svg'):].strip()
    bolt = re.search(r"  const bolt='[^']*';", html).group()
    html = patch(html, bolt, '  const bolt=' + json.dumps(glyph) + ';')
    old_control = html[html.index('#race{left:735px'):html.index('#sprint{position:absolute')]
    html = patch(html, old_control, (ROOT / 'arrival.css').read_text(encoding='utf-8'))
    # Leave the existing animation schedule alone on automatic changes and mode switches.
    signal = "document.dispatchEvent(new Event('drive-in'));"
    html = patch(html, "case 'replay': render('home',true);", "case 'replay': render('home',true); " + signal)
    choose = "selectTheme(variant(key.slice(7),theme.light));"
    html = patch(html, choose, choose + ' ' + signal)
    html = patch(html, "  const patch=$('.patch');\n  if (!patch",
                 "  armGesture();\n}\nfunction armGesture() {\n  const patch=$('.patch');\n  if (!patch")
    anchor = "  function stop() {\n    if(!current)return;"
    html = patch(html, anchor, (ROOT / 'arrival.js').read_text(encoding='utf-8') + '\n' + anchor)
    return protect_script(html)



def relay_preview(html):
    """Use one selection path for the garage, swatches, replay and shuffle."""
    def read(name):
        return (ROOT / name).read_text(encoding='utf-8')

    html = patch(html, 'Quiet Drive 2.6.5 · Flash Red simulation', 'Quiet Drive 2.6.6 · Theme relay simulation')
    html = patch(html, 'id="version">2.6.5<', 'id="version">2.6.6<')
    # The new renderer uses one poster per theme. Retire the old eye
    # sprites instead of shipping a second, unused animation pack.
    prefix, marker, body = html.partition('<script>const THEMES=')
    themes, end = json.JSONDecoder().raw_decode(body)
    supplied = {'flash', 'wagon', 'pearl', 'storm', 'coast', 'king', 'tow'}
    for item in themes:
        for field in ('frames', 'step', 'mirror', 'rect'):
            item.pop(field, None)
        if item['id'] in supplied:
            item['expressions'] = True
    html = prefix + marker + json.dumps(themes, separators=(',', ':')) + body[end:]
    html = patch(html, '!byId(theme.key).frames', '!byId(theme.key).expressions')
    html = patch(html, '  const [x,y,w,h]=asset.rect;\n', '')
    html = patch(html, next(line for line in html.splitlines() if line.startswith('    ${asset.frames?')) + '\n', '')
    html = patch(html, "  const patch=$('.patch');\n  if (patch) patch.hidden=true;\n", '')
    html = patch(html, '</style>', read('relay.css') + '\n</style>')
    html = patch(html, read('arrival.js'), read('wheels.js') + '\n' + read('relay.js'))
    # The seven supplied cars use the new expression renderer. Keep each
    # previous self-contained release frozen, including its old patch data.
    old = html[html.index('function armGesture()'):html.index('let timer, tip, returnFocus;')]
    html = patch(html, old, '\n'.join(read(f) for f in ('eyes.js', 'motion.js', 'expressions.js')))
    html = patch(html, 'function stopMotion() {\n  clearTimeout(motionTimer);',
                 'function stopMotion() {\n  stopExpression();')
    html = patch(html, "function selectTheme(t) {", "function selectTheme(t,drive=false) {\n  const previous=theme;\n  if(previous.key!==t.key)nextMood=0;")
    html = patch(html, "  try { localStorage.setItem(themeKey",
                 "  if(drive)document.dispatchEvent(new CustomEvent('drive-in',{detail:previous}));\n"
                 "  try { localStorage.setItem(themeKey")
    html = patch(html, "selectTheme(variant(next.key,theme.light));", "selectTheme(variant(next.key,theme.light),true);")
    html = patch(html, "selectTheme(variant(key.slice(7),theme.light)); document.dispatchEvent(new Event('drive-in'));",
                 "selectTheme(variant(key.slice(7),theme.light),true);")
    html = patch(html, "!down.size &&", "!down.size && !$('#screen').classList.contains('racing') &&")
    html = patch(html, "if(panel)panel.classList.add('racing');",
                 "if(panel){stopExpression();panel.classList.add('racing');scheduleShuffle();}")
    html = patch(html, "if(panel)panel.classList.remove('racing');",
                 "if(panel){panel.classList.remove('racing');armGesture();scheduleShuffle();}")
    return protect_script(html)


def photo_finish(html):
    """Only replace the race. Flash Red remains available to the garage and relay."""
    image = (ROOT / 'mcqueen.webp').read_bytes()
    if hashlib.sha256(image).hexdigest() != '2eb1b62f1e7d034bc56821e445641efe6b5190960d9f2e82d8d67446367299ba':
        raise ValueError('Unexpected McQueen texture')
    html = patch(html, 'Quiet Drive 2.6.6 · Theme relay simulation', 'Quiet Drive 2.6.7 · Photo finish simulation')
    html = patch(html, 'id="version">2.6.6<', 'id="version">2.6.7<')
    html = patch(html, 'aria-label="Race Flash Red and WagonR" title="Race Flash Red and WagonR"',
                 'aria-label="Race Lightning McQueen and WagonR" title="Race Lightning McQueen and WagonR"')
    html = patch(html, '/* Quiet Drive · Flash Red and WagonR.', '/* Quiet Drive · Race and theme motion.')
    # Keep existing cancellation, animation guards, dock visibility and car rigs.
    old = html[html.index('  function strip(c,'):html.index('  function trails(c,')]
    html = patch(html, old, '')
    old = html[html.index('  function paint(run,t)'):html.index('  // Supplemental wheel masks')]
    renderer = (ROOT / 'photo-finish.js').read_text(encoding='utf-8')
    texture = 'data:image/webp;base64,' + base64.b64encode(image).decode('ascii')
    html = patch(html, old, patch(renderer, 'MCQUEEN_TEXTURE', json.dumps(texture)) + '\n')
    html = patch(html, "await Promise.all(['flash','wagon'].map", "await Promise.all(['mcqueen','wagon'].map")
    html = patch(html, "img.src=panel?byId(key).poster:key+'.webp';", "img.src=key==='mcqueen'?mcqueenTexture:byId(key).poster;")
    html = patch(html, """      for(const key of ['flash','wagon']) {
        const image=run.images[key];
        cache.set(image,prepare(image,key));
      }""", "      cache.set(run.images.wagon,prepare(run.images.wagon,'wagon'));")
    html = patch(html, '#sprint{position:absolute;bottom:156px;',
                 '#sprint{position:absolute;top:140px;height:calc(100% - 310px);')
    return protect_script('\n'.join(line.rstrip() for line in html.split('\n')))


def maps_preview(html):
    """Offer the official Maps Go listing without changing the four GitHub links."""
    html = patch(html, 'Quiet Drive 2.6.7 · Photo finish simulation', 'Quiet Drive 2.6.8 · Google Maps Go simulation')
    html = patch(html, 'id="version">2.6.7<', 'id="version">2.6.8<')
    html = patch(html, '// No network requests until the user follows a GitHub link.',
                 '// External sites open only when a visitor follows a link.')
    html = patch(html, 'gap:5px;min-height:112px;color:var(--accent)}',
                 """gap:4px;min-height:99px;font-size:31px;color:var(--accent)}
.dialog.app-links{display:grid;grid-template-columns:1fr auto;gap:12px 20px;width:890px;padding:32px}
.app-links .row{grid-column:2;grid-row:1/3}
.app-links .recommendations{grid-column:1/-1;margin-top:8px}
#screen .recommendations .btn span{font-size:25px}
#screen .recommendations .maps-go{grid-column:1/-1;flex-direction:row;justify-content:space-between;background:var(--active);border-color:var(--border)}
#screen .recommendations .maps-go span{display:block}
#screen .recommendations .maps-go:hover{background:var(--hover)}
@media(max-width:700px),(max-height:450px){
  .dialog.app-links{width:1220px;padding:28px;max-height:688px}
  .app-links h2{font-size:56px}
  .app-links .message{font-size:36px}
  #screen .app-links .row .btn{min-height:122px;padding:0 44px;font-size:42px}
  #screen .recommendations .btn{min-height:134px;font-size:46px}
  #screen .recommendations .btn span{font-size:38px}
}""")
    html = patch(html, 'Each link opens the app’s latest GitHub release in a new tab. This preview can’t install apps on your stereo.',
                 'Links open Google Play or GitHub in a new tab.')
    html = patch(html, '<div class="grid recommendations">', """<div class="grid recommendations">
      <a class="btn maps-go" href="https://play.google.com/store/apps/details?id=com.google.android.apps.mapslite" target="_blank" rel="noopener noreferrer">
        <div>Google Maps Go<span>Lightweight maps · Requires Chrome</span></div><span>Play Store ↗</span>
      </a>""")
    html = patch(html, """</div>`,'','Back');
}
function updates()""", """</div>`,'','Back');
  overlay.querySelector('.dialog').classList.add('app-links');
}
function updates()""")
    return protect_script(html)


def shuffle_preview(html):
    """Replace the animated-only toggle while keeping the existing eligibility guards."""
    changes = [
        ("""const shuffleLabel = 'Shuffle themes · 15 min';
const shufflePeriod = 15*60*1000;
let shuffle=false,wifi=true;""", (ROOT / 'shuffle.js').read_text().rstrip()),
        ("shuffle = localStorage.getItem(shuffleKey)==='on';", "shuffleSeconds = savedShuffle(localStorage.getItem(shuffleKey));"),
        ("} catch { /* Storage is optional. */ }", """} catch {
  if(window!==window.top)shuffleSeconds=savedShuffle(location.hash.slice(1));
}"""),
        ("{[shuffleLabel]:shuffle,'Car animation'", "{'Car animation'"),
        ("now+shufflePeriod", "now+shuffleSeconds*1000"),
        ("    Object.keys(preferences).filter", """    (state.animated?link('shuffle',shuffleLabel,shuffleOptions.get(shuffleSeconds)):'')+
    Object.keys(preferences).filter"""),
        ("![shuffleLabel,'Car animation','Automatic slide']", "!['Car animation','Automatic slide']"),
        ("    case 'recommended':", """    case 'shuffle': shufflePicker();return;
    case 'recommended':"""),
        ("      if (key.startsWith('speed-'))", """      if (key.startsWith('shuffle-')) { chooseShuffle(Number(key.slice(8)));return; }
      if (key.startsWith('speed-'))"""),
        ("if(k===shuffleLabel || k===wifiLabel)", "if(k===wifiLabel)"),
        ("localStorage.setItem(k===wifiLabel?wifiKey:shuffleKey,", "localStorage.setItem(wifiKey,"),
        ("</style>", (ROOT / 'shuffle.css').read_text() + '</style>'),
    ]
    for before, after in changes:
        html = patch(html, before, after)
    if html.count('!preferences[shuffleLabel]') != 3:
        raise ValueError('Unexpected shuffle scheduler')
    return html.replace('!preferences[shuffleLabel]', '!shuffleSeconds')


def auto_titles_preview(html):
    """Keep title polling and the temporary return actions in the sample player."""
    old_report = html[html.index('function clearReport()'):html.index('function sendFactory(')]
    old_details = html[html.index('function detailsDemo()'):html.index('function factoryAction(')]
    old_stock = html[html.index("    case 'stock':", html.index('function factoryAction(')):html.index("    case 'details': detailsDemo();")]
    old_track = html[html.index('  const [song,artist]=tracks[state.track];', html.index('function player()')):html.index("  const keys=['prev','play','next']")]
    changes = [
        (old_details, ''),
        (old_track, "  const {meta,track,by,hint}=reportedTrack();\n"),
        (old_report, (ROOT / 'auto-titles.js').read_text()),
        (old_stock, """    case 'stock': stereoDemo();break;
    case 'stock-play':
      state.playing=!state.playing;
      $('[data-do=stock-play]').textContent=state.playing?'Pause sample':'Play sample';
      break;
    case 'stock-return': render('player');break;
    case 'quiet-home': render('home');break;
    case 'auto-titles': toggleAuto();break;
    case 'allow-auto':
      if(factory.linked && verifiedStereo()){
        factory.auto=true;paintReport();detailsDemo();
      }
      break;
"""),
        ("    clearReport();\n    factory.linked=false;", "    removeLink();"),
        ("      clearReport(); factory.linked=false; factory.only", "      removeLink(); factory.only"),
        ("        factory.linked=false;\n        clearReport();", "        removeLink();"),
        ("  overlay.hidden = true;", "  clearTimeout(factory.returnTimer);\n  overlay.hidden = true;"),
        ("  clearTimeout(shuffleTimer);", "  syncTitles();\n  clearTimeout(shuffleTimer);"),
        ("      state.private = key==='private';", "      state.private = key==='private';\n      if(state.private)clearReport();"),
        ("</style>", (ROOT / 'auto-titles.css').read_text() + '</style>'),
    ]
    for before, after in changes:
        html = patch(html, before, after)
    return html


def termux_preview(html):
    """Only 2.6.9 offers the universal Termux download, after Maps Go."""
    html = patch(html, 'Links open Google Play or GitHub in a new tab.',
                 'Sources include Google Play, F-Droid and GitHub.')
    html = patch(html, 'class="btn maps-go"', 'class="btn app-source maps-go"')
    html = html.replace('#screen .recommendations .maps-go', '#screen .recommendations .app-source')
    html = patch(html, '</a>${apps.map', """</a>
      <a class="btn app-source termux" href="https://f-droid.org/repo/com.termux_1002.apk" target="_blank" rel="noopener noreferrer">
        <div>Termux<span>Terminal · F-Droid · 108 MiB</span></div><span>Download APK ↓</span>
      </a>${apps.map""")
    html = patch(html, '#screen .recommendations .btn{min-height:134px;font-size:46px}',
                 """.app-links .recommendations{gap:9px}
  #screen .recommendations .btn{min-height:108px;font-size:42px}""")
    return patch(html, '#screen .recommendations .btn span{font-size:38px}',
                 '#screen .recommendations .btn span{font-size:34px}')


def skip_preview(html):
    """Send every skip command and ask for one new sample after the final tap."""
    polling = html[html.index('Object.assign(factory,{auto:'):html.index('function removeLink()')]
    changes = [
        # A delayed title can overflow even when the initial Bluetooth label fits.
        # Restart only its scroll and leave the current car expression untouched.
        ('  stopExpression();\n  if (scrollTitle)', '  stopExpression();\n  stopTicker();\n}\nfunction stopTicker() {\n  if (scrollTitle)'),
        ("  const text=$('.ticker');", "  startTicker();\n  armGesture();\n}\nfunction startTicker() {\n  const text=$('.ticker');"),
        ('  });\n  armGesture();\n}', '  });\n}'),
        ("  panel.querySelector('h2 .ticker').textContent=home && !factory.title?'Bluetooth':track;",
         "  stopTicker();\n  panel.querySelector('h2 .ticker').textContent=home && !factory.title?'Bluetooth':track;\n  startTicker();"),
        (polling, (ROOT / 'skip-titles.js').read_text()),
        ('    clearReport();\n    state.track=(state.track+', '    userSkipped();\n    state.track=(state.track+'),
        ("      btn('auto-titles','Auto titles", """      btn('skip-titles','Refresh after skip · '+(factory.afterSkip?'On':'Off'),factory.afterSkip?'chosen':'','aria-pressed="'+factory.afterSkip+'"')+
      btn('auto-titles','Auto titles"""),
        ("    case 'auto-titles':", """    case 'skip-titles':
      if(factory.linked && verifiedStereo()){
        factory.afterSkip=!factory.afterSkip;
        if(!factory.afterSkip){clearReport();paintReport();}
        detailsDemo();
      }
      break;
    case 'auto-titles':"""),
        ('Try a compatible factory player using sample tracks. Buttons will control Bluetooth only. Turn off BT player in Bluetooth details to restore Android controls.',
         'Use sample Bluetooth controls. By default, Quiet Drive asks for the title and artist after a skip. Other apps may receive them. Turn off Refresh after skip in Bluetooth details.'),
        ("          btn('link-now','Use Bluetooth','primary'));", """          btn('link-now','Use Bluetooth','primary'));
        overlay.querySelector('.dialog').classList.add('bt-demo');"""),
        ('</style>', """#screen .bt-options [data-do=skip-titles]{grid-column:1/-1;grid-row:3}
</style>"""),
    ]
    for before, after in changes:
        html = patch(html, before, after)
    return html


def tap_preview(html):
    """Reuse the seven parked rigs and their existing gesture sequence."""
    changes = [
        ("const repeatMs = 10000; // Start to start, including the animation.", (ROOT / 'car-tap.js').read_text().rstrip()),
        ('function armGesture(){', 'function armGesture(immediate=false){'),
        ("  const poster=stage.querySelector('.poster');\n  async function play()", """  const poster=stage.querySelector('.poster');
  enableCarTap(stage,poster);
  async function play()"""),
        ('  motionTimer=setTimeout(play,950);', '  if(immediate)play();else motionTimer=setTimeout(play,950);'),
        ('  if (!mayMove()) return;', "  if (!mayMove()) { $('.car-tap')?.remove();return; }"),
        ("    (state.animated?link('shuffle',shuffleLabel,shuffleOptions.get(shuffleSeconds)):'')+",
         """    (state.animated?link('shuffle',shuffleLabel,shuffleOptions.get(shuffleSeconds))+
      link('expression-timer','Expression timer',repeatMs/1000+' sec'):'')+"""),
        ("    case 'shuffle':", "    case 'expression-timer': toggleExpressionTimer();return;\n    case 'shuffle':"),
        ('savedShuffle(location.hash.slice(1))', "savedShuffle(location.hash.slice(1).split(',')[0])"),
        ('</style>', """.stage .car-tap{position:absolute;inset:0;pointer-events:auto;touch-action:manipulation}
.stage.arriving .car-tap,#screen.racing .car-tap{display:none}
.stage .car-tap:focus-visible{outline:4px solid var(--accent);outline-offset:-4px;border-radius:24px}
</style>"""),
    ]
    for before, after in changes:
        html = patch(html, before, after)
    return html


def browser_preview(html):
    """Keep the browser choice instructional. The preview cannot change a device default."""
    links = """<a class="btn app-source einkbro" href="https://f-droid.org/repo/info.plateaukao.einkbro_160800.apk" target="_blank" rel="noopener noreferrer">
        <div>EinkBro<span>WebView browser · F-Droid · 4.6 MiB</span></div><span>Download APK ↓</span>
      </a>"""
    changes = [
        ('</a>${apps.map', '</a>\n      ' + links + '${apps.map'),
        ("link('default','Default home app')+link('details'", "link('default','Default home app')+link('default-browser','Default browser','System settings')+link('details'"),
        ("    case 'system':", """    case 'default-browser':
      external('Default browser','On the stereo, install EinkBro, then open System settings → Default apps → Browser app → EinkBro. This preview leaves your browser unchanged.');
      overlay.querySelector('.dialog').classList.add('bt-demo');return;
    case 'system':"""),
        ('gap:4px;min-height:99px;font-size:31px;', 'gap:0;min-height:86px;font-size:30px;'),
        ('gap:12px 20px;width:890px;padding:32px', 'gap:6px 16px;width:960px;padding:20px 28px'),
        ('grid-column:1/-1;margin-top:8px', 'grid-column:1/-1;margin-top:4px;gap:8px'),
        ('.dialog.app-links{width:1220px;padding:28px;', '.dialog.app-links{width:1220px;padding:18px 26px;'),
        ('.app-links .message{font-size:36px}', '.app-links .message{font-size:32px}'),
        ('.app-links .recommendations{gap:9px}', '.app-links .recommendations{gap:6px}'),
        ('#screen .recommendations .btn{min-height:108px;font-size:42px}',
         '#screen .recommendations .btn{min-height:93px;font-size:36px}'),
        ('#screen .recommendations .btn span{font-size:34px}', '#screen .recommendations .btn span{font-size:30px}'),
    ]
    for before, after in changes:
        html = patch(html, before, after)
    return html


def write_preview(version, source, expected=None):
    """Only change files whose generated contents differ."""
    target = OUT / f'{version}.html'
    data = source.encode()
    if expected and hashlib.sha256(data).hexdigest() != expected:
        raise ValueError(f'Unexpected changes in frozen {version} preview')
    if not target.is_file() or target.read_bytes() != data:
        target.write_bytes(data)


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
            home = home_preview(bluetooth)
            write_preview('2.6.3', bluetooth, '31f24f91d5587431bcdbba84dedf9135094693c48c86fd58771dede3dc277bb3')
            write_preview('2.6.4', home, '9b1c23f8c039834e41bdd1425e86c07778bb35590ecbd745078351870a3d4022')
            arrival = arrival_preview(home)
            write_preview('2.6.5', arrival, 'e4d86f7834c473706b5347264c0a6a8517261325382a5ae704010ddff4226df9')
            relay = relay_preview(arrival)
            write_preview('2.6.6', relay, '3d6dc9ba8e26716f0045bae20d8d3a3b55c17a09024852296817a01cd94fa500')
            photo = photo_finish(relay)
            write_preview('2.6.7', photo, 'fe2cc6f4b4eac91bc7cf7c24995401cbd1c93fe79222cd78a67f461ef10f0d89')
            maps = maps_preview(photo)
            write_preview('2.6.8', maps, '21ecc3d131c78a53f3bc9421147d06f7b4cbaa7799d39bb6a8b29834e90352fb')
            preview = patch(maps, 'Quiet Drive 2.6.8 · Google Maps Go simulation', 'Quiet Drive 2.6.9 · Shuffle timer simulation')
            preview = patch(preview, 'id="version">2.6.8<', 'id="version">2.6.9<')
            preview = termux_preview(preview)
            timer = protect_script(auto_titles_preview(shuffle_preview(preview)))
            write_preview('2.6.9', timer, 'c07c02bfb1b6ecd190c7b9426f19d1ece1e70158d0a504662058d268407f868a')
            preview = patch(timer, 'Quiet Drive 2.6.9 · Shuffle timer simulation', 'Quiet Drive 2.6.10 · Skip refresh simulation')
            preview = patch(preview, 'id="version">2.6.9<', 'id="version">2.6.10<')
            preview = browser_preview(preview)
            write_preview('2.6.10', protect_script(tap_preview(skip_preview(preview))), 'f4d7b7be5619398f1388c12d146dde138e5989c47dcdf1ec52fb45ebeeda71ad')
        if not target.is_file() or target.read_bytes() != data:
            target.write_bytes(data)
    print('Verified six releases and generated simulated previews 2.6.3 through 2.6.10.')


if __name__ == '__main__':
    main()
