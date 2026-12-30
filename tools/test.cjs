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
      assert((await p.locator('#animated').getAttribute('href')).endsWith('/v'+v+'/QuietDrive-'+v+'.apk'));
      assert((await p.locator('#still').getAttribute('href')).endsWith('/v'+v+'/QuietDrive-'+v+'-Static.apk'));
      assert((await p.locator('#notes').getAttribute('href')).endsWith('/tag/v'+v));
    }
    await p.goto(root);
    const widths=[320,390,480,640,768,854,1024,1120,1310,1440,1600];
    for (const v of ['2.6.3','2.6','2.5','2.4','2.3','2.2','2.1']) {
      if(v!=='2.6.3') await p.locator('#history a[href="#'+v+'"]').click();
      await verify(v);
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
    const race=p.getByRole('button',{name:'Race the cars'});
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
