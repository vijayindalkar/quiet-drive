// Observe simulated report requests without changing their production delays.
const {chromium}=require('playwright');
const path=require('node:path');
const {pathToFileURL}=require('node:url');
const assert=require('node:assert/strict');
async function main(){
  const browser=await chromium.launch({channel:process.env.CHROME_CHANNEL||'chrome',headless:true});
  try{
    const page=await browser.newPage({viewport:{width:1024,height:600}});
    const errors=[];
    page.on('pageerror',e=>errors.push(e.message));
    page.on('request',r=>{if(/^https?:/.test(r.url()))errors.push(r.url());});
    await page.clock.install({time:new Date('2026-03-01T00:00:00Z')});
    await page.clock.pauseAt(new Date('2026-03-01T00:00:01Z'));
    const tick=ms=>page.clock.fastForward(ms);
    await page.goto(pathToFileURL(path.resolve(__dirname,'../previews/2.6.10.html')).href);
    const act=id=>page.evaluate(id=>document.querySelector('[data-do="'+id+'"]').click(),id);
    const title=()=>page.locator('.song h2,.track-label h2').first().textContent();
    const count=()=>page.evaluate(()=>window.requests.length);
    const read=async()=>{
      const n=await count();await tick(1499);assert.equal(await count(),n);await tick(1);assert.equal(await count(),n+1);
    };
    await page.evaluate(()=>{
      const receive=receiveSample;
      window.requests=[];
      window.receiveSample=()=>{window.requests.push([state.track,performance.now()]);receive();};
    });
    await act('player');await act('play');await act('details');
    assert.equal(await page.locator('[data-do=skip-titles]').count(),0);
    await act('link');assert.match(await page.locator('.message').textContent(),/Other apps may receive/);
    await act('link-now');await act('details');
    assert.equal(await page.locator('[data-do=skip-titles]').getAttribute('aria-pressed'),'true');
    assert.equal(await page.locator('[data-do=auto-titles]').getAttribute('aria-pressed'),'false');
    await act('close');await act('play');await tick(2300);await act('play');await tick(2500);
    assert.equal(await count(),0);
    await act('next');await read();assert.match(await title(),/^Western Ghats/);
    assert.equal(await page.evaluate(()=>!!scrollTitle),true,'delayed long title scrolls');

    await act('prev');assert.equal(await title(),'Bluetooth music');
    assert.equal(await page.evaluate(()=>!!scrollTitle),false,'old scroll removed on skip');
    await read();assert.equal(await title(),'Night Drive');
    await act('home');await act('prev');assert.equal(await title(),'Bluetooth');await read();assert.equal(await title(),'Quiet Corners');
    await act('next');await read();assert.equal(await title(),'Night Drive');
    await tick(30000);assert.equal(await count(),4);assert.equal(await title(),'Bluetooth');
    console.log('PASS verified opt-in disclosure, default skip refresh on, Auto off, both controls on both surfaces, no play/pause refresh or repeated fetch');
    for(const [key,track] of [['next',1],['prev',0],['prev',2],['next',0],['next',1]]){
      await act(key);assert.equal(await page.evaluate(()=>state.track),track);
      await tick(320);await act(track===0?'player':'home');
    }
    await tick(1179);assert.equal(await count(),4);await tick(1);assert.equal(await count(),5);
    assert.match(await title(),/^Western Ghats/);
    assert.deepEqual(await page.evaluate(()=>window.requests.map(x=>x[0])),[1,0,2,0,1]);
    for(const action of ['settings','private','hidden','unlink']){
      await act('next');
      if(action==='hidden'){
        await page.evaluate(()=>{Object.defineProperty(document,'hidden',{configurable:true,value:true});document.dispatchEvent(new Event('visibilitychange'));});
        await tick(1700);
        await page.evaluate(()=>{delete document.hidden;document.dispatchEvent(new Event('visibilitychange'));});
      }else if(action==='unlink'){
        await act('player');await act('details');await act('link');
      }else{
        await act(action);await tick(1700);await act(action==='private'?'visible':'back');
      }
      await tick(2000);assert.equal(await count(),5);
    }
    console.log('PASS rapid alternating commands across screens, one final read, hidden, Settings, private and unlink cancellation');
    await act('link');await act('link-now');await act('details');await act('skip-titles');await act('close');
    await act('next');await tick(12000);assert.equal(await count(),5);
    await act('details');await act('auto-titles');await act('allow-auto');await act('close');await read();
    await tick(6000);await act('prev');assert.equal(await title(),'Bluetooth music');
    await tick(3999);assert.equal(await count(),6);await tick(1);assert.equal(await count(),7);
    await act('details');await act('skip-titles');await act('close');await read();
    await tick(9500);await act('next');await tick(900);await act('next');await read();assert.equal(await count(),9);
    await tick(9999);assert.equal(await count(),9);await tick(1);assert.equal(await count(),10);
    await act('details');await act('auto-titles');await act('close');
    await page.evaluate(()=>state.session=false);
    await act('prev');await tick(1500);await tick(61000);assert.equal(await count(),11);
    assert.equal(await title(),'Bluetooth music');assert.deepEqual(errors,[]);
    console.log('PASS both off, independent periodic deadline with skip refresh disabled, coalesced restart with both on and no retry after missing title');
  }finally{await browser.close();}
}
main().catch(e=>{console.error(e);process.exitCode=1;});
