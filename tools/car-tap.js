const expressionKey='quietdrive.preview.expressionMs';
let repeatMs=5000;
try{
  if(localStorage.getItem(expressionKey)==='3000')repeatMs=3000;
}catch{
  if(window!==window.top && location.hash.split(',')[1]==='3000')repeatMs=3000;
}
function toggleExpressionTimer(){
  if(!state.animated)return;
  repeatMs=repeatMs===5000?3000:5000;
  $('[data-do=expression-timer] span').textContent=repeatMs/1000+' sec';
  try {localStorage.setItem(expressionKey,String(repeatMs));}
  catch{
    if(window===window.top)toast('Setting changed for this visit only');
    else window.parent.postMessage({type:'quietdrive.expression',ms:repeatMs},'*');
  }
}
function enableCarTap(stage,poster){
  if(stage.querySelector('.car-tap'))return;
  const button=document.createElement('button');
  button.className='car-tap';
  button.type='button';
  button.setAttribute('aria-label','Next expression for '+poster.alt);
  button.addEventListener('click',event=>{
    event.stopPropagation();
    if(!canPerform(stage) || !overlay.hidden || !byId(theme.key).expressions || !poster.naturalWidth)return;
    if(event.detail){
      // Ignore the cutout's empty margins. Read only the tapped poster pixel.
      const rect=stage.getBoundingClientRect();
      const x=Math.floor((event.clientX-rect.left)*poster.naturalWidth/rect.width);
      const y=Math.floor((event.clientY-rect.top)*poster.naturalHeight/rect.height);
      const sample=document.createElement('canvas');
      sample.width=sample.height=1;
      const ctx=sample.getContext('2d');
      ctx.drawImage(poster,x,y,1,1,0,0,1,1);
      if(ctx.getImageData(0,0,1,1).data[3]<48)return;
    }
    cancel();
    armGesture(true);
  });
  stage.append(button);
}
