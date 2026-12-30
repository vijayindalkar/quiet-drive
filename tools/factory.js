// The v2.6.3 browser model is local only. Silent commands change a sample track.
// The native factory interface has one toggle and no playback acknowledgment.
const factory = {linked:false, only:false, title:false, expiry:0, returnTab:'player'};

function clearReport() {
  clearTimeout(factory.expiry);
  factory.title=false;
}
function reportOnce() {
  closeDialog();
  clearReport();
  factory.title=true;
  render(state.page);
  factory.expiry=setTimeout(()=>{
    factory.title=false;
    if (['home','player'].includes(state.page)) render(state.page);
  },30000);
}
function sendFactory(action) {
  if (action==='play') state.playing=!state.playing;
  else {
    clearReport();
    state.track=(state.track+(action==='prev'?tracks.length-1:1))%tracks.length;
    state.time=0;
    render(state.page);
  }
  toast('Sent to Stereo Bluetooth · Simulated');
}
function player() {
  const canLink=state.bt==='Bluetooth';
  const controls=btn('stock',icon('bt')+'Stereo Bluetooth')+
    (canLink ? btn(factory.linked?'title':'link',factory.linked?'Request title':'Link Bluetooth','chosen') : '')+
    btn('eq',icon('eq')+'Equalizer')+btn('details','Bluetooth details');
  if (!factory.linked) {
    const view=androidPlayer();
    return view.slice(0,view.indexOf('<aside>'))+'<aside>'+controls+'</aside></div>';
  }
  const [song,artist]=tracks[state.track];
  const meta=factory.title?'Factory controls · Reported title':'Factory controls';
  const track=factory.title?song:'Bluetooth music';
  const by=factory.title?artist:'Open Stereo Bluetooth once, then return via Recent apps.';
  const hint=factory.title?'Sample report · Clears after 30 seconds':'Request title for track info';
  const keys=['prev','play','next'].map(key=>key==='play'?
    btn(key,'Play / pause','primary','style="width:220px;font-size:27px" aria-label="'+actions[key]+'"'):
    btn(key,icon(key),'','aria-label="'+actions[key]+'"')).join('');
  return still('Player')+nav+'<div class="content player"><div class="song">'+
    '<div class="source">'+icon('bt')+meta+'</div>'+
    '<h2 class="clip"><span class="ticker">'+track+'</span></h2><p>'+by+'</p>'+
    '<div class="source">'+hint+'</div><div class="transport">'+keys+'</div></div>'+
    '<aside>'+controls+'</aside></div>';
}
function detailsDemo() {
  const supported=state.bt==='Bluetooth';
  const label=factory.only?'Open stereo to use the factory app.':factory.linked?
    'Factory controls · Sample T3 p1 match. Requests have no playback confirmation.':
    supported?'Link the Bluetooth player to try the factory controls.':'This example needs the Bluetooth app selected in Settings.';
  dialog('Bluetooth details','<p class="message">Simulation · '+state.bt+'<br>'+label+'</p>'+
    btn('only','Stereo only · '+(factory.only?'On':'Off'))+
    (supported && !factory.only?btn('link','BT player · '+(factory.linked?'On':'Off')):'')+
    (factory.linked?btn('title','Request title'):''));
}
function factoryAction(key) {
  if (factory.only && ['bluetooth','player'].includes(key)) {
    factory.returnTab=key;
    dialog('Stereo only is on','<p class="message">Choose Quiet Drive to restore both tabs.</p>'+
      btn('stock','Open stereo'),btn('restore','Use Quiet Drive','primary'));
    return true;
  }
  if (key.startsWith('set-bt-') && key.slice(7)!==state.bt) {
    clearReport();
    factory.linked=false;
  }
  switch(key) {
    case 'stock':
      clearReport();
      render(state.page);
      dialog('Stereo Bluetooth','<p class="message">Simulated music tab · No sound<br>'+
        tracks[state.track][0]+'<br>'+tracks[state.track][1]+'</p>'+
        btn('stock-play',state.playing?'Pause sample':'Play sample'),
        '','Return to Quiet Drive');
      break;
    case 'stock-play':
      state.playing=!state.playing;
      factoryAction('stock');
      break;
    case 'details': detailsDemo(); break;
    case 'theme-check':
      external('Theme check','The Android app checks your installed factory launcher locally. This browser preview cannot read Android packages.');break;
    case 'only':
      clearReport(); factory.linked=false; factory.only=!factory.only;
      render(factory.only?'settings':state.page); detailsDemo(); break;
    case 'restore': factory.only=false; render(factory.returnTab); break;
    case 'link':
      if (factory.linked) {
        factory.linked=false;
        clearReport();
        render(state.page);
        toast('BT player off');
      } else {
        dialog('Use the Bluetooth player?',
          '<p class="message">Try a compatible factory player using sample tracks. Buttons will control Bluetooth only. Turn off BT player in Bluetooth details to restore Android controls.</p>',
          btn('link-now','Use Bluetooth','primary'));
      }
      break;
    case 'link-now': factory.linked=true; render(state.page); break;
    case 'title':
      dialog('Request the current song?',
        '<p class="message">Ask Stereo Bluetooth once for the title and artist. On the stereo, other apps can receive the response and the track may be out of date. This demo uses sample data.</p>',
        btn('report','Request once','primary')); break;
    case 'report': reportOnce(); break;
    default:return false;
  }
  return true;
}
document.addEventListener('visibilitychange',()=>{
  if (document.hidden && factory.title) {
    clearReport();
    if (['player','home'].includes(state.page)) render(state.page);
  }
});
