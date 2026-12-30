// This is a local simulation. No song text, pairing or consent is written to storage.
Object.assign(factory,{auto:false,poll:0,returnTimer:0});
function verifiedStereo(){return state.bt==='Bluetooth' && !factory.only;}
function canPoll(){
  return factory.linked && factory.auto && verifiedStereo() && !state.private &&
    !document.hidden && overlay.hidden && ['home','player'].includes(state.page);
}
function stopPolling(){
  clearTimeout(factory.poll);
  factory.poll=0;
}
function syncTitles(){
  if(!canPoll()){stopPolling();return;}
  if(!factory.poll)factory.poll=setTimeout(pollTitle,1500);
}
function pollTitle(){
  factory.poll=0;
  if(!canPoll())return;
  receiveSample();
  factory.poll=setTimeout(pollTitle,10000);
}
function clearReport() {
  stopPolling();
  clearTimeout(factory.expiry);
  factory.title=false;
}
function removeLink(){
  factory.auto=false;
  factory.linked=false;
  clearReport();
}
function reportedTrack(){
  const [song,artist]=tracks[state.track];
  return {
    meta:factory.title?'Factory controls · Reported title':'Factory controls',
    track:factory.title?song:'Bluetooth music',
    by:factory.title?artist:'Open Stereo Bluetooth once, then return to Quiet Drive.',
    hint:factory.auto?'Auto titles · Sample data':factory.title?'Sample report · Clears after 30 seconds':'Request title for track info'
  };
}
// Update only the labels. Refreshing a title must not restart a car or dismiss a dialog.
function paintReport(){
  if(!factory.linked)return;
  const {meta,track,by,hint}=reportedTrack();
  const panel=state.page==='player'?$('.song'):state.page==='home'?$('.track-label'):null;
  if(!panel)return;
  const home=state.page==='home';
  panel.querySelector('h2 .ticker').textContent=home && !factory.title?'Bluetooth':track;
  panel.querySelector('p').textContent=home && !factory.title?'Factory controls':by;
  if(!home){
    const sources=panel.querySelectorAll('.source');
    sources[0].lastChild.textContent=meta;
    sources[1].textContent=hint;
  }
}
function receiveSample(){
  if(!factory.linked || !verifiedStereo() || document.hidden || state.private || !state.session)return;
  clearTimeout(factory.expiry);
  if(!factory.title){factory.title=true;paintReport();}
  factory.expiry=setTimeout(()=>{
    factory.title=false;
    paintReport();
  },30000);
}
function reportOnce(){
  closeDialog();
  receiveSample();
}
function detailsDemo(){
  const supported=state.bt==='Bluetooth';
  const label=factory.only?'Open stereo to use the factory app.':factory.linked?
    'Factory controls · Sample player. Playback is not confirmed.':
    supported?'Link the Bluetooth player to try the factory controls.':'Select Bluetooth in Settings to try this demo.';
  const controls=btn('only','Stereo only · '+(factory.only?'On':'Off'))+
    (verifiedStereo()?btn('link','BT player · '+(factory.linked?'On':'Off')):'')+
    (factory.linked?btn('title','Request title')+
      btn('auto-titles','Auto titles · '+(factory.auto?'On':'Off'),factory.auto?'chosen':'','aria-pressed="'+factory.auto+'"'):'');
  dialog('Bluetooth details','<p class="message">Simulation · '+state.bt+'<br>'+label+'</p>'+
    '<div class="grid bt-options">'+controls+'</div>');
  overlay.querySelector('.dialog').classList.add('bt-demo');
}
function toggleAuto(){
  if(!factory.linked || !verifiedStereo())return;
  if(factory.auto){
    factory.auto=false;clearReport();paintReport();detailsDemo();
  }else{
    dialog('Enable Auto titles?',
      '<p class="message">Quiet Drive asks Stereo Bluetooth for the song title and artist every 10 seconds on Home and Audio player. Other apps may receive that information. This preview uses sample tracks only.</p>',
      btn('allow-auto','Enable Auto titles','primary'));
    overlay.querySelector('.dialog').classList.add('bt-demo');
  }
}
function stereoDemo(){
  clearReport();
  render(state.page);
  const actions=verifiedStereo()?'<div class="stereo-return"><p>Return notification · 2 min</p>'+
    btn('stock-return','Return to Quiet Drive')+btn('quiet-home','Quiet Drive Home','chosen')+'</div>':'';
  dialog('Stereo Bluetooth','<p class="message">Simulation · Back may pause phone audio<br>'+
    tracks[state.track][0]+' · '+tracks[state.track][1]+'</p>'+
    btn('stock-play',state.playing?'Pause sample':'Play sample')+actions,'','Back');
  overlay.querySelector('.dialog').classList.add('bt-demo');
  if(actions)factory.returnTimer=setTimeout(()=>overlay.querySelector('.stereo-return')?.remove(),120000);
}
