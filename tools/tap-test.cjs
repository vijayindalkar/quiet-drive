// Exercise real pointer coordinates on all seven animated cutouts and five still portraits.
const {chromium}=require('playwright');
const path=require('node:path');
const {pathToFileURL}=require('node:url');
const assert=require('node:assert/strict');
const url=name=>pathToFileURL(path.resolve(__dirname,'..',name)).href;
async function main(){
  const browser=await chromium.launch({channel:process.env.CHROME_CHANNEL||'chrome',headless:true});
  try{
    const p=await browser.newPage({viewport:{width:1024,height:600},hasTouch:true});
    const errors=[];
    p.on('pageerror',e=>errors.push(e.message));
    await p.clock.install({time:new Date('2026-03-01T00:00:00Z')});
    await p.clock.pauseAt(new Date('2026-03-01T00:00:01Z'));
    const tick=ms=>p.clock.fastForward(ms);
    await p.goto(url('previews/2.6.10.html'));
    let f=p.mainFrame();
    const act=id=>f.evaluate(id=>document.querySelector('[data-do="'+id+'"]').click(),id);
    const ready=()=>f.evaluate(async()=>{
      await document.querySelector('.poster').decode();
      const from=document.querySelector('.relay img');
      if(from)await from.decode();
    });
    const touch=async(x=.50,y=.52)=>{
      const box=await f.locator('.stage').boundingBox();
      assert(box);
      await p.touchscreen.tap(box.x+x*box.width,box.y+y*box.height);
    };
    const next=()=>f.evaluate(()=>nextMood);
    const count=()=>f.locator('.expression').count();
    const controls=()=>f.locator('.car-tap').count();
    const speed=value=>f.locator('#speed').selectOption(String(value));
    await act('play');await ready();
    for(const car of ['flash','wagon','pearl','tow','coast','storm','king','doc','luigi','ramone','fillmore','flo']){
      await act('choose-'+car);await ready();
      const old=await next();await tick(180);await touch();assert.equal(await next(),old,car+' relay');
      await tick(2000);assert.equal(await count(),0);
      const mobile=!['doc','luigi','ramone','fillmore','flo'].includes(car);
      assert.equal(await controls(),mobile?1:0,car);
      if(mobile){
        // Some cutouts extend under the toolbar. Sample only empty space
        // inside the exposed button, away from the navigation controls.
        const margin=await f.evaluate(()=>{
          const btn=document.querySelector('.car-tap'),box=btn.getBoundingClientRect();
          const poster=document.querySelector('.poster');
          const c=document.createElement('canvas').getContext('2d');
          c.drawImage(poster,0,0,100,100);
          for(const x of [.025,.975,.05,.95]){
            for(const y of [.22,.32,.42,.52,.62,.72]){
              if(document.elementFromPoint(box.x+x*box.width,box.y+y*box.height)===btn &&
                 c.getImageData(100*x,100*y,1,1).data[3]===0)return [x,y];
            }
          }
        });
        assert(margin,car);await touch(...margin);assert.equal(await next(),old,car+' margin');
        for(let i=1;i<=5;i++){
          await touch();assert.equal(await count(),1,car+' tapped');
          assert.equal(await next(),(old+i)%5,car+' mood '+i);
          await tick(54);
        }
        await tick(4945);assert.equal(await count(),0);
        await tick(1);assert.equal(await count(),1,car+' five-second restart');
      }else{
        await touch();await tick(5100);assert.equal(await count(),0,car+' remains stationary');
      }
    }
    console.log('PASS 35 immediate touchscreen gestures, 5 s from last tap, empty margins, transitions and all five stills');
    await act('choose-flash');await ready();await tick(2100);
    await act('settings');await act('expression-timer');await act('back');
    await ready();await touch();assert.equal(await count(),1);
    await tick(2999);assert.equal(await count(),0);
    await tick(1);assert.equal(await count(),1);
    await p.reload();await ready();assert.equal(await f.evaluate(()=>repeatMs),3000);
    await act('static');assert.equal(await controls(),0);
    await act('settings');assert.equal(await f.locator('[data-do=expression-timer]').count(),0);
    await act('back');await act('animated');
    for(const value of [48,-1]){
      await speed(value);await touch();assert.equal(await controls(),0);assert.equal(await count(),0);
    }
    await speed(0);await ready();await f.evaluate(()=>document.querySelector('#race').click());
    await f.waitForSelector('#sprint',{state:'attached',timeout:3000});
    await f.evaluate(()=>document.querySelector('.car-tap').click());
    assert.equal(await count(),0);assert.equal(await f.locator('#sprint').count(),1);
    await p.keyboard.press('Escape');
    await act('settings');await act('pref-Car animation');await act('back');
    await touch();assert.equal(await count(),0);assert.equal(await controls(),0);
    await act('settings');await act('pref-Car animation');await act('back');
    await f.evaluate(()=>{Object.defineProperty(document,'hidden',{configurable:true,value:true});document.dispatchEvent(new Event('visibilitychange'));});
    assert.equal(await controls(),0);await touch();assert.equal(await count(),0);
    await f.evaluate(()=>{delete document.hidden;document.dispatchEvent(new Event('visibilitychange'));});
    await p.emulateMedia({reducedMotion:'reduce'});
    await f.locator('.car-tap').waitFor({state:'detached',timeout:3000});
    await touch();assert.equal(await count(),0);
    await p.emulateMedia({reducedMotion:'no-preference'});
    console.log('PASS 3 s from tap, reload, Still, OBD, race, animation off, hidden and reduced motion');
    await p.evaluate(()=>localStorage.removeItem(expressionKey));
    await p.setViewportSize({width:390,height:844});await p.goto(url('index.html'));
    f=p.frames()[1];await ready();
    await touch();assert.equal(await count(),1);
    await act('settings');await act('expression-timer');await act('shuffle');await act('shuffle-30');
    await p.waitForFunction(()=>localStorage.getItem('quietdrive.preview.expressionMs')==='3000' && localStorage.getItem('quietdrive.preview.shuffle')==='30',null,{polling:20,timeout:2000});
    await p.reload();f=p.frames()[1];await ready();
    assert.deepEqual(await f.evaluate(()=>[repeatMs,shuffleSeconds]),[3000,30]);
    await touch();assert.equal(await count(),1);
    assert.deepEqual(errors,[]);
    console.log('PASS portrait tap and simultaneous shuffle and expression timer persistence in the archive');
  }finally{await browser.close();}
}
main().catch(e=>{console.error(e);process.exitCode=1;});
