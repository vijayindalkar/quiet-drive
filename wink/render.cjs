const fs=require('node:fs'),path=require('node:path');
const {chromium}=require(process.env.PLAYWRIGHT||'playwright');
process.chdir(path.resolve(__dirname,'..'));
const source=process.env.REFERENCE||'../media/wagonr/current.png';
const dir='build/wink';
const save=(p,data)=>fs.writeFileSync(p,Buffer.from(data.split(',')[1],'base64'));
async function main(){
  for(const d of [dir,'assets/wink','dist'])fs.mkdirSync(d,{recursive:true});
  const browser=await chromium.launch({channel:'chrome',headless:true});
  try{
    const page=await browser.newPage({viewport:{width:1672,height:941}});
    page.on('console',msg=>{if(msg.type()==='error')console.error(msg.text().slice(0,300))});
    await page.addScriptTag({path:'wink/animate.js'});
    await page.evaluate(async(src)=>{
      const image=new Image();image.src=src;await image.decode();
      if(image.width!==1672||image.height!==941)throw Error('Expected the 1672 × 941 racing image');
      const render=winkMovie(image);
      const out=Object.assign(document.createElement('canvas'),{width:836,height:470});
      const c=out.getContext('2d');c.imageSmoothingQuality='high';
      const eye=Object.assign(document.createElement('canvas'),{width:164,height:72});
      window.frame=(t,check)=>{
        const shot=render(t);
        c.clearRect(0,0,836,470);c.drawImage(dashboardLayer(shot),0,0,1672,940,0,0,836,470);
        eye.getContext('2d').drawImage(out,360,176,164,72,0,0,164,72);
        return {home:t===0?out.toDataURL():null,patch:eye.toDataURL(),shot:check?shot.toDataURL():null,base:t===0?out.toDataURL('image/webp',.952):null,
          eye:eye.toDataURL('image/webp',.965)};
      };
    },'data:image/png;base64,'+fs.readFileSync(source).toString('base64'));
    const curve=t=>{t=Math.min(1,Math.max(0,t));return t*t*(3-2*t)};
    const idx=i=>String(i).padStart(3,'0');
    const n=20;
    let initial;
    for(let i=-1;i<n;i++){
      let t=i<0?0:curve((i+.5)/6)*curve((n-.5-i)/8);
      const frame=await page.evaluate(t=>window.frame(t,true),t);
      if(i<0){
        initial=frame.shot;
        save('assets/drive.webp',frame.base);save(dir+'/base.png',frame.home);
        save(dir+'/idle.png',initial);
      }else{
        save('assets/wink/'+idx(i)+'.webp',frame.eye);
        save(dir+'/eye'+idx(i)+'.png',frame.patch);
        save(dir+'/frame'+idx(i)+'.png',frame.shot);
      }
    }
    const {execFileSync}=require('node:child_process');
    const list=['-d','960',dir+'/idle.png',...Array.from({length:n},(_,i)=>['-d','40',dir+'/frame'+idx(i)+'.png']).flat(),'-d','1440',dir+'/idle.png'];
    execFileSync('img2webp',['-min_size','-loop','0','-lossy','-q','92','-m','5',...list,'-o','dist/WagonR-Wink.webp']);
    const order=Array.from({length:80},(_,i)=>i>=24&&i<44?'frame'+idx(i-24)+'.png':'idle.png');
    fs.writeFileSync(dir+'/order.txt',order.map(f=>"file '"+f+"'\nduration 0.04").join('\n')+'\n');
    execFileSync('ffmpeg',['-loglevel','error','-y','-f','concat','-safe','1','-i',dir+'/order.txt','-vf','pad=iw:ih+1:0:0:color=white,scale=out_color_matrix=bt709','-colorspace','bt709','-color_primaries','bt709','-color_trc','bt709','-c:v','libx264','-crf','14','-preset','slow','-r','25','-pix_fmt','yuv420p','-movflags','+faststart','-an','dist/WagonR-Wink.mp4']);
  }finally{await browser.close()}
}
main().catch(e=>{console.error(e);process.exitCode=1});
