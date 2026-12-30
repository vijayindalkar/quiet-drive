// Run after ./preview.sh --still to compare each theme in dark and light mode.
const {chromium}=require(process.env.PLAYWRIGHT||'playwright');
const fs=require('node:fs'),path=require('node:path'),assert=require('node:assert/strict');
process.chdir(path.resolve(__dirname,'..'));

const places={
  wagon:'Radiator Springs tire shop',
  flash:'Monza pit straight',
  storm:'Simulator tunnel',
  king:'Banked speedway',
  tow:'Mater’s salvage yard',
  coast:'Firewall Falls',
  pearl:'Night race finish',
  doc:'Dirt oval',
  luigi:'Tire shop',
  ramone:'Body shop',
  fillmore:'Desert dome',
  flo:'V8 Café'
};
const themes=JSON.parse(fs.readFileSync('build/preview/themes.json','utf8'));
const byId=new Map(themes.map(t=>[t.id,t]));
const pairs=Object.keys(places).flatMap(key=>{
  const dark=byId.get(key),light=byId.get(key+'-light');
  assert.ok(dark && !dark.light && light && light.light, 'Missing mode for '+key);
  assert.equal(dark.key,key);
  assert.equal(light.key,key);
  assert.equal(light.name,dark.name);
  return [dark,light];
});
assert.equal(pairs.length,themes.length);
function luminance(hex){
  return hex.slice(1).match(/../g).reduce((sum,v,i)=>{
    const c=parseInt(v,16)/255;
    return sum+[.2126,.7152,.0722][i]*(c<=.04045?c/12.92:((c+.055)/1.055)**2.4);
  },0);
}
const contrast=(a,b)=>{
  const x=luminance(a),y=luminance(b);
  return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);
};
for(const t of pairs){
  const tab=contrast(t.accent,t.tab), play=contrast(t.accent,t.play);
  assert.ok(tab>=4.5 && play>=4.5,t.id+' active tab or primary control contrast is low');
  console.log(t.id,tab.toFixed(2),play.toFixed(2));
}
const uri=(type,file)=>'data:'+type+';base64,'+fs.readFileSync(file).toString('base64');
const output='dist/QuietDrive-Scenes.png';

(async()=>{
  const browser=await chromium.launch({channel:'chrome',headless:true});
  try{
    const page=await browser.newPage({viewport:{width:1352,height:720},offline:true});
    await page.setContent(`<!doctype html><meta charset="utf-8"><style>
      @font-face{font-family:Manrope;src:url("${uri('font/ttf','assets/Manrope.ttf')}");font-weight:200 800}
      body{margin:0;padding:24px 24px 8px;display:grid;grid-template-columns:640px 640px;
        gap:8px 24px;background:#101115;color:#f9fafc;font:500 16px/24px Manrope}
      figure{margin:0}
      img{width:640px;height:360px;display:block;border-radius:8px}
      figcaption{display:flex;align-items:center;gap:16px;height:56px;padding:0 8px;color:#bfc3ce}
      strong{font-size:20px;font-weight:750;color:#f9fafc}
      i{width:8px;height:16px;transform:skewX(-24deg);background:var(--primary);
        box-shadow:12px 0 var(--secondary);margin-right:12px}
      span{margin-left:auto}
    </style>`+pairs.map(t=>`
      <figure style="--primary:${t.light?t.base:t.accent};--secondary:${t.accent2}">
        <img alt="${t.name} Home in ${t.light?'light':'dark'} mode" src="${uri('image/png','build/preview/demo-'+t.id+'.png')}">
        <figcaption><i></i><strong>${t.name}</strong>${t.light?'Light':'Dark'}
          <span>${t.id==='pearl-light'?'Porto Corsa waterfront':places[t.key]}</span></figcaption>
      </figure>`).join(''));
    await page.evaluate(async()=>{
      await document.fonts.ready;
      for(const img of document.images){
        await img.decode();
        if(img.naturalWidth!==1280||img.naturalHeight!==720)throw Error('Check dimensions for '+img.alt);
      }
    });
    await page.screenshot({path:output,fullPage:true});
    console.log(output,themes.length,'Home screens');
  }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exitCode=1});
