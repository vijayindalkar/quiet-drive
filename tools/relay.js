  // Each theme changes on a single timeline. The car leaving is the actual
  // previous selection. A stationary portrait only changes its reveal mask.
  let relay=null;
  function finishRelay(restart=false){
    if(!relay)return;
    const {stage,lane,frame}=relay;
    relay=null;
    cancelAnimationFrame(frame);
    lane.remove();
    stage.classList.remove('arriving');
    if(restart && canPerform(stage))armGesture();
  }

  function carPass(item,image,entering,single,edge){
    const [x,y,width,height]=item.pose,key=item.key;
    const origin=x-edge;
    const position={left:origin+'px',top:y+'px',width:width+'px',height:height+'px'};
    if(!fleet[key]){
      // A flag sweeps across a still photograph. The portrait's position,
      // size and pixels do not move during either side of a change.
      const flag=document.createElement('i');
      flag.className='flag';
      flag.style.top=y+'px';
      const still=image.cloneNode();
      Object.assign(still.style,position);
      const clip='inset('+y+'px calc(100% - '+(origin+width)+'px) calc(100% - '+(y+height)+'px) '+origin+'px)';
      return {duration:480,node:still,items:[still,flag],clip,paint(t){
        const lean=height*.5*Math.tan(14*Math.PI/180);
        const p=width+lean+44-(width+2*lean+88)*smooth(t);
        const a=(p+lean)+'px',b=(p-lean)+'px',side=entering?'100%':'0%';
        still.style.clipPath='polygon('+side+' 0,'+a+' 0,'+b+' 100%,'+side+' 100%)';
        flag.style.left=(origin+p-18)+'px';
      }};
    }
    const c=surface(W,H),node=c.canvas,direction=fleet[key][0];
    Object.assign(node.style,position);
    const sign=entering?-direction:direction;
    const span=(sign<0?origin+width+4:panel.clientWidth-x+4)*W/width;
    const duration=entering?(single?1500:1240):760;
    const axle=axleRenderer(image,key);
    return {duration,node,items:[node],paint(t){
      const u=entering?sat(t/.84):1-t;
      const rebound=entering?sat((t-.84)/.16):0;
      const offset=sign*span*(1-u)*(1-u)*(1+.38*u);
      const speed=span*1000/(duration*(entering?.84:1))*(1-u)*(1.62+1.14*u);
      const dive=entering?smooth(u)*Math.cos(5.8*rebound)*Math.exp(-4*rebound):-smooth(t/.42);
      const ride={pitch:direction*.008*dive,heave:1.55*dive+.95*(1-u)*Math.sin(offset/47)};
      // Feather only the section crossing the music boundary. The parked
      // mark, the right side and the flag wipe are never dimmed.
      if(sign<0)node.parentNode.style.setProperty('--feather',14*smooth(-offset/133)+'%');
      node.style.transform='translateX('+(offset*100/W)+'%)';
      c.clearRect(0,0,W,H);
      axle(c,offset,speed,ride);
      // Blend fine antialiasing back only when the car is at its mark.
      c.globalAlpha=entering?smooth((rebound-.4)/.6):1-smooth(t/.12);
      if(c.globalAlpha)c.drawImage(image,0,0,W,H);
      c.globalAlpha=1;
    }};
  }

  async function handoff(event){
    const stage=panel.querySelector('.stage');
    if(!canPerform(stage) || current)return;
    const previous=event.detail,change=previous && previous.key!==theme.key;
    if(!change && !fleet[theme.key])return;
    stopExpression();
    const lane=document.createElement('div');
    lane.className='relay';
    lane.setAttribute('aria-hidden','true');
    stage.after(lane);
    stage.classList.add('arriving');
    const target=stage.querySelector('.poster');
    const run=relay={stage,lane,frame:0};
    let from;
    try{
      if(change){
        from=new Image();
        from.src=byId(previous.key).poster;
        const [x,y,width,height]=previous.pose;
        Object.assign(from.style,{left:(x-lane.offsetLeft)+'px',top:y+'px',width:width+'px',height:height+'px'});
        lane.append(from);
      }
      if(!target.complete)await target.decode();
      if(from && !from.complete)await from.decode();
      if(relay!==run)return;
      if(!mayMove() || !target.naturalWidth || (from && !from.naturalWidth))return finishRelay(true);
      const exit=change?carPass(previous,from,false,false,lane.offsetLeft):null;
      const entry=carPass(theme,target,true,!change,lane.offsetLeft);
      const handover=exit?exit.duration:0;
      const start=performance.now();
      function step(now){
        if(relay!==run)return;
        if(!mayMove() || !stage.isConnected || current)return finishRelay();
        const elapsed=Math.max(0,now-start);
        if(elapsed>=handover+entry.duration)return finishRelay(true);
        const leaving=elapsed<handover;
        const pass=leaving?exit:entry;
        if(lane.firstChild!==pass.node){
          lane.replaceChildren(...pass.items);
          lane.style.removeProperty('--feather');
          lane.style.clipPath=pass.clip||'';
          lane.dataset.phase=leaving?'exit':'entry';
          lane.dataset.car=leaving?previous.key:theme.key;
        }
        pass.paint((elapsed-(leaving?0:handover))/pass.duration);
        run.frame=requestAnimationFrame(step);
      }
      step(start);
    }catch{
      if(relay===run)finishRelay(true);
    }
  }

  document.addEventListener('drive-in',handoff);
  document.addEventListener('dashboard-change',()=>finishRelay());
  document.addEventListener('visibilitychange',()=>{if(document.hidden)finishRelay();});
  window.addEventListener('pagehide',()=>{finishRelay();stopExpression();});
  reduced.addEventListener('change',()=>finishRelay());
  window.addEventListener('keydown',e=>{
    if(relay && e.key==='Escape'){e.stopPropagation();finishRelay(true);}
  },true);
  document.addEventListener('click',e=>{
    if(relay && e.target.closest('button'))finishRelay(true);
  },true);
