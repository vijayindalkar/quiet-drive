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
    const phase=async(ms,visible)=>{
      await page.clock.runFor(ms);
      assert.equal(await page.locator('.patch').isVisible(),visible,`${await theme()} animation after advancing ${ms} ms`);
    };
    const updates=async edition=>{
      const trigger=page.getByRole('button',{name:'Check for updates'});
      const dialog=page.getByRole('dialog',{name:'Quiet Drive updates'});
      const version=await page.locator('#version').textContent();
      assert.ok(version);
      await trigger.click({timeout:3000});
      assert.equal(await dialog.locator('.source').textContent(),`Offline preview · v${version} · ${edition}`);
      const link=dialog.getByRole('link',{name:'Download latest '+edition+' APK'});
      const filename=edition==='Static'?'QuietDrive-Static.apk':'QuietDrive.apk';
      assert.equal(await link.getAttribute('href'),'https://github.com/vijayindalkar/quiet-drive/releases/latest/download/'+filename);
      assert.ok(await link.isVisible());
      assert.ok(await dialog.evaluate(d=>d.scrollHeight<=d.clientHeight&&d.scrollWidth<=d.clientWidth));
      await check('updates-'+edition.toLowerCase());
      if(edition==='Static')await page.keyboard.press('Escape');
      else await dialog.getByRole('button',{name:'Back'}).click();
      assert.ok(await dialog.isHidden());
      assert.ok(await trigger.evaluate(b=>document.activeElement===b));
    };
    const selected=async(key,light)=>{
      const id=key+(light?'-light':'');
      assert.equal(await theme(),id);
      assert.equal(await page.locator('#viewport').getAttribute('data-mode'),light?'light':'dark');
      assert.equal(await page.locator('[data-do=brightness]').getAttribute('aria-label'),light?'Dark mode':'Light mode');
      const active=page.locator('#finishes [aria-pressed=true]');
      assert.equal(await active.getAttribute('data-do'),'choose-'+key);
      assert.ok(await active.evaluate(button=>button.querySelector('img').src===document.querySelector('.poster').src),
        id+' should keep its selected car');
    };
    const homeLayout=async(controls=true)=>{
      const id=await theme();
      const counts=await page.evaluate(async()=>{
        await document.fonts.ready;
        const boxes=selector=>Array.from(document.querySelectorAll(selector),el=>el.getBoundingClientRect());
        const [stage]=boxes('.stage'),[title]=boxes('.track-label h2'),[view]=boxes('#viewport');
        const play=boxes('.home-transport'), actions=boxes('.hot:is([data-do=prev],[data-do=play],[data-do=next])');
        const bottom=boxes('.hot:is([data-do=eq],[data-do=apps])').concat(play,actions);
        const copy=boxes('.track-label :is(h2,p,.times,.speed)');
        const inBounds=b=>b.width>0 && b.height>0 && b.left>=view.left-1 && b.right<=view.right+1 &&
          b.top>=view.top-1 && b.bottom<=view.bottom+1;
        return {transport:play.length,buttons:actions.length,
          visible:!!(title && stage && [stage,...copy,...bottom].every(inBounds)),
          clear:copy.every(b=>b.right<=stage.left) && Math.max(stage.bottom,...copy.map(b=>b.bottom))<=Math.min(...bottom.map(b=>b.top))};
      });
      assert.deepEqual(counts,{transport:+controls,buttons:controls?3:0,visible:true,clear:true},id+' title, car and playback bar');
    };
    const scenery=async id=>{
      for(const mode of ['animated','static']){
        if(mode==='static'){
          await click(mode);
          await phase(1100,false);
          assert.ok(await page.locator('[data-do=replay]').isDisabled());
        }
        const backdrop=page.locator('.backdrop:visible');
        const [low,high]=await backdrop.evaluate(async img=>{
          await img.decode();
          // Sample the gap above the song title, away from buttons and the car glow.
          const c=Object.assign(document.createElement('canvas'),{width:100,height:21}).getContext('2d');
          c.fillStyle=getComputedStyle(img).backgroundColor;
          c.fillRect(0,0,100,21);
          const base=c.getImageData(0,0,1,1).data;
          c.drawImage(img,40,174,400,84,0,0,100,21);
          const pixels=c.getImageData(0,0,100,21).data;
          const luma=(rgb,i)=>.21*rgb[i]+.72*rgb[i+1]+.07*rgb[i+2];
          const changes=[];
          for(let i=0;i<pixels.length;i+=4)changes.push(luma(pixels,i)-luma(base,0));
          changes.sort((a,b)=>a-b);
          return [changes[21],changes[2078]]; // Ignore 1% at each end for WebP noise.
        });
        assert.ok(high-low>=1.5 && Math.max(Math.abs(low),Math.abs(high))<=45,
          `${id} ${mode} needs faint scenery, observed luma offsets ${low} to ${high}`);
      }
      await click('animated');
    };
    page.on('request',r=>{if(/^https?:/.test(r.url()))issues.push('Network request')});
    page.on('pageerror',e=>issues.push(e.message.substring(0,160)));
    page.on('console',m=>{if(m.type()==='error')issues.push(m.text().substring(0,160))});
    // Drive the app timers deterministically across all fourteen appearances.
    await page.clock.install({time:new Date('2026-01-01T08:00:00Z')});
    await page.clock.pauseAt(new Date('2026-01-01T08:00:10Z'));
    await page.goto(pathToFileURL(path.resolve('dist/QuietDrive.html')).href);
    assert.equal(await theme(),'wagon');
    await check('wagon');assert.equal(await moving(),false);
    await phase(1390,true);await check('wink');await phase(1000,false);
    const cars=['flash','storm','king','tow','coast','pearl','wagon'];
    for(const light of [false,true]){
      const suffix=light?'-light':'';
      if(light)await click('brightness');
      await selected('wagon',light);
      await click('theme');await check('garage'+suffix);
      assert.equal(await page.locator('.garage-grid button').count(),cars.length);
      assert.equal(await page.locator('.garage-grid [aria-pressed=true]').getAttribute('data-do'),'choose-wagon');
      for(const key of cars){
        const id=key+suffix;
        const picker=key==='flash'?'.garage-grid':'#finishes';
        await page.locator(picker+' [data-do=choose-'+key+']').click();
        await selected(key,light);
        await homeLayout();
        if(id!=='wagon')await check(id);
        await phase(949,false);await phase(1,true);
        await page.locator('.patch').evaluate(i=>i.decode());
        await phase(2000,false);await phase(7999,false);await phase(1,true);
        await scenery(id);
        await page.selectOption('#speed','48');
        await homeLayout();
        assert.match(await page.locator('.speed').innerText(),/48/);
        assert.ok(await page.locator('[data-do=replay]').isDisabled());
        await phase(1100,false);
        if(light && key==='wagon')await check('speed-light');
        await page.selectOption('#speed','off');
        await click('brightness');await selected(key,!light);
        await click('theme');await click('mode');await selected(key,light);
        await page.reload();await selected(key,light);
      }
      await click('settings');await click('pref-Playback controls');await click('back');
      for(const key of cars){
        await click('choose-'+key);
        await selected(key,light);await homeLayout(false);
      }
      await check('no-controls'+suffix);
      await page.reload();await selected('wagon',light);
    }
    await click('brightness');await selected('wagon',false);
    await click('settings');await click('pref-Playback controls');await click('pref-Show car');await click('back');
    await check('ribbon');
    await click('settings');await click('pref-Show car');await click('pref-Playback controls');await click('back');
    assert.equal(await page.locator('.home-transport').count(),1);
    await click('next');await page.waitForSelector('.ticker.moving');assert.equal(await moving(),true);
    await page.locator('.ticker').evaluate(t=>{t.getAnimations()[0].currentTime=2400});
    await homeLayout();await check('scroll');
    await page.selectOption('#speed','48');assert.equal(await moving(),false);
    assert.match(await page.locator('.speed').innerText(),/48/);await check('speed');
    await phase(1160,false);
    await page.selectOption('#speed','-1');assert.equal(await moving(),false);
    assert.match(await page.locator('.speed').innerText(),/No signal/);
    await page.selectOption('#speed','0');await page.waitForSelector('.ticker.moving');
    await click('static');assert.equal(await moving(),false);
    await click('settings');assert.equal(await page.locator('[data-do="pref-Car animation"]').count(),0);
    await updates('Static');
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
    await click('home');await click('theme');await click('mode');await selected('wagon',true);
    await check('light');await click('private');await click('bluetooth');
    assert.match(await page.locator('.panel').innerText(),/Stereo Bluetooth/);
    await click('settings');await check('settings');
    await updates('Animated');
    await page.reload();await selected('wagon',true);
    await click('theme');await click('mode');assert.equal(await theme(),'wagon');
    await page.setViewportSize({width:820,height:412});await check('compact');await homeLayout();
    await page.setViewportSize({width:390,height:844});await check('phone');await homeLayout();
    await page.setViewportSize({width:1280,height:846});
    await page.emulateMedia({reducedMotion:'reduce'});await click('next');assert.equal(await moving(),false);
    await phase(1200,false);
    await page.emulateMedia({reducedMotion:'no-preference'});
    await click('settings');await click('pref-Automatic slide');await click('replay');
    await page.clock.runFor(9100);
    assert.ok(await page.locator('[data-do=tab-Contacts]').isVisible());
    // The first wink starts 950 ms after showing Home. Subsequent starts are
    // ten seconds apart regardless of the duration of the preceding wink.
    await page.reload();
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
    console.log('Offline browser checks passed · edition-specific update links, 7 cars in dark and light, faint scenery in both editions, playback layout, 10-second motion interval, hidden pause, still, marquee, speed, automatic slide, contacts, dial pad, player, private mode, preference memory and reduced motion');
  }catch(e){console.error(issues);throw e}finally{await browser.close()}
})().catch(e=>{console.error(e.stack.slice(0,990));process.exitCode=1});
