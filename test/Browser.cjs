const {chromium}=require(process.env.PLAYWRIGHT||'playwright');
const path=require('node:path'),assert=require('node:assert/strict');
const {pathToFileURL}=require('node:url');
process.chdir(path.resolve(__dirname,'..'));
(async()=>{
  const browser=await chromium.launch({channel:'chrome',headless:true});
  const issues=[];
  try{
    const page=await browser.newPage({viewport:{width:1410,height:938},reducedMotion:'no-preference'});
    const click=name=>page.locator('[data-do="'+name+'"]').last().click({timeout:3000});
    const theme=()=>page.locator('#viewport').getAttribute('data-theme');
    const check=async name=>{
      await page.evaluate(async()=>{await document.fonts.ready;await Promise.all([...document.images].filter(i=>i.src).map(i=>i.decode()))});
      await page.screenshot({path:'build/preview/browser-'+name+'.png'});
    };
    const moving=async()=>page.locator('.ticker').evaluate(t=>t.getAnimations().length>0);
    page.on('request',r=>{if(/^https?:/.test(r.url()))issues.push('Network request')});
    page.on('pageerror',e=>issues.push(e.message.substring(0,160)));
    page.on('console',m=>{if(m.type()==='error')issues.push(m.text().substring(0,160))});
    await page.goto(pathToFileURL(path.resolve('dist/QuietDrive.html')).href);
    assert.equal(await theme(),'wagon');
    await check('wagon');assert.equal(await moving(),false);
    await page.waitForSelector('.patch:visible',{timeout:2400});await page.waitForTimeout(440);await check('wink');
    await page.waitForSelector('.patch[hidden]',{state:'attached',timeout:2000});
    await click('theme');await check('garage');
    assert.equal(await page.locator('.garage-grid button').count(),7);
    for(const id of ['flash','storm','king','tow','coast','pearl','wagon']) {
      if(id==='flash')await page.locator('.garage-grid [data-do=choose-flash]').click();
      else await click('choose-'+id);
      assert.equal(await theme(),id);
      if(id!=="wagon") await check(id);
      await page.waitForSelector('.patch:visible',{timeout:2300});
      await page.locator('.patch').evaluate(i=>i.decode());
    }
    await click('next');await page.waitForSelector('.ticker.moving');assert.equal(await moving(),true);
    await page.waitForTimeout(2400);await check('scroll');
    await page.selectOption('#speed','48');assert.equal(await moving(),false);
    assert.match(await page.locator('.speed').innerText(),/48/);await check('speed');
    await page.waitForTimeout(1160);assert.equal(await page.locator('.patch').isVisible(),false);
    await page.selectOption('#speed','-1');assert.equal(await moving(),false);
    assert.match(await page.locator('.speed').innerText(),/No signal/);
    await page.selectOption('#speed','0');await page.waitForSelector('.ticker.moving');
    await click('static');assert.equal(await moving(),false);
    await click('settings');assert.equal(await page.locator('[data-do="pref-Car animation"]').count(),0);
    await click('checks');await click('close');
    await click('speed');await click('speed-off');
    await click('animated');await click('player');await click('play');await check('player');
    await click('bluetooth');await check('bluetooth');
    await click('tab-Contacts');await page.fill('#search','Maya');
    assert.equal(await page.locator('#rows button').count(),1);
    await click('tab-Recents');await click('filter-Missed');assert.equal(await page.locator('#rows button').count(),1);
    await click('tab-Dial pad');await click('digit-8');await click('digit-7');assert.equal(await page.locator('#digits').innerText(),'87');
    await click('dial');await click('close');await click('player');await click('prev');await click('next');
    assert.match(await page.locator('.song h2').innerText(),/Western Ghats/);
    await click('home');await click('theme');await click('mode');assert.equal(await theme(),'day');
    await check('light');await click('private');await click('bluetooth');
    assert.match(await page.locator('.panel').innerText(),/Stereo Bluetooth/);
    await click('settings');await check('settings');
    await page.reload();assert.equal(await theme(),'day');
    await click('theme');await click('mode');assert.equal(await theme(),'wagon');
    await page.setViewportSize({width:820,height:412});await page.waitForTimeout(180);await check('compact');
    await page.setViewportSize({width:390,height:844});await check('phone');
    await page.setViewportSize({width:1280,height:846});
    await page.emulateMedia({reducedMotion:'reduce'});await click('next');assert.equal(await moving(),false);
    await page.waitForTimeout(1200);assert.equal(await page.locator('.patch').isVisible(),false);
    await page.emulateMedia({reducedMotion:'no-preference'});
    await click('settings');await click('pref-Automatic slide');await click('replay');
    await page.waitForSelector('[data-do=tab-Contacts]',{timeout:10000});
    // The first wink starts 950 ms after showing Home. Subsequent starts are
    // ten seconds apart regardless of the duration of the preceding wink.
    await page.clock.install({time:new Date('2026-01-01T08:00:00Z')});
    await page.clock.pauseAt(new Date('2026-01-01T08:00:10Z'));
    await page.reload();
    const phase=async(ms,visible)=>{
      await page.clock.runFor(ms);
      assert.equal(await page.locator('.patch').isVisible(),visible);
    };
    await phase(949,false);
    await phase(1,true);
    for(let cycle=0;cycle<2;cycle++){
      await phase(2000,false);
      await phase(7999,false);
      await phase(1,true);
    }
    await page.evaluate(()=>{
      Object.defineProperty(document,'hidden',{configurable:true,value:true});
      document.dispatchEvent(new Event('visibilitychange'));
    });
    await phase(10000,false);
    await page.evaluate(()=>{
      delete document.hidden;
      document.dispatchEvent(new Event('visibilitychange'));
    });
    await phase(949,false);
    await phase(1,true);
    await page.emulateMedia({reducedMotion:'reduce'});
    await page.reload();
    await phase(950,false);
    await phase(10000,false);
    assert.deepEqual(issues,[]);
    console.log('Offline browser checks passed · 8 themes, 10-second motion interval, hidden pause, still, marquee, speed, automatic slide, contacts, dial pad, player, private mode, preference memory and reduced motion');
  }catch(e){console.error(issues);throw e}finally{await browser.close()}
})().catch(e=>{console.error(e.stack.slice(0,990));process.exitCode=1});
