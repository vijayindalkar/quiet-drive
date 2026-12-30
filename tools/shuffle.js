// Intervals are in seconds. The previous preview stored a single on/off switch.
const shuffleLabel='Shuffle themes';
const shuffleOptions=new Map([[30,'30 sec'],[300,'5 min'],[600,'10 min'],[900,'15 min'],[0,'Off']]);
let shuffleSeconds=0,wifi=true;
function savedShuffle(value){
  if(value==='on')return 900;
  const seconds=Number(value);
  return String(seconds)===value && shuffleOptions.has(seconds)?seconds:0;
}
function shufflePicker(){
  if(!state.animated)return;
  const choices=[...shuffleOptions].map(([seconds,label])=>{
    const selected=seconds===shuffleSeconds;
    return btn('shuffle-'+seconds,label+(selected?'<span aria-hidden="true">✓</span>':''),
      selected?'chosen':'',`aria-pressed="${selected}"`);
  });
  dialog(shuffleLabel,'<div class="grid shuffle-options">'+choices.join('')+'</div>','','Back');
  overlay.querySelector('.dialog').classList.add('shuffle-picker');
  overlay.querySelector('[aria-pressed=true]').focus({preventScroll:true});
}
function chooseShuffle(seconds){
  if(!state.animated || !shuffleOptions.has(seconds))return;
  if(shuffleSeconds!==seconds)shuffleDue=0;
  shuffleSeconds=seconds;
  closeDialog();
  const trigger=$('[data-do="shuffle"]');
  if(trigger)trigger.querySelector('span').textContent=shuffleOptions.get(seconds);
  try { localStorage.setItem(shuffleKey,String(seconds)); }
  catch {
    if(window===window.top)toast('Setting changed for this visit only');
    else window.parent.postMessage({type:'quietdrive.shuffle',seconds},'*');
  }
}
