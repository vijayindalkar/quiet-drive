// Real Chromium timelines advanced with a virtual clock, without changing
// the 15-minute production deadline or dispatching custom drive-in events.
const assert=require('node:assert/strict');
const path=require('node:path');
const {pathToFileURL}=require('node:url');
const {chromium}=require('playwright');

const direction={flash:-1,wagon:-1,pearl:-1,tow:-1,coast:1,storm:1,king:1};
const mobile=Object.keys(direction);
const stationary=['doc','luigi','ramone','fillmore','flo'];
const all=mobile.concat(stationary);
// Walk every directed edge once, each selection starting at the previous car.
function circuit(){
  const exits=new Map(all.map(a=>[a,all.filter(b=>b!==a)]));
  const stack=['flash'],order=[];
  while(stack.length){
    const next=exits.get(stack.at(-1)).pop();
    if(next)stack.push(next);else order.push(stack.pop());
  }
  assert.equal(new Set(order.slice(1).map((b,i)=>order[i]+'>'+b)).size,132);
  return order;
}
async function main(){
  const browser=await chromium.launch({channel:process.env.CHROME_CHANNEL||'chrome',headless:true});
  try{
    const errors=[];
    const page=await browser.newPage({viewport:{width:1280,height:900}});
    page.on('pageerror',e=>errors.push(e.message));
    page.on('console',e=>{if(e.type()==='error')errors.push(e.text().slice(0,140));});
    await page.clock.install({time:new Date('2026-03-01T00:00:00Z')});
    await page.clock.pauseAt(new Date('2026-03-01T00:00:01Z'));
    await page.goto(pathToFileURL(path.resolve(__dirname,'../previews/2.6.9.html')).href);
    const tick=ms=>page.clock.fastForward(ms);
    const action=id=>page.evaluate(id=>document.querySelector('[data-do="'+id+'"]').click(),id);
    const ready=()=>page.evaluate(async()=>{
      await document.querySelector('.poster').decode();
      const from=document.querySelector('.relay:not([data-phase])>img');
      if(from)await from.decode();
    });
    const choose=async key=>{await action('choose-'+key);await ready();};
    const phase=()=>page.evaluate(()=>{
      const lane=document.querySelector('.relay');
      if(!lane)return null;
      const el=lane.firstElementChild;
      return {car:lane.dataset.car,phase:lane.dataset.phase,node:el.tagName,
        x:el.getBoundingClientRect().left,scroll:el.style.transform,mask:el.style.clipPath,
        clip:lane.style.clipPath,flag:!!lane.querySelector('.flag'),
        parked:getComputedStyle(document.querySelector('.poster')).visibility};
    });
    const parked=async()=>{
      assert.equal(await phase(),null);
      assert.equal(await page.locator('.poster').isVisible(),true);
    };
    const snapshot=async(car,side,delay)=>{
      await tick(delay);
      const info=await phase();
      assert(info,car+' '+side+' missing');
      assert.equal(info.phase,side);
      assert.equal(info.car,car);
      assert.equal(info.parked,'hidden');
      assert.equal(info.node,direction[car]?'CANVAS':'IMG');
      assert.equal(info.flag,!direction[car]);
      if(info.flag)assert(info.clip.startsWith('inset('));
      return info;
    };
    const checkSide=async(car,side)=>{
      const a=await snapshot(car,side,112),b=await snapshot(car,side,236);
      if(direction[car])assert((b.x-a.x)*direction[car]>10,car+' moves nose first');
      else{
        assert.equal(a.x,b.x);assert.equal(a.scroll,'');assert.equal(b.scroll,'');
        assert.notEqual(a.mask,b.mask);
      }
    };
    const key=()=>page.evaluate(()=>theme.key);
    assert.equal(await key(),'flash');
    await action('play'); // Hold the track fixed during simulated hours.
    const order=circuit();
    for(const timed of [false,true]){
      if(timed){
        await action('brightness');await parked();
        await action('settings');await action('shuffle');await action('shuffle-900');await action('back');
      }
      for(const [i,to] of order.slice(1).entries()){
        const from=order[i];
        assert.equal(await key(),from);
        if(timed){
          const remaining=await page.evaluate(to=>{
            const choices=themes.filter(t=>t.key!==theme.key);
            Math.random=()=>(choices.findIndex(t=>t.key===to)+.5)/choices.length;
            return shuffleDue-performance.now();
          },to);
          assert(remaining>897000 && remaining<=900000);
          await tick(remaining-1);
          assert.equal(await key(),from);
          await tick(1);
          await ready();
        }else await choose(to);
        assert.equal(await key(),to);
        await checkSide(from,'exit');
        await tick((direction[from]?760:480)-348);
        await checkSide(to,'entry');
        await tick((direction[to]?1240:480)-348+24);
        await parked();
        assert.deepEqual(errors,[]);
      }
      console.log('PASS 132 directed '+(timed?'15-minute light shuffle':'manual dark')+' changes, both phases, direction, stationary masks and restoration');
    }
    await action('settings');await action('shuffle');await action('shuffle-0');await action('back');
    await page.evaluate(()=>{
      const render=window.drawCar;
      window.samples=[];
      window.drawCar=function(c,img,key,mood,t){
        if(!t)window.samples.push([key,mood,performance.now()]);
        render(c,img,key,mood,t);
      };
    });
    for(const car of all){
      const old=await key();
      await choose(car);
      await tick(old===car?1524:(direction[old]?760:480)+(direction[car]?1240:480)+24);
      await parked();
      const active=()=>page.locator('.expression').count();
      await tick(949);assert.equal(await active(),0);
      if(!direction[car]){
        await tick(11000);assert.equal(await active(),0);continue;
      }
      await tick(1);
      for(let mood=0;mood<5;mood++){
        assert.equal(await active(),1);
        const latest=await page.evaluate(()=>window.samples.at(-1));
        assert.deepEqual(latest.slice(0,2),[car,mood]);
        await tick(925);
        assert.equal(await active(),1);
        await tick(1100);assert.equal(await active(),0);
        if(mood<4)await tick(7975);
      }
    }
    const records=await page.evaluate(()=>window.samples);
    assert.equal(records.length,35);
    records.forEach(([k,m,t],i)=>{if(m)assert.equal(t-records[i-1][2],10000,k);});
    console.log('PASS 35 gestures, 950 ms post-roll delay, 2 s performances, 10 s cadence and no gestures on five stills');
    for(const car of mobile){
      await choose(car);await tick(2120);
      await action('replay');await ready();await checkSide(car,'entry');
      await tick(1180);await parked();
    }
    await choose('tow');await tick(200);await page.keyboard.press('Escape');await parked();
    await choose('king');await action('player');assert.equal(await phase(),null);
    await action('home');await action('theme');await page.evaluate(()=>document.querySelector('.garage [data-do=choose-flash]').click());await ready();
    await checkSide('king','exit');
    await page.evaluate(()=>document.querySelector('#race').click());
    assert.equal(await phase(),null);
    await page.waitForSelector('#sprint',{state:'attached',timeout:3000});
    await page.keyboard.press('Escape');await parked();
    await choose('coast');await action('play');await parked();
    const initial=await page.evaluate(()=>state.time);
    await choose('wagon');await tick(1010);
    assert((await page.evaluate(()=>state.time))>initial);
    await action('next');await parked();
    for(const v of ['-1','48']){
      await choose('storm');await page.locator('#speed').selectOption(v);await parked();
      await choose('wagon');await parked();
      await page.locator('#speed').selectOption('0');
    }
    // Chromium can dispatch the preference change after emulateMedia resolves.
    // Consume it before starting another transition that it would rightly stop.
    const motion=async reducedMotion=>{
      await page.evaluate(()=>{
        window.motionChanged=new Promise(resolve=>reduced.addEventListener('change',()=>resolve(),{once:true}));
      });
      await page.emulateMedia({reducedMotion});
      await page.evaluate(()=>window.motionChanged);
    };
    await choose('storm');await motion('reduce');
    await tick(35);await parked();
    await choose('flash');await parked();
    await motion('no-preference');
    await action('static');await choose('storm');await parked();await action('animated');
    // A race overlapping the deadline must defer the change, then rearm
    // exactly one second after the race ends. Exercise a hidden tab too.
    await action('play');
    await action('settings');await action('shuffle');await action('shuffle-30');await action('back');
    const current=await key();
    await tick(29000);
    await page.evaluate(()=>document.querySelector('#race').click());
    await page.waitForSelector('#sprint',{state:'attached',timeout:3000});
    // A point just beyond the far edge of the slanted checker at y=295
    // must change from asphalt to the pink tongue as McQueen leans in.
    const reached=()=>page.locator('#sprint').evaluate(canvas=>{
      const u=Math.min(canvas.height/320,canvas.width/858);
      const [r,g,b]=canvas.getContext('2d').getImageData(canvas.width/2-73*u,295*u,1,1).data;
      return r>150 && r-g>64 && b>70;
    });
    await tick(940);assert.equal(await reached(),false);
    await tick(485);assert.equal(await reached(),true);
    await tick(75);
    assert.equal(await key(),current);
    assert.equal(await phase(),null);
    await page.keyboard.press('Escape');
    await tick(999);assert.equal(await key(),current);
    await tick(1);await ready();assert.notEqual(await key(),current);
    assert.equal((await phase()).phase,'exit');
    await page.evaluate(()=>{
      Object.defineProperty(document,'hidden',{configurable:true,value:true});
      document.dispatchEvent(new Event('visibilitychange'));
    });
    await parked();
    const hiddenCar=await key();
    await tick(91000);assert.equal(await key(),hiddenCar);await parked();
    await page.evaluate(()=>{
      delete document.hidden;
      document.dispatchEvent(new Event('visibilitychange'));
    });
    await tick(999);assert.equal(await key(),hiddenCar);
    await tick(1);await ready();assert.notEqual(await key(),hiddenCar);
    assert.equal((await phase()).phase,'exit');
    console.log('PASS hidden tab and race each defer one overdue shuffle until Home is eligible');
    await action('settings');await action('pref-Car animation');await action('back');
    await choose('flash');await parked();
    assert.deepEqual(errors,[]);
    console.log('PASS replay, garage choice, Escape, player, race, transport, speed, reduced motion, Still and animation setting');
  }finally{await browser.close();}
}
main().catch(e=>{console.error(e);process.exitCode=1;});
