// Reusable motion asset for previews. Android draws the same gesture from one WebP.
const fs=require('node:fs'),path=require('node:path'),{execFileSync:run}=require('node:child_process');
const {chromium}=require(process.env.PLAYWRIGHT||'playwright');
process.chdir(path.resolve(__dirname,'..'));
const {rect:[x,y],step}=JSON.parse(fs.readFileSync('build/preview/themes.json','utf8')).find(t=>t.id==='wagon');
const dir='build/character';
fs.mkdirSync(dir,{recursive:true});
const load=file=>'data:image/webp;base64,'+fs.readFileSync(file).toString('base64');
(async()=>{
  const browser=await chromium.launch({channel:'chrome',headless:true});
  try{
    const page=await browser.newPage();
    await page.evaluate(async url=>{
      const art=new Image();art.src=url;await art.decode();
      const layer=Object.assign(document.createElement('canvas'),{width:art.width,height:art.height});
      const ctx=layer.getContext('2d');
      const stage=Object.assign(document.createElement('canvas'),{width:1280,height:720});
      const scene=stage.getContext('2d');scene.imageSmoothingQuality='high';
      const floor=scene.createRadialGradient(739,412,20,739,412,676);
      floor.addColorStop(0,'#1c755d');floor.addColorStop(.56,'#0b362e');floor.addColorStop(1,'#030f11');
      window.render=async ([overlay,x,y])=>{
        ctx.clearRect(0,0,art.width,art.height);ctx.drawImage(art,0,0);
        if(overlay){
          const lid=new Image();lid.src=overlay;await lid.decode();ctx.drawImage(lid,x,y);
        }
        scene.fillStyle=floor;scene.fillRect(0,0,1280,720);
        scene.drawImage(layer,82,46,1116,628);
        return [layer.toDataURL(),stage.toDataURL()];
      }
    },load('assets/garage/wagon.webp'));
    const frames=[[950,-1],...Array.from({length:20},(_,i)=>[step,i]),[9050-20*step,-1]];
    for(let i=-1;i<20;i++){
      const overlay=i<0?'':load('assets/garage/wagon/'+String(i).padStart(3,'0')+'.webp');
      const result=await page.evaluate(params=>render(params),[overlay,x,y]);
      result.forEach((url,v)=>fs.writeFileSync(dir+'/'+v+'_'+i+'.png',Buffer.from(url.split(',')[1],'base64')));
    }
    const list=frames.flatMap(([ms,i])=>['-d',String(ms),dir+'/0_'+i+'.png']);
    run('img2webp',['-min_size','-loop','0','-lossy','-q','93','-m','5',...list,'-o','dist/WagonR-Sport.webp']);
    const order=frames.map(([ms,i])=>"file '1_"+i+".png'\noption framerate 1000\nduration "+(ms/1000).toFixed(3)).join('\n');
    fs.writeFileSync(dir+'/order.txt',order+"\nfile '1_-1.png'\noption framerate 1000\n");
    run('ffmpeg',['-nostdin','-loglevel','error','-y','-f','concat','-safe','0','-i',dir+'/order.txt',
      '-vf','fps=60,scale=out_color_matrix=bt709,format=yuv420p','-frames:v','600','-an','-colorspace','bt709',
      '-color_primaries','bt709','-color_trc','bt709','-c:v','libx264','-crf','14','-movflags','+faststart','dist/WagonR-Sport.mp4']);
  }finally{await browser.close()}
})().catch(err=>{console.error(err);process.exitCode=1});
