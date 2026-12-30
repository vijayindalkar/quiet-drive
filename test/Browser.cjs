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
    const shuffleButton=page.locator('[data-do="shuffle"]');
    const shuffleLabels=new Map([[30,'30 sec'],[300,'5 min'],[600,'10 min'],[900,'15 min'],[0,'Off']]);
    const picker=page.getByRole('dialog',{name:'Shuffle themes'});
    const openShuffle=async current=>{
      assert.equal(await shuffleButton.locator('span').textContent(),shuffleLabels.get(current));
      await click('shuffle');
      const options=picker.locator('.shuffle-options button');
      assert.deepEqual(await options.evaluateAll(buttons=>buttons.map(b=>b.firstChild.textContent)),[...shuffleLabels.values()]);
      assert.equal(await picker.locator('[aria-pressed=true]').getAttribute('data-do'),'shuffle-'+current);
      assert.ok(await picker.locator('[aria-pressed=true]').evaluate(b=>document.activeElement===b));
      assert.ok(await picker.evaluate(dialog=>[dialog,dialog.querySelector('.grid')].every(
        el=>el.scrollHeight<=el.clientHeight && el.scrollWidth<=el.clientWidth)));
    };
    const selectShuffle=async(previous,seconds)=>{
      await click('settings');
      await openShuffle(previous);
      await click('shuffle-'+seconds);
      assert.ok(await picker.isHidden());
      assert.ok(await shuffleButton.evaluate(button=>document.activeElement===button));
      assert.equal(await shuffleButton.locator('span').textContent(),shuffleLabels.get(seconds));
      await click('back');
    };
    const interval=15*60*1000;
    const check=async name=>{
      await page.evaluate(async()=>{await document.fonts.ready;await Promise.all([...document.images].filter(i=>i.src).map(i=>i.decode()))});
      await page.screenshot({path:'build/preview/browser-'+name+'.png'});
    };
    const moving=async()=>page.locator('.ticker').evaluate(t=>t.getAnimations().length>0);
    const expression=page.locator('canvas.expression');
    const carTap=page.getByRole('button',{name:/^Next expression for /});
    const expressionTimer=page.locator('[data-do=expression-timer]');
    const phase=async(ms,visible)=>{
      await page.clock.runFor(ms);
      assert.equal(await expression.isVisible(),visible,`${await theme()} animation after advancing ${ms} ms`);
    };
    const mood=async index=>{
      assert.equal(await expression.count(),1);
      assert.equal(await expression.getAttribute('data-mood'),String(index));
      assert.ok(await expression.isVisible());
      assert.ok(await page.locator('.poster').isHidden());
    };
    const updates=async edition=>{
      const trigger=page.getByRole('button',{name:'Check for updates'});
      const dialog=page.getByRole('dialog',{name:'App updates'});
      const version=await page.locator('#version').textContent();
      assert.ok(version);
      await trigger.click({timeout:3000});
      assert.equal(await dialog.locator('.source').textContent(),`Offline preview · v${version} · ${edition}`);
      const link=dialog.getByRole('link',{name:'Download latest '+edition+' APK'});
      const filename=edition==='Static'?'QuietDrive-Static.apk':'QuietDrive.apk';
      assert.equal(await link.getAttribute('href'),'https://github.com/vijayindalkar/quiet-drive/releases/latest/download/'+filename);
      assert.ok(await link.isVisible());
      const tests=dialog.getByRole('link',{name:'Latest including tests',exact:true});
      assert.equal(await tests.getAttribute('href'),'https://github.com/vijayindalkar/quiet-drive/releases');
      assert.ok(await tests.isVisible());
      const reinstall=dialog.getByRole('link',{name:'Reinstall '+version,exact:true});
      const release=filename.replace('QuietDrive','QuietDrive-'+version);
      assert.equal(await reinstall.getAttribute('href'),'https://github.com/vijayindalkar/quiet-drive/releases/download/v'+version+'/'+release);
      assert.ok(await reinstall.isVisible());
      assert.ok(await dialog.evaluate(d=>d.scrollHeight<=d.clientHeight&&d.scrollWidth<=d.clientWidth));
      await check('updates-'+edition.toLowerCase());
      if(edition==='Static')await page.keyboard.press('Escape');
      else await dialog.getByRole('button',{name:'Back'}).click();
      assert.ok(await dialog.isHidden());
      assert.ok(await trigger.evaluate(b=>document.activeElement===b));
    };
    const recommended=async edition=>{
      const trigger=page.getByRole('button',{name:'Recommended apps'});
      const dialog=page.getByRole('dialog',{name:'Recommended apps'});
      await trigger.click({timeout:3000});
      const links=dialog.getByRole('link');
      assert.equal(await links.count(),7);
      const maps=links.first();
      assert.match(await maps.innerText(),/Google Maps Go.*Requires Chrome.*Play Store/s);
      assert.equal(await maps.getAttribute('href'),'https://play.google.com/store/apps/details?id=com.google.android.apps.mapslite');
      assert.equal(await maps.getAttribute('target'),'_blank');
      assert.match(await maps.getAttribute('rel'),/noopener noreferrer/);
      assert.ok(await maps.isVisible());
      const termux=links.nth(1);
      assert.match(await termux.innerText(),/Termux.*Terminal · F-Droid · 108 MiB.*Download APK/s);
      assert.equal(await termux.getAttribute('href'),'https://f-droid.org/repo/com.termux_1002.apk');
      assert.equal(await termux.getAttribute('target'),'_blank');
      assert.match(await termux.getAttribute('rel'),/noopener noreferrer/);
      assert.ok(await termux.isVisible());
      const eink=links.nth(2);
      assert.match(await eink.innerText(),/EinkBro.*WebView browser · F-Droid · 4\.6 MiB.*Download APK/s);
      assert.equal(await eink.getAttribute('href'),'https://f-droid.org/repo/info.plateaukao.einkbro_160800.apk');
      assert.equal(await eink.getAttribute('target'),'_blank');
      assert.match(await eink.getAttribute('rel'),/noopener noreferrer/);
      assert.ok(await eink.isVisible());
      for(const [app,repo] of Object.entries({LocalSend:'localsend/localsend',Auxio:'OxygenCobalt/Auxio',
          Metrolist:'MetrolistGroup/Metrolist',NewPipe:'TeamNewPipe/NewPipe'})){
        const link=dialog.getByRole('link',{name:new RegExp('^'+app)});
        assert.equal(await link.getAttribute('href'),'https://github.com/'+repo+'/releases/latest');
        assert.equal(await link.getAttribute('target'),'_blank');
        assert.match(await link.getAttribute('rel'),/noopener/);
        assert.ok(await link.isVisible());
      }
      const original=page.viewportSize();
      for(const size of [original,{width:390,height:844}]){
        await page.setViewportSize(size);
        assert.ok(await dialog.evaluate(d=>[d,d.querySelector('.grid'),...d.querySelectorAll('a')].every(el=>
          el.scrollHeight<=el.clientHeight && el.scrollWidth<=el.clientWidth)));
        await check('recommended-'+edition.toLowerCase()+(size===original?'':'-compact'));
      }
      await page.setViewportSize(original);
      await click('close');
      assert.ok(await trigger.evaluate(b=>document.activeElement===b));
      const browserPref=page.getByRole('button',{name:'Default browser'});
      await browserPref.click({timeout:3000});
      const instructions=page.getByRole('dialog',{name:'Default browser'});
      assert.match(await instructions.innerText(),/Browser app → EinkBro/);
      assert.equal(await instructions.getByRole('link').count(),0);
      await click('close');
      assert.ok(await browserPref.evaluate(b=>document.activeElement===b));
    };
    const wifi=page.getByRole('button',{name:'Wi-Fi',exact:true});
    const wifiPref=page.locator('[data-do="pref-Wi-Fi shortcut"]');
    const verifyWifi=async()=>{
      assert.equal(await wifi.count(),1);
      assert.ok(await wifi.locator('svg').isVisible());
      assert.deepEqual(await wifi.evaluate(b=>[b.offsetLeft,b.offsetTop,b.offsetWidth,b.offsetHeight]),[933,25,105,110]);
      await wifi.click({timeout:3000});
      const dialog=page.getByRole('dialog',{name:'Wi-Fi'});
      assert.match(await dialog.innerText(),/preview can’t change your network/);
      await page.keyboard.press('Escape');
      assert.ok(await wifi.evaluate(b=>document.activeElement===b));
      await click('settings');
      assert.equal(await wifiPref.getAttribute('aria-pressed'),'true');
      await wifiPref.click();
      assert.equal(await wifiPref.getAttribute('aria-pressed'),'false');
      await click('back');
      assert.equal(await wifi.count(),0);
      await check('wifi-hidden');
      await page.reload();
      assert.equal(await wifi.count(),0);
      await click('static');
      assert.equal(await wifi.count(),0);
      await click('settings');
      await wifiPref.click();
      await click('back');
      assert.ok(await wifi.isVisible());
      await page.reload();
      assert.ok(await wifi.isVisible());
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
          assert.equal(await carTap.count(),0);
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
    // Drive the app timers deterministically across all twenty-four appearances.
    await page.clock.install({time:new Date('2026-01-01T08:00:00Z')});
    await page.clock.pauseAt(new Date('2026-01-01T08:00:10Z'));
    await page.goto(pathToFileURL(path.resolve('dist/QuietDrive.html')).href);
    assert.equal(await theme(),'wagon');
    await check('wagon');assert.equal(await moving(),false);
    await phase(1870,true);await check('wink');await phase(1100,false);
    await verifyWifi();
    const portraits=['doc','luigi','ramone','fillmore','flo'];
    const cars=['flash','storm','king','tow','coast','pearl',...portraits,'wagon'];
    for(const light of [false,true]){
      const suffix=light?'-light':'';
      if(light)await click('brightness');
      await selected('wagon',light);
      await click('theme');await check('garage'+suffix);
      assert.equal(await page.locator('.garage-grid button').count(),cars.length);
      assert.ok(await page.locator('.garage-grid').evaluate(grid=>{
        const bounds=grid.getBoundingClientRect();
        const tiles=Array.from(grid.children,t=>t.getBoundingClientRect());
        return grid.scrollHeight<=grid.clientHeight+1 && tiles.every(b=>b.bottom<=bounds.bottom+1 && b.width>0 && b.height>0);
      }),'all twelve tiles fit inside the picker');
      assert.equal(await page.locator('.garage-grid [aria-pressed=true]').getAttribute('data-do'),'choose-wagon');
      for(const key of cars){
        const id=key+suffix;
        const picker=key==='flash'?'.garage-grid':'#finishes';
        await page.locator(picker+' [data-do=choose-'+key+']').click();
        await selected(key,light);
        await homeLayout();
        if(id!=='wagon')await check(id);
        const gesture=!portraits.includes(key);
        assert.equal(await page.locator('[data-do=replay]').isEnabled(),gesture);
        await phase(949,false);await phase(1,gesture);
        assert.equal(await carTap.count(),Number(gesture));
        if(gesture)await mood(0);
        await phase(2000,false);await phase(2999,false);await phase(1,gesture);
        if(gesture){
          await mood(1);
          // A tap advances immediately, including during an active expression.
          // Verify that each of the five poses draws a different frame.
          const frames=new Set();
          for(const next of [2,3,4,0,1]){
            await carTap.click({timeout:3000});
            await mood(next);
            await phase(940,true);
            frames.add(await expression.evaluate(layer=>{
              const thumb=document.createElement('canvas');
              thumb.width=167;thumb.height=94;
              thumb.getContext('2d').drawImage(layer,0,0,167,94);
              return thumb.toDataURL();
            }));
          }
          assert.equal(frames.size,5,id+' should render five distinct expressions');
        }
        await scenery(id);
        await page.selectOption('#speed','48');
        await homeLayout();
        assert.match(await page.locator('.speed').innerText(),/48/);
        assert.equal(await carTap.count(),0);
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
    await check('ribbon');assert.equal(await carTap.count(),0);await phase(1100,false);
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
    assert.equal(await carTap.count(),0);
    await page.selectOption('#speed','0');await page.waitForSelector('.ticker.moving');
    await click('static');assert.equal(await moving(),false);
    await click('settings');assert.equal(await page.locator('[data-do="pref-Car animation"]').count(),0);
    assert.equal(await shuffleButton.count(),0);
    assert.equal(await expressionTimer.count(),0);
    await updates('Static');
    await recommended('Static');
    await click('checks');await click('close');
    await click('speed');await click('speed-off');
    await click('animated');await click('player');await click('play');await check('player');
    assert.equal(await wifi.count(),0);
    await click('bluetooth');await check('bluetooth');
    assert.equal(await wifi.count(),0);
    const rows=page.locator('.panel .device');
    const devices=async saved=>{
      assert.equal(await page.locator('.panel h2').innerText(),saved?'Saved devices':'Connected now');
      assert.equal(await page.locator('[data-do=saved]').innerText(),saved?'Connected (1)':'Saved (3)');
      assert.deepEqual(await rows.locator('span').allTextContents(),saved?['Connected','Paired','Paired']:['Connected']);
      assert.match(await rows.first().innerText(),/iPhone/);
      assert.ok(await page.locator('.panel').evaluate(p=>p.scrollHeight<=p.clientHeight && p.scrollWidth<=p.clientWidth));
    };
    await devices(false);
    await click('saved');await devices(true);await check('bluetooth-saved');
    await click('saved');await devices(false);
    await click('saved');await click('tab-Devices');await devices(false);
    await click('tab-Contacts');await page.fill('#search','Maya');
    assert.equal(await page.locator('#rows button').count(),1);
    await click('tab-Recents');await click('filter-Missed');assert.equal(await page.locator('#rows button').count(),1);
    await click('tab-Dial pad');await click('digit-8');await click('digit-7');assert.equal(await page.locator('#digits').innerText(),'87');
    await click('dial');await click('close');await click('player');await click('prev');await click('next');
    assert.match(await page.locator('.song h2').innerText(),/Western Ghats/);
    await click('home');await click('theme');await click('mode');await selected('wagon',true);
    await check('light');await click('private');await click('bluetooth');
    assert.equal(await page.locator('.panel .message').innerText(),'No live connection reported by Android. Open Stereo Bluetooth to see the active phone.');
    assert.equal(await rows.count(),0);
    assert.equal(await page.locator('[data-do=saved]').count(),0);
    await click('visible');await devices(false);
    await click('private');
    await click('settings');await check('settings');
    await updates('Animated');
    await recommended('Animated');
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
    // Count the 2-second expression inside each 5-second interval.
    await page.reload();
    await phase(949,false);
    await phase(1,true);
    for(let cycle=0;cycle<2;cycle++){
      await phase(2000,false);
      await phase(2999,false);
      await phase(1,true);
    }
    await click('settings');
    assert.equal(await expressionTimer.locator('span').innerText(),'5 sec');
    await click('expression-timer');
    assert.equal(await expressionTimer.locator('span').innerText(),'3 sec');
    await page.reload();
    await phase(949,false);await phase(1,true);await mood(0);
    await phase(2000,false);await phase(999,false);await phase(1,true);await mood(1);
    await phase(2000,false);
    await carTap.click({position:{x:2,y:2},timeout:3000}); // transparent cutout margin
    assert.equal(await expression.count(),0);
    await carTap.press('Enter');await mood(2);
    await phase(2000,false);await phase(999,false);await phase(1,true);await mood(3);
    await click('settings');await click('expression-timer');
    assert.equal(await expressionTimer.locator('span').innerText(),'5 sec');
    await click('pref-Car animation');await click('back');
    assert.equal(await carTap.count(),0);await phase(6000,false);
    await page.reload();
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
    assert.equal(await carTap.count(),0);
    await phase(10000,false);
    // Shuffle survives reload, resets on a manual choice and changes only idle Home.
    await page.emulateMedia({reducedMotion:'no-preference'});
    await selectShuffle(0,900);
    await click('brightness');await selected('wagon',true);
    await page.reload();
    await page.clock.fastForward(interval-1);await selected('wagon',true);
    await page.clock.runFor(1);
    const shuffled=await theme();
    assert.notEqual(shuffled,'wagon-light');
    assert.ok(shuffled.endsWith('-light'));
    await page.clock.fastForward(interval-10);
    await click('choose-luigi');
    await page.clock.fastForward(interval-1);await selected('luigi',true);
    await click('player');
    await page.clock.fastForward(interval*2);
    assert.ok(await page.locator('.player').isVisible());
    assert.equal(await theme(),'luigi-light');
    await click('home');await page.clock.runFor(999);await selected('luigi',true);
    await page.clock.runFor(1);
    assert.notEqual(await theme(),'luigi-light');
    for(const speed of ['48','-1']){
      await page.selectOption('#speed',speed);
      const parked=await theme();
      await page.clock.fastForward(interval+1);assert.equal(await theme(),parked);
      await page.selectOption('#speed','0');await page.clock.runFor(1000);
      assert.notEqual(await theme(),parked);
    }
    const hiddenTheme=await theme();
    await page.evaluate(()=>{
      Object.defineProperty(document,'hidden',{configurable:true,value:true});
      document.dispatchEvent(new Event('visibilitychange'));
    });
    await page.clock.fastForward(interval*3);assert.equal(await theme(),hiddenTheme);
    await page.evaluate(()=>{
      delete document.hidden;
      document.dispatchEvent(new Event('visibilitychange'));
    });
    await page.clock.runFor(1000);assert.notEqual(await theme(),hiddenTheme);
    const heldTheme=await theme();
    await page.mouse.move(8,8);await page.mouse.down();
    await page.clock.fastForward(interval+1);assert.equal(await theme(),heldTheme);
    await page.mouse.up();await page.clock.runFor(1000);assert.notEqual(await theme(),heldTheme);
    await click('static');
    const stillTheme=await theme();
    await page.clock.fastForward(interval*2);assert.equal(await theme(),stillTheme);
    await click('animated');await selectShuffle(900,0);
    await page.reload();await page.clock.fastForward(interval+10);
    assert.equal(await theme(),stillTheme);

    // Changing intervals discards the previous deadline. Re-selecting or
    // dismissing the current setting must leave its remaining time intact.
    const expectSwap=async ms=>{
      const before=await theme();
      await page.clock.fastForward(ms-1);
      assert.equal(await theme(),before);
      await page.clock.runFor(1);
      assert.notEqual(await theme(),before);
    };
    await selectShuffle(0,30);
    await page.reload();
    await expectSwap(30000);
    await page.clock.fastForward(18000);
    await click('settings');await openShuffle(30);await check('shuffle');
    await page.setViewportSize({width:390,height:844});await check('shuffle-compact');
    await page.keyboard.press('Escape');
    await openShuffle(30);await click('shuffle-30');await click('back');
    await page.setViewportSize({width:1280,height:846});
    await expectSwap(12000);
    await page.clock.fastForward(29000);
    await selectShuffle(30,300);await expectSwap(300000);
    await selectShuffle(300,600);await expectSwap(600000);
    await selectShuffle(600,0);
    const disabled=await theme();
    await page.clock.fastForward(interval*2);assert.equal(await theme(),disabled);

    // Legacy on/off values and unexpected data remain safe after upgrading.
    for(const [raw,current] of [['on',900],['off',0],['-1',0]]){
      await page.evaluate(value=>localStorage.setItem('quietdrive.preview.shuffle',value),raw);
      await page.reload();await click('settings');await openShuffle(current);
      await click('close');await click('back');
      if(current)await expectSwap(interval);
      else {
        const unchanged=await theme();
        await page.clock.fastForward(interval+1);assert.equal(await theme(),unchanged);
      }
    }
    assert.deepEqual(issues,[]);
    console.log('Offline browser checks passed · Wi-Fi visibility, recommended apps, stable, test and reinstall links, connected and saved devices, 12 themes in dark and light, faint scenery, 30 sec / 5 / 10 / 15 min shuffle, Off, legacy preferences and deferral, playback layout, five expressions, direct car taps and 5/3-second intervals, hidden pause, still, marquee, speed, automatic slide, contacts, dial pad, player, private mode, preference memory and reduced motion');
  }catch(e){console.error(issues);throw e}finally{await browser.close()}
})().catch(e=>{console.error(e.stack.slice(0,990));process.exitCode=1});
