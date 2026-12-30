// A parked expression uses only the current 836 × 470 cutout. Each newly
// selected theme starts its sequence with the same first gesture.
let nextMood=0;
let expression=null;
function stopExpression(){
  clearTimeout(motionTimer);
  if(!expression)return;
  cancelAnimationFrame(expression.frame);
  expression.stage.classList.remove('expressing');
  expression.canvas.remove();
  expression=null;
}
function canPerform(stage){
  return stage && stage.isConnected && !stage.classList.contains('arriving') &&
    !$('#screen').classList.contains('racing') && mayMove() && state.page==='home' &&
    preferences['Car animation'] && preferences['Show car'];
}
function armGesture(){
  stopExpression();
  const key=theme.key,stage=$('.stage');
  if(!canPerform(stage) || !byId(key).expressions)return;
  const poster=stage.querySelector('.poster');
  async function play(){
    if(!canPerform(stage))return;
    if(!poster.complete){
      try{await poster.decode();}catch{return;}
      if(!canPerform(stage))return;
    }
    if(!poster.naturalWidth || expression)return;
    const canvas=document.createElement('canvas');
    canvas.className='expression';
    canvas.width=836;canvas.height=470;
    canvas.setAttribute('aria-hidden','true');
    const c=canvas.getContext('2d');
    const mood=nextMood;
    nextMood=(mood+1)%5;
    const start=performance.now(),run=expression={stage,canvas,frame:0};
    function tick(now){
      if(run!==expression)return;
      if(!canPerform(stage))return stopExpression();
      const t=Math.max(0,now-start)/2000;
      if(t>=1){
        stopExpression();
        motionTimer=setTimeout(play,Math.max(0,repeatMs-(now-start)));
        return;
      }
      c.clearRect(0,0,836,470);
      window.drawCar(c,poster,key,mood,t);
      run.frame=requestAnimationFrame(tick);
    }
    tick(start);
    stage.classList.add('expressing');
    stage.append(canvas);
  }
  motionTimer=setTimeout(play,950);
}
