/* Quiet Drive · Flash Red and WagonR. Vehicle origin is 836 × 470.
 * Each visible wheel is a separately projected disk. The chassis moves on
 * the suspension above fixed contact patches. No changes to the source art.
 */
(() => {
  'use strict';
  // A short on-demand sprint. The wheel sample tables are built only for
  // the selected run and become collectible with the two decoded images.
  const W=836,H=470,TAU=2*Math.PI,cache=new WeakMap();
  // Axle centre and ellipse of the rim lip, camera shear, off-axis hub,
  // arch and tire silhouette. Axles share one physical rolling radius.
  const rigs={
    flash:{
      pivot:[569,300],radius:93.2,
      wheels:[
        {x:418.1,y:296.8,rx:50.1,ry:60.25,shear:.031,h:-.066,
          arch:'M337 368C349 358 355 339 361 309C370 257 380 219 409 206C439 191 476 210 488 254C497 284 497 319 487 339L469 370L463 375L452 391L409 399L368 395L343 381Z'},
        {x:734.5,y:298.5,rx:26.5,ry:50.5,shear:.022,h:-.03,
          arch:'M660 360L679 354C688 348 688 310 695 276Q706 214 737 210Q764 208 772 273L774 299L773 334L757 377L728 386L679 382Z'}
      ]
    },
    wagon:{
      pivot:[583,355],radius:82,
      wheels:[
        {x:483.1,y:361.0,rx:48.3,ry:67.9,shear:.052,h:-.078,
          arch:'M424 411C423 391 432 328 447 305C459 283 474 273 490 272C518 270 534 307 538 351L543 399L534 413L538 447L485 456L371 454L376 429L425 429Z'},
        {x:754.8,y:347.2,rx:30.25,ry:61.05,shear:.038,h:-.145,
          arch:'M695 373C696 348 711 295 726 278C743 256 769 259 781 291L791 328L794 390L782 430L687 435L672 400L699 399Z'}
      ]
    }
  };
  const surface=(w,h,read=false)=>{
    const cv=document.createElement('canvas');cv.width=w;cv.height=h;
    return cv.getContext('2d',{willReadFrequently:read});
  };
  const sat=x=>Math.min(1,Math.max(0,x));
  const smooth=x=>(x=sat(x),x*x*(3-2*x));
  function bodyTransform(c,key,ride){
    if(!ride)return;
    const [x,y]=rigs[key].pivot;
    c.translate(x,y+(ride.heave||0));c.rotate(ride.pitch||0);c.translate(-x,-y);
  }
  function prepare(img,key){
    const spec=rigs[key],body=surface(W,H,true),feet=surface(W,H);
    body.drawImage(img,0,0,W,H);
    const src=body.getImageData(0,0,W,H),buf=src.data;
    // Remove the low-alpha cyan matte on the white car, keeping edge AA.
    if(key==='wagon'){
      for(let p=3;p<buf.length;p+=4){
        if(buf[p]<240 && (p<408*W*4 || buf[p-1]>80 || buf[p-2]>80))
          buf[p]=Math.round(255*smooth((buf[p]-50)/192));
      }
      body.putImageData(src,0,0);
    }
    if(key==='flash'){
      // Hide the original ink at the very edge of the far rear tire.
      // The moving text uses the opposite side of the tire as its source.
      for(let y=231;y<365;y++)for(let x=740;x<774;x++){
        const r=Math.hypot((x-734.5-(y-298.5)*.022)/26.5,(y-298.5)/50.5);
        const p=4*(y*W+x);
        if(r>1.08&&r<1.51&&buf[p+2]>60&&buf[p]-buf[p+2]<55){
          buf[p]=42;buf[p+1]=38;buf[p+2]=37;
        }
      }
    }
    // Fixed shadows and tire patches. The shells share the original arch
    // cut line. A short dark extension fills the gap exposed by suspension.
    const arch=new Path2D(spec.wheels.map(w=>w.arch).join(' '));
    const shadow=body.createImageData(W,H);
    for(let i=(key==='wagon'?400:340)*W*4;i<buf.length;i+=4){
      const a=buf[i+3];if(!a||a>215)continue;
      const x=i/4%W,y=Math.floor(i/4/W);
      if(key==='wagon'&&y<425&&(buf[i]>23||(x>525&&x<674&&y<420-.105*(x-525))))continue;
      shadow.data[i]=buf[i];shadow.data[i+1]=buf[i+1];shadow.data[i+2]=buf[i+2];shadow.data[i+3]=a;
      buf[i+3]=0;
    }
    const shade=surface(W,H);shade.putImageData(shadow,0,0);body.putImageData(src,0,0);
    feet.save();feet.clip(arch);feet.drawImage(body.canvas,0,0);feet.restore();
    feet.globalCompositeOperation='destination-over';feet.drawImage(shade.canvas,0,0);
    feet.fillStyle='#100f12';
    feet.fill(new Path2D(key==='flash'?
      'M331 360L359 260Q371 198 425 196Q497 180 502 310L474 365L341 368ZM665 353L689 243Q706 185 740 202Q774 200 774 271L749 336Z':
      'M414 404Q419 275 485 267Q548 254 544 395L481 415ZM690 370Q707 256 748 257Q771 251 781 301L772 340Z'));
    if(key==='wagon'){
      // A slight underlap in the black sections of the tires keeps
      // the suspension from exposing a sliver of road through the car.
      feet.save();
      feet.clip(new Path2D('M377 421L422 421L425 397L475 386L539 412L542 437L500 451L379 452ZM678 397L698 396L706 364L752 353L792 412L743 436L678 428Z'));
      feet.drawImage(body.canvas,0,0);
      feet.restore();
    }
    feet.globalCompositeOperation='source-over';
    body.globalCompositeOperation='destination-out';body.fill(arch);
    const wheels=spec.wheels.map((w,n)=>makeWheel(buf,key,w,n));
    return {body:body.canvas,feet:feet.canvas,wheels};
  }

  // The camera sees different rim and hub centres on each axle. A disk
  // homography preserves the ellipse boundary and keeps the hub pinned.
  function makeWheel(buf,key,w,index){
    const red=key==='flash',rear=index===1,{x,y,rx,ry,shear,h}=w, R=rigs[key].radius;
    // Flash has a recessed rear face. Its shallow metal ring and
    // the deeply inset spinner occupy two distinct parallel planes.
    const deep=red&&rear;
    const extent=red?(rear?1.405:1.45):1.15;
    const step=1,hw=Math.ceil(extent*rx+7),hh=Math.ceil(extent*ry+5);
    const x0=Math.round(x)-hw,y0=Math.round(y)-hh;
    const out=surface(hw*2*step,hh*2*step),image=out.createImageData(out.canvas.width,out.canvas.height);
    const dst=image.data,N=out.canvas.width,M=out.canvas.height;
    const bins=512,rings=Math.ceil((extent+.06)*ry*1.8),maxR=extent+.04;
    // The angular atlas is linear in distance. Wrapping an integer turn
    // samples exactly the same texels, even when seeking or reversing.
    const atlas=new Uint8ClampedArray(rings*bins*4);
    const offset=r=>r<1?h:0;
    const calX=rear?729.5:451,calY=rear?352:356;
    const calRX=rear?5.8:8.9,calRY=rear?20:31.8;
    for(let row=0;row<rings;row++){
      const r=row/(rings-1)*maxR,t=offset(r),z=Math.sqrt(1-t*t);
      for(let i=0;i<bins;i++){
        const theta=i*TAU/bins;
        const u=Math.cos(theta)*r,v=Math.sin(theta)*r;
        const e=1+t*u;
        let a=(u+t)/e, b=z*v/e;
        // The bumper occludes one of the two sidewall inscriptions.
        // Use the identical opposite section, without sampling the paint.
        if(red&&r>1.015&&((rear&&a>0)||(!rear&&a<b*.36))){a=-a;b=-b;}
        let sx=x+a*rx+b*ry*shear-.5,sy=y+b*ry-.5;
        if(deep&&r<1){
          sx=722.3+a*20+b*.8-.5;
          sy=298.0+b*41.4-.5;
          if(sx<711&&r>.4){ sx=722.3-a*20-b*.8-.5;sy=298.0-b*41.4-.5; }
        }
        const ix=Math.floor(sx),iy=Math.floor(sy),dx=sx-ix,dy=sy-iy;
        const s=4*(ix+iy*W),p=(row*bins+i)*4;
        for(let k=0;k<3;k++){
          const j=s+k;
          atlas[p+k]=(1-dy)*(buf[j]*(1-dx)+buf[j+4]*dx)+dy*(buf[j+4*W]*(1-dx)+buf[j+4*W+4]*dx);
        }
        if(red&&r>1.05&&atlas[p]>atlas[p+1]+45){
          atlas[p]=39;atlas[p+1]=35;atlas[p+2]=35;
        }
        let coverage=1;
        if(!red&&r<1.107){
          const blue=Math.min(atlas[p+1]-atlas[p],atlas[p+2]-atlas[p]);
          const saturation=smooth((blue-5)/17);
          if(saturation){
            const gray=r>.965 ? Math.max(atlas[p],24) : Math.min(25,atlas[p]+8);
            for(let k=0;k<3;k++)atlas[p+k]+=(gray-atlas[p+k])*saturation;
          }
          // Dark rotor gaps reveal a fixed brake assembly underneath.
          const light=Math.min(atlas[p],atlas[p+1],atlas[p+2]);
          coverage=Math.max(smooth((light-24)/40),smooth((.39-r)*12),smooth((r-.86)*11));
        }
        atlas[p+3]=255*coverage;
      }
    }
    const pixels=[],rads=[],angles=[],alpha=[],brakes=[];
    for(let j=0;j<M;j++)for(let i=0;i<N;i++){
      const px=x0+(i+.5)/step,py=y0+(j+.5)/step;
      const a=(px-x-(py-y)*shear)/rx,b=(py-y)/ry;
      const rho=Math.hypot(a,b);
      if(rho>=extent)continue;
      let radius=rho,fa=a,fb=b,face=1;
      if(deep&&rho<1.018){
        fb=(py-298.0)/41.4;
        fa=(px-722.3-.8*fb)/20;
        radius=Math.hypot(fa,fb);
        if(radius>.99||rho>.963)continue;
        face=smooth((.99-radius)*15)*smooth((.963-rho)*20)*smooth((radius-.25)*8);
      }
      const t=offset(radius), e=1-t*fa;
      const u=(fa-t)/e,v=fb*Math.sqrt(1-t*t)/e;
      const r=Math.hypot(u,v);
      const q=4*(j*N+i);
      const blend=smooth((extent-rho)/(red?.064:.08));
      // Only rotate inside the photographed sidewall. The far rear tire
      // has a narrow patch where the outline runs close to the lettering.
      const boundary=red&&rear?smooth((772-px)/1.55):1;
      if(boundary===0)continue;
      const opacity=buf[4*(Math.floor(px)+W*Math.floor(py))+3];
      dst[q+3]=Math.round(255*face*blend*boundary*smooth((opacity-135)/100));
      pixels.push(q);
      rads.push(Math.min(rings-2,Math.round(r/maxR*(rings-1)))*bins);
      angles.push(Math.atan2(v,u)*bins/TAU+bins);
      const calU=(px-calX+.035*(py-calY))/calRX,calV=(py-calY)/calRY;
      const cal=red?0:smooth((1-Math.hypot(calU,calV))/.19)*smooth((.94-rho)*12);
      alpha.push(cal);
      if(cal>0){
        const glow=.69+.18*Math.cos(calU*4.9)+.10*Math.cos(calV*7);
        // Preserve the original fixed caliper emboss and highlights.
        // Estimate only the portions hidden behind the original spokes.
        const j=4*(Math.floor(px)+W*Math.floor(py));
        const ink=smooth((Math.min(buf[j+1],buf[j+2])-buf[j]-25)/50);
        brakes.push(8*(1-ink)+buf[j]*ink,
                    194*glow*(1-ink)+buf[j+1]*ink,
                    164*glow*(1-ink)+buf[j+2]*ink);
      }else brakes.push(0,0,0);
    }
    const positions=Int32Array.from(pixels),rows=Int32Array.from(rads),phase=Float32Array.from(angles),cal=Float32Array.from(alpha),bc=Float32Array.from(brakes);
    // Positive advance means left travel. Sampling the atlas clockwise
    // moves visible surface features counter-clockwise around the axle.
    return function render(c,travel,shutter){
      const base=(travel/R/TAU%1)*bins;
      const blur=Math.min(180,Math.abs(shutter)/R/TAU*bins);
      const samples=Math.min(3,1+Math.floor(blur/2.6));
      const start=base-.5*blur,inc=blur/samples;
      for(let j=0;j<positions.length;j++){
        const q=positions[j],row=rows[j],a=phase[j]+start+inc*.5;
        let red=0,green=0,blue=0,cover=0;
        for(let n=0;n<samples;n++){
          const u=a+n*inc,lo=Math.floor(u),frac=u-lo;
          const p=(row+(lo&(bins-1)))*4,r=(row+((lo+1)&(bins-1)))*4;
          red+=atlas[p]+(atlas[r]-atlas[p])*frac;
          green+=atlas[p+1]+(atlas[r+1]-atlas[p+1])*frac;
          blue+=atlas[p+2]+(atlas[r+2]-atlas[p+2])*frac;
          cover+=atlas[p+3]+(atlas[r+3]-atlas[p+3])*frac;
        }
        const metal=cal[j]*(1-cover/(255*samples));
        dst[q]=red/samples*(1-metal)+bc[3*j]*metal;
        dst[q+1]=green/samples*(1-metal)+bc[3*j+1]*metal;
        dst[q+2]=blue/samples*(1-metal)+bc[3*j+2]*metal;
      }
      out.putImageData(image,0,0);
      c.drawImage(out.canvas,x0,y0,2*hw,2*hh);
    };
  }
  function draw(c,img,key,distance,blurDistance=0,ride=null){
    let layers=cache.get(img);
    if(!layers){layers=prepare(img,key);cache.set(img,layers);}
    c.drawImage(layers.feet,0,0);
    for(const wheel of layers.wheels)wheel(c,distance,blurDistance);
    c.save();bodyTransform(c,key,ride);c.drawImage(layers.body,0,0);c.restore();
  }
  // Used by the archive shell and embedded in the standalone Home preview.
  const panel=document.getElementById('screen');
  const reduced=window.matchMedia('(prefers-reduced-motion: reduce)');
  const duration=2850;
  let current=null;

  function strip(c,w,y,size,t,fade) {
    c.save();
    c.translate(0,y); c.globalAlpha=fade;
    const depth=size*.16;
    const road=c.createLinearGradient(0,-depth*2,0,depth);
    road.addColorStop(0,'#07091200');road.addColorStop(.47,'#15172393');
    road.addColorStop(.75,'#070a13ab');road.addColorStop(1,'#0e101300');
    c.fillStyle=road;c.fillRect(0,-depth*2,w,depth*3);
    c.strokeStyle='#fff2bd90';c.lineWidth=1.5;
    c.beginPath();c.moveTo(0,.47*depth);c.lineTo(w,.47*depth);c.stroke();
    c.strokeStyle='#ffe8cb6b';c.lineWidth=2;c.setLineDash([size*.19,size*.09]);
    c.lineDashOffset=-t*size*.84;
    c.beginPath();c.moveTo(0,-depth*.68);c.lineTo(w,-depth*.68);c.stroke();
    c.fillStyle='#fff2d773';
    c.transform(1,0,-.78,1,w*.13,0);
    const tile=Math.max(4,size*.034);
    for(let i=0;i<5;i++)for(let j=-4;j<3;j++)if((i+j)%2===0)c.fillRect(i*tile,j*tile,tile,tile);
    c.restore();
  }
  function trails(c,x,y,size,color) {
    c.save();c.translate(x,y);c.scale(size,size);
    c.globalAlpha=smooth((x+size)/(.52*size));
    const grad=c.createLinearGradient(.78,0,1.5,0);
    grad.addColorStop(0,color);grad.addColorStop(1,color+'00');
    c.fillStyle=grad;
    for(const [rise,w,h] of [[.27,.62,.008],[.22,.42,.016],[.17,.72,.008],[.11,.4,.014],[.065,.57,.006]]){
      c.beginPath();c.moveTo(.78,-rise);c.lineTo(.78+w,-rise-h);c.lineTo(.78,-rise-h*1.45);c.fill();
    }
    c.restore();
  }
  function burst(c,x,y,size,progress) {
    const phase=(progress-.29)/.42;
    if(phase<0||phase>1)return;
    const alpha=smooth(phase/.19)*smooth((1-phase)/.16);
    const scale=size*(.85+.15*alpha+.11*Math.sin(Math.PI*Math.min(1,phase/.27)));
    c.save();c.translate(x,y);c.rotate(-.115);
    c.scale(scale/208,scale/208);c.globalAlpha=alpha;
    const shape=new Path2D('M-97 -4 L-129 -19 L-64 -24 L-78 -45 L-31 -33 L-20 -57 L1 -36 L35 -61 L39 -33 L95 -54 L77 -25 L126 -26 L101 -6 L137 8 L72 16 L98 44 L41 30 L30 53 L7 32 L-27 58 L-32 33 L-99 51 L-73 22 L-139 21Z');
    c.lineJoin='round';
    c.save();c.translate(-3,5);c.strokeStyle='#31171f';c.lineWidth=9;c.stroke(shape);
    c.fillStyle='#e04d31';c.fill(shape);c.restore();
    const gold=c.createLinearGradient(0,-38,0,38);
    gold.addColorStop(0,'#feef93');gold.addColorStop(1,'#ffae22');
    c.fillStyle=gold;c.strokeStyle='#fffcdb';c.lineWidth=3;c.fill(shape);c.stroke(shape);
    c.save();c.clip(shape);c.fillStyle='#f5783266';
    for(let j=3;j<10;j++)for(let i=-17;i<18;i++){
      c.beginPath();c.arc(i*7+(j%2)*3.5,j*6,Math.min(3,j*.39),0,TAU);c.fill();
    }
    c.restore();
    c.font='italic 1000 36px system-ui, sans-serif';
    c.textAlign='center';c.textBaseline='middle';c.fillStyle='#2b1821';
    c.lineWidth=2;c.strokeStyle='#fff5c8';c.strokeText('KA-CHOW!',0,-2,199);
    c.fillText('KA-CHOW!',0,-2,199);
    c.fillStyle='#fff5cb';
    for(const [sx,sy,s] of [[-119,-46,10],[117,39,9],[144,-35,6]]){
      c.save();c.translate(sx,sy);c.scale(s,s);
      c.fill(new Path2D('M0 -1 L.28 -.21 L.85 0 L.24 .24 L0 1 L-.24 .24 L-.85 0 L-.28 -.21Z'));
      c.restore();
    }
    c.restore();
  }

  function paint(run,t) {
    const {canvas,c,images}=run;
    const w=panel?panel.clientWidth:document.documentElement.clientWidth, vh=panel?panel.clientHeight:innerHeight;
    const size=Math.min(414, vh*.55, w*.48,Math.max(224,w*.29));
    const h=Math.ceil(Math.min(vh,size*.86+Math.min(82,vh*.1)));
    const dpr=panel?1:Math.min(2,devicePixelRatio||1);
    const rw=Math.round(w*dpr),rh=Math.round(h*dpr);
    if(canvas.width!==rw||canvas.height!==rh) {
      canvas.width=rw;canvas.height=rh;canvas.style.height=h+'px';
      c.setTransform(dpr,0,0,dpr,0,0);
      c.imageSmoothingQuality='high';
    }
    c.clearRect(0,0,w,h);
    const ground=h-Math.min(82,vh*.1);
    const travel=w+size*2.2;
    // Positive speed throughout. The pair ease up together before the final dash.
    const distance=travel*(t+.61*Math.sin(TAU*t)/TAU);
    const velocity=travel*(1+.61*Math.cos(TAU*t))*1000/duration;
    const lead=w+.05*size-distance;
    const gap=size*(1.14-.11*Math.sin(Math.PI*t));
    strip(c,w,ground,size,t,smooth(t/.1)*smooth((1-t)/.1));
    for(const [key,x,road,contact,light] of [
      ['flash',lead,ground-size*.047,392,'#ff7231'],
      ['wagon',lead+gap,ground,442,'#5dffdf']
    ]){
      if(x+size<0||x>w)continue;
      const scale=size/W;
      const roll=(w+.05*size-x)/scale;
      trails(c,x,road,size,light);
      c.save();c.translate(x,road);c.scale(scale,scale);
      c.save();c.translate(W*.51,0);c.scale(W*.45,14);
      const shadow=c.createRadialGradient(0,0,0,0,0,1);
      shadow.addColorStop(0,'#09090cd6');shadow.addColorStop(1,'#09090c00');
      c.fillStyle=shadow;c.fillRect(-1,-1,2,2);c.restore();
      c.translate(0,-contact);
      const ride={
        heave:1.45*Math.sin(roll/97)+.62*Math.cos(roll/44),
        pitch:-.007*Math.sin(TAU*t)+.002*Math.sin(roll/109)
      };
      if (run.still) c.drawImage(images[key],0,0,W,H);
      else draw(c,images[key],key,roll,velocity/scale/125,ride);
      c.restore();
    }
    burst(c,lead+(gap+size)/2,ground-size*.596,Math.min(190,size*.594),t);
  }

  function stop() {
    if(!current)return;
    cancelAnimationFrame(current.frame);
    clearTimeout(current.timeout);
    current.canvas.remove();
    current.trigger.setAttribute('aria-pressed','false');
    if(panel)panel.classList.remove('racing');
    current=null;
  }
  async function start(trigger) {
    if(panel && !['off','0'].includes(state.speed)) {
      toast('Ka-Chow! is available while parked');
      return;
    }
    const still=reduced.matches || (panel && (!state.animated || !preferences['Car animation']));
    const canvas=document.createElement('canvas');
    canvas.id='sprint';canvas.setAttribute('aria-hidden','true');
    const run={canvas,trigger,still,c:canvas.getContext('2d'),images:{},frame:0,timeout:0};
    current=run;trigger.setAttribute('aria-pressed','true');
    try{
      await Promise.all(['flash','wagon'].map(async key=>{
        const img=new Image();
        await new Promise((resolve,reject)=>{
          img.onload=resolve;img.onerror=reject;img.src=panel?byId(key).poster:key+'.webp';
        });
        run.images[key]=img;
      }));
      if(run!==current)return;
      (panel||document.body).append(canvas);
      if(panel)panel.classList.add('racing');
      if(still) {
        paint(run,.5);
        run.timeout=setTimeout(stop,1800);
        return;
      }
      for(const key of ['flash','wagon']) {
        const image=run.images[key];
        cache.set(image,prepare(image,key));
      }
      const begin=performance.now();
      const step=now=>{
        if(run!==current)return;
        const t=sat((now-begin)/duration);
        if(t>=1){stop();return;}
        paint(run,t);
        run.frame=requestAnimationFrame(step);
      };
      run.frame=requestAnimationFrame(step);
    } catch {
      if(run===current)stop();
    }
  }
  document.addEventListener('click',e=>{
    const button=e.target.closest('#race');
    if(button)current?stop():start(button);
    else if(panel)stop();
  });
  if(panel)document.addEventListener('dashboard-change',stop);
  window.addEventListener('keydown',e=>{
    if(current && e.key==='Escape'){
      e.stopPropagation();
      stop();
    }
  },true);
  document.addEventListener('visibilitychange',()=>{if(document.hidden)stop();});
  window.addEventListener('pagehide',stop);
  window.addEventListener('blur',()=>{if(document.activeElement && document.activeElement.tagName==='IFRAME')stop();});
  if(reduced.addEventListener)reduced.addEventListener('change',stop);
  else reduced.addListener(stop);
})();
