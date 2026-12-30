// Real standalone and sandboxed previews with a virtual clock. No shortened timers.
const {chromium}=require('playwright');
const path=require('node:path');
const {pathToFileURL}=require('node:url');
const assert=require('node:assert/strict');
const url=name=>pathToFileURL(path.resolve(__dirname,'..',name)).href;
const choices=new Map([[30,'30 sec'],[300,'5 min'],[600,'10 min'],[900,'15 min'],[0,'Off']]);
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
    await page.goto(url('previews/2.6.10.html'));
    let f=page.mainFrame();
    const tap=id=>f.evaluate(id=>document.querySelector('[data-do="'+id+'"]').click(),id);
    const car=()=>f.evaluate(()=>theme.key);
    const remaining=()=>f.evaluate(()=>shuffleDue-performance.now());
    const speed=value=>f.locator('#speed').selectOption(String(value));
    const setting=async n=>assert.equal(await f.locator('[data-do=shuffle] span').textContent(),choices.get(n));
    const picker=async n=>{
      await tap('shuffle');
      assert.deepEqual(await f.locator('.shuffle-options button').evaluateAll(nodes=>nodes.map(b=>b.dataset.do)),
        [...choices.keys()].map(s=>'shuffle-'+s));
      assert.equal(await f.locator('.shuffle-options [aria-pressed=true]').getAttribute('data-do'),'shuffle-'+n);
      assert(await f.locator('.shuffle-picker,.shuffle-options,.shuffle-options button').evaluateAll(nodes=>
        nodes.length===7 && nodes.every(n=>n.scrollHeight<=n.clientHeight+1 && n.scrollWidth<=n.clientWidth+1)));
    };
    const choose=async n=>{
      await tap('shuffle-'+n);await setting(n);
      assert.equal(await f.locator('.shuffle-picker').count(),0);
      await tap('back');
    };
    const set=async n=>{await tap('settings');await tap('shuffle');await choose(n);};
    const due=async n=>{
      const old=await car();
      await tick(n-1);assert.equal(await car(),old);
      await tick(1);assert.notEqual(await car(),old);
    };
    await tap('settings');await setting(0);await picker(0);await tap('close');await setting(0);await tap('back');
    for(const stored of ['on','off','999','0.5','300s']){
      await page.evaluate(v=>localStorage.setItem(shuffleKey,v),stored);
      await page.reload();await tap('settings');await setting(stored==='on'?900:0);await tap('back');
    }
    let current=0;
    for(const n of choices.keys()){
      await tap('settings');await picker(current);await choose(n);
      assert.equal(await f.evaluate(()=>localStorage.getItem(shuffleKey)),String(n));
      await page.reload();await tap('play');
      await tap('settings');await setting(n);await picker(n);await tap('close');await tap('back');
      if(n){
        assert.equal(await remaining(),n*1000);await due(n*1000);
        assert.equal(await remaining(),n*1000);
      }else{
        const old=await car();await tick(1800000);assert.equal(await car(),old);
      }
      current=n;
    }
    console.log('PASS all timer deadlines, selection, Back, standalone reload, old on/off, invalid values, Off');
    await set(30);await tick(29000);await set(300);await due(300000);
    await set(30);await tick(29000);await set(0);
    const idle=await car();await tick(91000);assert.equal(await car(),idle);
    await set(30);await tap('static');await tap('settings');
    assert.equal(await f.locator('[data-do=shuffle]').count(),0);
    await tap('back');await tick(91000);assert.equal(await car(),idle);
    await tap('animated');await due(30000);
    for(const reason of ['48','-1','touch','settings']){
      const before=await car();
      if(reason==='touch')await page.mouse.down();
      else if(reason==='settings')await tap('settings');
      else await speed(reason);
      await tick(91000);assert.equal(await car(),before);
      if(reason==='touch')await page.mouse.up();
      else if(reason==='settings')await tap('back');
      else await speed(0);
      await due(1000);assert.equal(await remaining(),30000);
    }
    console.log('PASS timer reset, cancellation, Still, re-enable, moving/unknown OBD, touch and Settings deferral');
    await page.setViewportSize({width:390,height:844});
    await page.goto(url('index.html'));
    for(const n of [30,300,600,900,0]){
      f=page.frames()[1];await set(n);
      await page.waitForFunction(n=>localStorage.getItem('quietdrive.preview.shuffle')===String(n),n,{polling:10,timeout:2000});
      await page.reload();f=page.frames()[1];await tap('settings');await setting(n);await picker(n);
      await tap('close');await tap('back');
    }
    assert.deepEqual(errors,[]);
    console.log('PASS embedded timer persistence, selection and layout at mobile width without network requests');
  }finally{await browser.close();}
}
main().catch(e=>{console.error(e);process.exitCode=1;});
