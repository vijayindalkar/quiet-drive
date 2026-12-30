// One timer serves a pending skip or the periodic refresh, never both.
Object.assign(factory,{auto:false,afterSkip:true,poll:0,returnTimer:0});
function verifiedStereo(){return state.bt==='Bluetooth' && !factory.only;}
function canRefresh(){
  return factory.linked && verifiedStereo() && !state.private && !document.hidden &&
    document.hasFocus() && overlay.hidden && ['home','player'].includes(state.page);
}
function stopPolling(){
  clearTimeout(factory.poll);
  factory.poll=0;
}
function syncTitles(){
  if(!canRefresh()){stopPolling();return;}
  if(factory.auto && !factory.poll)factory.poll=setTimeout(refreshTitle,1500);
}
function refreshTitle(skipped=false){
  factory.poll=0;
  if(!canRefresh() || !(skipped?factory.afterSkip:factory.auto))return;
  receiveSample();
  if(factory.auto)factory.poll=setTimeout(refreshTitle,10000);
}
function forgetTitle(){
  clearTimeout(factory.expiry);
  factory.title=false;
}
function clearReport(){
  stopPolling();
  forgetTitle();
}
function userSkipped(){
  forgetTitle();
  // With skip refresh disabled, keep the original Auto titles deadline.
  if(!factory.afterSkip || !canRefresh())return;
  stopPolling();
  factory.poll=setTimeout(()=>refreshTitle(true),1500);
}
