const fs=require('node:fs'),path=require('node:path');
const {chromium}=require(process.env.PLAYWRIGHT||'playwright');
process.chdir(path.resolve(__dirname,'..'));
const src=process.env.GARAGE||'../media/garage';
const dest='assets/garage';
const webp=(p,data)=>fs.writeFileSync(p,Buffer.from(data.split(',')[1],'base64'));
(async()=>{
 const browser=await chromium.launch({channel:'chrome',headless:true});
 try{
  const page=await browser.newPage();
  for(const f of ['animate','tow','garage'])await page.addScriptTag({path:'wink/'+f+'.js'});
  const rigs=await page.evaluate(()=>window.config=rigs);
  for(const key of Object.keys(rigs)){
    const dir=dest+'/'+key;
    fs.mkdirSync(dir,{recursive:true});
    const png=fs.readFileSync(src+'/'+key+'.png');
    await page.evaluate(async([key,data])=>{
      const source=new Image();source.src=data;await source.decode();
      window.shot=garageMovie(key,source);
    },[key,'data:image/png;base64,'+png.toString('base64')]);
    for(let i=-1;i<(rigs[key].mirror?10:20);i++){
      const frame=await page.evaluate(i=>shot(i),i);
      webp(i<0?dir+'.webp':dir+'/'+String(i).padStart(3,'0')+'.webp',frame);
    }
    console.log(key,rigs[key].rect);
  }
 }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exitCode=1});

