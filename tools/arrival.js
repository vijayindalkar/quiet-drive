  // Included in the 2.6.5 preview inside the existing sprint renderer.
  // Travel, wheel radii and suspension are all in the 836 × 470 poster space.
  let entering=null;

  function leaveMark(restart=false) {
    if(!entering)return;
    const {stage,canvas,image,frame}=entering;
    entering=null;
    cancelAnimationFrame(frame);
    cache.delete(image);
    stage.style.removeProperty('transform');
    stage.classList.remove('arriving');
    canvas.remove();
    if(restart && stage.isConnected && mayMove())armGesture();
  }

  async function rollIn() {
    const key=theme.key;
    if(!rigs[key] || !mayMove() || state.page!=='home' || !preferences['Car animation'])return;
    const stage=panel.querySelector('.stage');
    if(!stage)return;
    const image=stage.querySelector('.poster');
    const c=surface(W,H),canvas=c.canvas;
    canvas.className='arrival';
    canvas.setAttribute('aria-hidden','true');
    const run={stage,canvas,image,frame:0};
    entering=run;
    clearTimeout(motionTimer);
    const patch=stage.querySelector('.patch');
    if(patch)patch.hidden=true;
    stage.classList.add('arriving');
    stage.append(canvas);
    try{
      if(!image.complete)await image.decode();
      if(entering!==run)return;
      if(!image.naturalWidth || !mayMove())return leaveMark(true);
      cache.set(image,prepare(image,key));
      const [left,,width]=theme.pose;
      const distance=(panel.clientWidth-left+4)*W/width;
      const start=performance.now();
      const step=now=>{
        if(entering!==run)return;
        if(!mayMove() || !stage.isConnected)return leaveMark();
        const t=sat((now-start)/1500);
        if(t>=1)return leaveMark(true);
        // Brake over 1.26 seconds, then unload the suspension for 240 ms.
        const u=sat(t/.84),rebound=sat((t-.84)/.16);
        const remaining=distance*(1-u)*(1-u)*(1+.38*u);
        const speed=distance/1.26*(1-u)*(1.62+1.14*u);
        const dive=smooth(u)*Math.cos(5.8*rebound)*Math.exp(-4*rebound);
        const ride={pitch:-.008*dive,heave:1.55*dive+.95*(1-u)*Math.sin(remaining/47)};
        stage.style.transform='translateX('+(remaining*100/W)+'%)';
        c.clearRect(0,0,W,H);
        // Negative remaining travel gives exactly the parked wheel angle at rest.
        draw(c,image,key,-remaining,speed/180,ride);
        // Recover the original lettering, paint and antialiasing at zero speed.
        if(rebound>.4){
          c.globalAlpha=smooth((rebound-.4)/.6);
          c.drawImage(image,0,0,W,H);
          c.globalAlpha=1;
        }
        run.frame=requestAnimationFrame(step);
      };
      run.frame=requestAnimationFrame(step);
    }catch{
      if(entering===run)leaveMark(true);
    }
  }

  document.addEventListener('drive-in',rollIn);
  document.addEventListener('dashboard-change',()=>leaveMark());
  document.addEventListener('visibilitychange',()=>{if(document.hidden)leaveMark();});
  window.addEventListener('pagehide',()=>leaveMark());
  reduced.addEventListener('change',()=>leaveMark());
  window.addEventListener('keydown',e=>{
    if(entering && e.key==='Escape'){e.stopPropagation();leaveMark(true);}
  },true);
  document.addEventListener('click',e=>{
    if(entering && e.target.closest('button'))leaveMark(true);
  },true);
