// Run with Playwright and a local Chromium install. Site served in-memory under a Pages subpath.
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const http = require('node:http');
const {chromium} = require('playwright');
const server = http.createServer((req,res)=>{
  const route = new URL(req.url,'http://localhost').pathname;
  const filename = route === '/quiet-drive/'?'index.html':route.slice('/quiet-drive/'.length);
  const file = path.join(__dirname,'..',filename);
  if (!route.startsWith('/quiet-drive/') || !/^(previews\/)?[\w.]+$/.test(filename) || !fs.existsSync(file)){
    res.writeHead(404);res.end();return;
  }
  res.setHeader('Content-Type',({'.html':'text/html','.js':'text/javascript','.css':'text/css','.svg':'image/svg+xml','.webp':'image/webp'})[path.extname(file)] || 'application/octet-stream');
  fs.createReadStream(file).pipe(res);
});
async function main(){
  await new Promise(done=>server.listen(0,'127.0.0.1',done));
  const root = 'http://127.0.0.1:'+server.address().port+'/quiet-drive/';
  const b=await chromium.launch({channel:process.env.CHROME_CHANNEL||'chrome',headless:true});
  try {
    const p=await b.newPage({viewport:{width:1440,height:960}});
    p.setDefaultTimeout(4000);
    const errors=[],raceImages=[];
    p.on('pageerror',e=>errors.push(e.message));
    p.on('console',msg=>{if(msg.type()==='error')errors.push(msg.text().slice(0,160));});
    p.on('request',req=>{if(req.url().endsWith('.webp'))raceImages.push(req.url());if(!req.url().startsWith(root) && !req.url().startsWith('data:'))errors.push('Unexpected request '+req.url());});
    const releases='https://github.com/vijayindalkar/quiet-drive/releases';
    const f=p.frameLocator('iframe');
    const one=sel=>f.locator(sel).first();
    const action=key=>one('[data-do="'+key+'"]').click();
    const expectText=async(sel,text)=>assert((await one(sel).textContent()).includes(text),sel+' should show '+text);
    async function verify(v) {
      await f.locator('#version').filter({hasText:new RegExp('^'+v.replaceAll('.','\\.')+'$')}).waitFor({state:'attached'});
      await one('#canvas .page').waitFor();
      assert.equal(await p.locator('iframe').count(),1);
      assert.equal(await p.locator('#popout').getAttribute('href'),root+'previews/'+v+'.html');
      assert.equal(await p.locator('#picker').inputValue(),v);
      const apk=releases+'/download/v'+v+'/QuietDrive-'+v;
      assert.equal(await p.locator('#animated').getAttribute('href'),apk+'.apk');
      assert.equal(await p.locator('#still').getAttribute('href'),apk+'-Static.apk');
      assert.equal(await p.locator('#notes').getAttribute('href'),releases+'/tag/v'+v);
      const badge=v==='2.6.10'?'Latest stable':v==='2.6'?'Previous stable':v.startsWith('2.6.')?'Test':'';
      const current=p.locator('#history a[aria-current=page]');
      assert.equal(await current.getAttribute('href'),'#'+v);
      assert.equal((await current.locator('small').allTextContents()).join(''),badge);
      if(badge)assert((await p.locator('#picker option:checked').textContent()).endsWith('('+badge+')'));
      assert.equal(await p.locator('#download').textContent(),'Download '+v+(badge==='Test'?' · Test':v==='2.6.10'?' · Stable':''));
      if(v==='2.6.10')assert.equal(await p.locator('#kind').textContent(),'Stable 2.6.10 simulation.');
    }
    async function recommended(scope,version){
      const maps=version!=='2.6.7',termux=['2.6.9','2.6.10'].includes(version);
      const tap=id=>scope.locator('[data-do="'+id+'"]').first().click();
      await tap('settings');await tap('recommended');
      const links=scope.locator('.recommendations a');
      const urls=['TeamNewPipe/NewPipe','MetrolistGroup/Metrolist','OxygenCobalt/Auxio','localsend/localsend']
        .map(repo=>'https://github.com/'+repo+'/releases/latest');
      if(version==='2.6.10')urls.unshift('https://f-droid.org/repo/info.plateaukao.einkbro_160800.apk');
      if(termux)urls.unshift('https://f-droid.org/repo/com.termux_1002.apk');
      if(maps)urls.unshift('https://play.google.com/store/apps/details?id=com.google.android.apps.mapslite');
      assert.deepEqual(await links.evaluateAll(items=>items.map(a=>a.href)),urls);
      if(version==='2.6.10'){
        const third=links.nth(2);
        assert.match(await third.textContent(),/EinkBro.*WebView browser · F-Droid · 4.6 MiB.*Download APK/);
        assert.equal(await third.getAttribute('target'),'_blank');
        assert.equal(await third.getAttribute('rel'),'noopener noreferrer');
      }
      if(termux){
        const second=links.nth(1);
        assert.match(await second.textContent(),/Termux.*Terminal · F-Droid · 108 MiB.*Download APK/);
        assert.equal(await second.getAttribute('target'),'_blank');
        assert.equal(await second.getAttribute('rel'),'noopener noreferrer');
      }
      if(maps){
        const first=links.first();
        assert.match(await first.textContent(),/Google Maps Go.*Requires Chrome.*Play Store/);
        assert.equal(await first.getAttribute('target'),'_blank');
        assert.equal(await first.getAttribute('rel'),'noopener noreferrer');
        assert(await scope.locator('.dialog,.recommendations,.recommendations a').evaluateAll((nodes,count)=>
          nodes.length===count && nodes.every(n=>n.scrollHeight<=n.clientHeight+1 && n.scrollWidth<=n.clientWidth+1),urls.length+2));
      }
      await tap('close');
      if(version==='2.6.10'){
        await tap('default-browser');
        assert.match(await scope.locator('.dialog .message').textContent(),/Browser app → EinkBro/);
        await tap('close');
      }else assert.equal(await scope.locator('[data-do=default-browser]').count(),0);
      await tap('back');
    }
    await p.goto(root);
    assert.deepEqual(await p.locator('#history a b').evaluateAll(nodes=>nodes.slice(0,3).map(n=>n.textContent)),
      ['2.6.10','2.6.9','2.6.8']);
    await verify('2.6.10');
    for(const mode of ['static','animated']){
      const suffix=mode==='static'?'-Static.apk':'.apk';
      await action(mode);await action('settings');await action('updates');
      assert.deepEqual(await f.locator('.dialog a').evaluateAll(links=>links.map(a=>a.href)),
        [releases+'/latest/download/QuietDrive'+suffix,releases,releases+'/download/v2.6.10/QuietDrive-2.6.10'+suffix]);
      await action('close');await action('back');
    }
    console.log('PASS stable default, both latest APK aliases and version-pinned reinstall links');
    const widths=[320,390,480,640,768,854,1024,1120,1310,1440,1600];
    for (const v of ['2.6.10','2.6.9','2.6.8','2.6.7','2.6.6','2.6.5','2.6.4','2.6.3','2.6','2.5','2.4','2.3','2.2','2.1']) {
      if(v!=='2.6.10') await p.locator('#history a[href="#'+v+'"]').click();
      await verify(v);
      if(v==='2.6.10'||v==='2.6.9'||v==='2.6.8'||v==='2.6.7')await recommended(f,v);
      const inside=['2.6.10','2.6.9','2.6.8','2.6.7','2.6.6','2.6.5','2.6.4'].includes(v);
      assert.equal(await one('#race').count(),inside?1:0);
      if(v==='2.6.10'||v==='2.6.9'||v==='2.6.8'||v==='2.6.7'||v==='2.6.6'||v==='2.6.5')assert.equal(await one('#viewport').getAttribute('data-theme'),'flash');
      if(v==='2.6.4')assert.equal(await one('#race').innerText(),'Ka-Chow!');
      assert.equal(await p.locator('#race').isVisible(),!inside);
      await action('next'); await action('play'); await action('prev');
      await action('player'); await one('.player').waitFor();
      await action('bluetooth'); await action('tab-Contacts');
      await action('tab-Dial pad'); await action('digit-4'); await expectText('#digits','4');
      await action('home');await action('settings');await action('back');
      await action('static'); await action('animated');
      await one('#finishes button:nth-child(2)').click();
      if (await one('[data-do="brightness"]').count()) await action('brightness');
      await one('#speed').selectOption('48'); await expectText('.speed','48');
      await one('#speed').selectOption('off');
      await action('replay');
      for(const width of widths) {
        await p.setViewportSize({width,height:850});
        await p.waitForTimeout(55);
        const outer=await p.evaluate(()=>document.documentElement.scrollWidth-innerWidth);
        const metrics=await p.frames()[1].evaluate(()=>({
          right:document.documentElement.scrollWidth-innerWidth,
          bottom:document.documentElement.scrollHeight-innerHeight
        }));
        assert(outer<=1 && metrics.right<=1 && metrics.bottom<=1, v+' width '+width+' '+JSON.stringify({outer,...metrics}));
      }
      assert.deepEqual(errors,[]);
      console.log('PASS',v,'interactive controls, version routes, downloads and '+widths.length+' viewport widths');
    }
    const homeRace=async(scope,standalone,lead)=>{
      const button=scope.getByRole('button',{name:'Race '+lead+' and WagonR',exact:true});
      const sprint=scope.locator('#sprint');
      const tap=key=>scope.locator('[data-do="'+key+'"]').first().click();
      const speed=scope.locator('#speed');
      const stopped=async()=>{
        await sprint.waitFor({state:'detached'});
        assert.equal(await button.getAttribute('aria-pressed'),'false');
        assert(await scope.locator('.track-label h2').isVisible());
      };
      await button.waitFor();
      assert.equal(await sprint.count(),0);
      const checkBolt=el=>{
        const circle=el.querySelector('i')||el,style=getComputedStyle(circle);
        const svg=el.querySelector('svg');
        return [el.textContent.trim(),style.backgroundColor,style.color,style.borderWidth,
          svg.getAttribute('viewBox'),svg.clientWidth===circle.clientWidth];
      };
      assert.deepEqual(await button.evaluate(checkBolt),['','rgb(205, 57, 53)','rgb(255, 195, 52)','0px','-36 -36 72 72',true]);
      assert.deepEqual(await button.evaluate(el=>[el.querySelector('i').offsetWidth,el.offsetWidth,el.offsetHeight]),[73,105,110]);
      const reading=()=>scope.locator('#elapsed').textContent();
      const initial=await reading();
      await button.click();await sprint.waitFor();
      assert.equal(await sprint.evaluate(el=>getComputedStyle(el).pointerEvents),'none');
      assert.equal(await scope.locator('.stage').isVisible(),false);
      assert.equal(await scope.locator('.track-label h2').isVisible(),false);
      assert.equal(await scope.locator('.dock').isVisible(),true);
      assert.equal(await scope.locator('.dash-head').isVisible(),true);
      await p.waitForTimeout(1350);
      assert.notEqual(await reading(),initial);
      await stopped();
      await button.click();await sprint.waitFor();
      await p.keyboard.press('Escape');await stopped();
      await button.click();await sprint.waitFor();await button.click();await stopped();
      await tap('play');
      const paused=await reading();
      await button.click();await sprint.waitFor();await p.waitForTimeout(1150);await button.click();await stopped();
      assert.equal(await reading(),paused);
      await button.click();await sprint.waitFor();await tap('next');await stopped();
      await button.click();await sprint.waitFor();await tap('player');
      assert.equal(await button.count(),0);assert.equal(await sprint.count(),0);
      await tap('home');
      for(const motion of ['reduce','static','animation-off']){
        if(motion==='reduce')await p.emulateMedia({reducedMotion:'reduce'});
        if(motion==='static')await tap('static');
        if(motion==='animation-off'){await tap('settings');await tap('pref-Car animation');await tap('back');}
        await button.click();await sprint.waitFor();
        const frame=await sprint.evaluate(el=>el.toDataURL());
        await p.waitForTimeout(230);assert.equal(frame,await sprint.evaluate(el=>el.toDataURL()));
        await button.click();await stopped();
        if(motion==='reduce')await p.emulateMedia({reducedMotion:'no-preference'});
        if(motion==='static')await tap('animated');
        if(motion==='animation-off'){await tap('settings');await tap('pref-Car animation');await tap('back');}
      }
      for(const v of ['48','-1']){
        await speed.selectOption(v);await button.click();
        assert.equal(await sprint.count(),0);
        assert((await scope.locator('#notice').textContent()).includes('parked'));
      }
      await speed.selectOption('0');await button.click();await sprint.waitFor();await button.click();await stopped();
      await tap('settings');await tap('pref-Show car');await tap('back');
      assert.equal(await scope.locator('.stage').count(),0);
      await button.click();await sprint.waitFor();await button.click();
      await tap('settings');await tap('pref-Show car');await tap('back');
      await speed.selectOption('off');
      await tap('settings');await tap('pref-Wi-Fi shortcut');await tap('back');
      assert.equal(await scope.locator('[data-do=wifi]').count(),0);
      assert.equal(await button.count(),1);
      await tap('brightness');await button.click();await sprint.waitFor();await button.click();await stopped();
      console.log('PASS',standalone?'standalone':'archive',lead,'Home bolt, race, display restoration, running and paused media, skip, Escape, navigation, speed guard, hidden car/Wi-Fi and reduced motion');
    };
    const entrances=async()=>{
      const choose=k=>one('#finishes [data-do=choose-'+k+']').click();
      const roll=one('.arrival');
      const idle=async()=>{
        await roll.waitFor({state:'detached'});
        if(await one('.stage').count())assert.equal(await one('.stage').evaluate(el=>el.style.transform),'');
      };
      assert.equal(await roll.count(),0);
      for(const car of ['flash','wagon']){
        await choose(car);
        await roll.waitFor();
        await p.waitForTimeout(180);
        const initial=await one('.stage').boundingBox();
        await p.waitForTimeout(350);
        const later=await one('.stage').boundingBox();
        assert(initial.x>later.x+20);
        await idle();
        assert((await one('.stage').boundingBox()).x<later.x);
        await action('replay');await roll.waitFor();
        await p.keyboard.press('Escape');await idle();
        await action('brightness');await idle();
      }
      await choose('storm');await idle();
      await action('replay');await idle();
      await choose('flash');await roll.waitFor();await action('player');await idle();
      await action('home');await idle();
      await choose('wagon');await roll.waitFor();await one('#race').click();
      await one('#sprint').waitFor();await idle();await one('#race').click();
      for (const v of ['48','-1']) {
        await choose('wagon');await roll.waitFor();await one('#speed').selectOption(v);await idle();
        await choose('flash');await idle();await one('#speed').selectOption('0');
      }
      await one('#speed').selectOption('off');
      await action('static');await choose('wagon');await idle();await action('animated');
      await choose('flash');await roll.waitFor();await p.emulateMedia({reducedMotion:'reduce'});
      await idle();await choose('wagon');await idle();
      await p.emulateMedia({reducedMotion:'no-preference'});
      console.log('PASS selected and replayed arrivals, direction, restoration, palette, unrelated cars, navigation, race, speed, Still, reduced motion');
    };
    await p.goBack(); await verify('2.2'); await p.goForward(); await verify('2.1');
    await p.setViewportSize({width:390,height:844});
    await p.selectOption('#picker','2.6.3'); await verify('2.6.3');
    await p.setViewportSize({width:1440,height:960});
    await action('player'); await action('link'); await action('link-now');
    await expectText('.source','Factory controls');
    assert.equal(await one('#seek').count(),0);
    await action('stock'); await expectText('#overlay [data-do=close]','Return to Quiet Drive'); await action('close');
    await action('next'); await expectText('#notice','Sent to Stereo Bluetooth');
    await action('title'); await action('report');
    await expectText('.song h2','Western Ghats');
    await action('prev'); await expectText('.song h2','Bluetooth music');
    await action('play'); await action('title'); await action('report');
    await action('home'); await expectText('.track-label h2','Night Drive');
    assert.equal(await one('#progress').count(),0);
    await action('player'); await action('details'); await one('#overlay [data-do=link]').click();
    await one('#seek').waitFor();
    await action('details'); await one('#overlay [data-do=only]').click();
    await one('#overlay [data-do=close]').click();await action('back');
    await action('player'); await action('restore'); await one('#seek').waitFor();
    // A fresh title should not reveal the next track after automatic advance.
    await one('#seek').evaluate(el=>{ el.value=Number(el.max)-5;el.dispatchEvent(new Event('input',{bubbles:true})); });
    await action('link'); await action('link-now');
    await action('play'); await action('title'); await action('report');
    await expectText('.song h2','Night Drive');
    await one('.song h2').filter({hasText:'Bluetooth music'}).waitFor({timeout:7200});
    await action('prev'); await action('play');
    await action('details'); await one('#overlay [data-do=link]').click();
    await action('private'); await expectText('.song h2','Bluetooth audio');
    await action('link'); await action('link-now');
    await expectText('.source','Factory controls');
    // No animation, cutout downloads, or audio until the visitor requests it.
    const race=p.getByRole('button',{name:'Race Flash Red and WagonR'});
    assert.equal(await race.evaluate(el=>getComputedStyle(el).backgroundColor),'rgb(205, 57, 53)');
    assert.equal(await race.locator('svg').getAttribute('viewBox'),'-36 -36 72 72');
    const sprint=p.locator('#sprint');
    const stopCheck=async()=>{
      await sprint.waitFor({state:'detached'});
      assert.equal(await race.getAttribute('aria-pressed'),'false');
    };
    await stopCheck();assert.equal(raceImages.length,0);
    await race.click();await sprint.waitFor();
    assert.equal(await sprint.evaluate(el=>getComputedStyle(el).pointerEvents),'none');
    assert.deepEqual(raceImages.sort(),[root+'flash.webp',root+'wagon.webp']);
    await p.keyboard.press('Escape');await stopCheck();
    await race.click();await sprint.waitFor();await race.click();await stopCheck();
    await race.click();await sprint.waitFor();
    // Dashboard taps through a running sprint stay interactive.
    await action('home');await one('.stage').waitFor();
    await race.click();await sprint.waitFor();
    await stopCheck();await p.waitForTimeout(160);await stopCheck();
    await p.setViewportSize({width:320,height:610});
    const gap=await p.evaluate(()=>document.querySelector('#race').getBoundingClientRect().left-document.querySelector('h1').getBoundingClientRect().right);
    assert(gap>6);
    await race.click();await sprint.waitFor();await p.waitForTimeout(200);
    assert.equal(await race.getAttribute('aria-pressed'),'true');
    await race.click();await stopCheck();
    await p.emulateMedia({reducedMotion:'reduce'});
    await race.click();await sprint.waitFor();
    const first=await sprint.evaluate(el=>el.toDataURL());
    await p.waitForTimeout(240);
    assert.equal(first,await sprint.evaluate(el=>el.toDataURL()));
    await stopCheck();
    await p.setViewportSize({width:1440,height:960});
    await p.emulateMedia({reducedMotion:'no-preference'});
    await action('player');
    assert.equal(await p.locator('audio,video').count(),0);
    console.log('PASS lazy race images, Escape, second click, dashboard access, one-shot completion, narrow layout and reduced motion');
    // The archive's old race may fetch its two cutouts again after cache
    // eviction. Count network requests for the self-contained dashboards
    // independently so even a single external request from them fails.
    assert.deepEqual([...new Set(raceImages)].sort(),[root+'flash.webp',root+'wagon.webp']);
    raceImages.length=0;
    await p.goto(root+'#2.6.5');
    await verify('2.6.5');await entrances();
    await p.goto(root+'#2.6.6');await verify('2.6.6');await homeRace(f,false,'Flash Red');
    await p.goto(root+'#2.6.7');await verify('2.6.7');await homeRace(f,false,'Lightning McQueen');
    await p.setViewportSize({width:1024,height:600});
    await p.goto(root+'#2.6.10');await verify('2.6.10');await recommended(f,'2.6.10');
    await p.setViewportSize({width:390,height:844});await recommended(f,'2.6.10');
    await p.goto(root+'previews/2.6.10.html');
    await recommended(p,'2.6.10');
    console.log('PASS Maps Go first, Chrome disclosure, Play Store URL, Termux and EinkBro downloads, browser instructions, four original GitHub links and no clipping at 1024×600 and 390×844');
    await homeRace(p,true,'Lightning McQueen');
    const selected=await p.locator('#viewport').getAttribute('data-theme');
    await p.reload();
    assert.equal(await p.locator('#viewport').getAttribute('data-theme'),selected);
    assert.equal(await p.locator('.arrival').count(),0);
    assert.deepEqual(raceImages,[], 'Home races must reuse their embedded cutouts');
    await p.setViewportSize({width:1440,height:960});
    await p.goto(root+'#2.6.10');
    await verify('2.6.10');await action('player');await action('link');await action('link-now');
    await p.clock.install();
    await action('title'); await action('report');
    await expectText('.song h2','Night Drive');
    await p.clock.fastForward(31000);
    await expectText('.song h2','Bluetooth music');
    assert.deepEqual(errors,[]);
    console.log('PASS version history, factory opt-in, return, request, skip, Home, unlink, Stereo only, private mode, auto-advance and title expiry');
  } finally { await b.close(); }
}
main().catch(e=>{console.error(e);process.exitCode=1;}).finally(()=>server.close());
