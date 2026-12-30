'use strict';

// Browser-only simulation. Only appearance, timers and the Wi-Fi shortcut persist.
const $ = selector => document.querySelector(selector);
const canvas = $('#canvas'), overlay = $('#overlay'), notice = $('#notice');
const viewport = $('#viewport'), screenArea = $('#screen');
const themeKey = 'quietdrive.preview.theme';
const shuffleKey = 'quietdrive.preview.shuffle';
const wifiKey = 'quietdrive.preview.wifiShortcut';
const wifiLabel = 'Wi-Fi shortcut';
// Intervals are in seconds. The previous preview stored a single on/off switch.
const shuffleLabel='Shuffle themes';
const shuffleOptions=new Map([[30,'30 sec'],[300,'5 min'],[600,'10 min'],[900,'15 min'],[0,'Off']]);
let shuffleSeconds=0,wifi=true;
function savedShuffle(value){
  if(value==='on')return 900;
  const seconds=Number(value);
  return String(seconds)===value && shuffleOptions.has(seconds)?seconds:0;
}
const byId = id => THEMES.find(t=>t.id===id);
const themes = THEMES.filter(t=>!t.light);
const variant = (key,light) => byId(key+(light?'-light':''));
let theme = themes[0];
try {
  const saved = localStorage.getItem(themeKey);
  theme = byId(['light','day'].includes(saved)?'pearl-light':saved) || theme;
  shuffleSeconds = savedShuffle(localStorage.getItem(shuffleKey));
  wifi = localStorage.getItem(wifiKey)!=='off';
} catch { /* Storage is optional. */ }
const reduced = matchMedia('(prefers-reduced-motion: reduce)');
function fit() { screenArea.style.transform = `scale(${viewport.getBoundingClientRect().width / 1280})`; }
new ResizeObserver(fit).observe(viewport);
fit();

const state = {page:'home', tab:'Devices', saved:false, private:false, digits:'', filter:'All',
  playing:true, session:true, track:0, time:78, bt:'Bluetooth', eq:'Equalizer', speed:'off', animated:true};
const preferences = {'Car animation':true,'Automatic slide':false,'Playback controls':true,
  'Show system bar':false,'Show car':true,[wifiLabel]:wifi};
const tracks = [
  ['Night Drive','Mira Sen','After Hours',217],
  ['Western Ghats — A Night Run Through the Mountains','Aaro & Co.','Open Roads',194],
  ['Quiet Corners','The Ferns','First Light',246]
];
const contacts = ['Aarav','Dev','Isha','Maya','Nikhil','Priya','Ravi','Tara'];
const devices = [{name:'iPhone',connected:true},{name:'Pixel 8',connected:false},{name:'Galaxy A54',connected:false}];
const recents = [[5,'Incoming','11 min ago'],[1,'Missed','35 min ago'],[3,'Outgoing','Yesterday'],[0,'Incoming','Yesterday']];
const actions = {home:'Home', bluetooth:'Bluetooth', player:'Audio player', settings:'Settings', theme:'Themes',
  eq:'Equalizer', apps:'All apps', prev:'Previous track', play:'Play or pause', next:'Next track', wifi:'Wi-Fi'};
const paths = {
  updates:'M12 3v12m-5-5 5 5 5-5M4 15v4q0 2 2 2h12q2 0 2-2v-4',
  sun:'M12 2v2m0 16v2M2 12h2m16 0h2M5 5l1.5 1.5m11 11L19 19M5 19l1.5-1.5m11-11L19 5M17 12a5 5 0 1 1-10 0 5 5 0 1 1 10 0',
  moon:'M21 13a9 9 0 0 1-10-10A9 9 0 1 0 21 13Z',
  Devices:'M7 2h10v20H7zM11 18h2',Contacts:'M4 4h16v17H4zM2 8h3M2 12h3M2 16h3M9 17c0-4 6-4 6 0M14.5 9a2.5 2.5 0 1 1-5 0 2.5 2.5 0 1 1 5 0',
  Recents:'M3 4v6h6M3.4 10a9 9 0 1 1 2 8M12 7v5l3 2',
  'Dial pad':'M5 4h.6M12 4h.6M19 4h.6M5 10h.6M12 10h.6M19 10h.6M5 16h.6M12 16h.6M19 16h.6M12 22h.6',
  bt:'M5 5l14 14-7 4V1l7 5L5 19', eq:'M5 3v9m0 5v4M12 3v4m0 5v9M19 3v9m0 5v4M3 14h4M10 10h4M17 14h4',
  prev:'M5 4v16M19 4L8 12l11 8Z',next:'M19 4v16M5 4l11 8-11 8Z',
  toggle:'M1 2l14 10L1 22ZM17 3h3v18h-3zM22 3h2v18h-2z',play:'M6 3l14 9-14 9Z',pause:'M6 4h4v16H6zM14 4h4v16h-4z',
  back:'M10 5l-7 7 7 7M3 12h18', clear:'M9 5h13v14H9L2 12ZM12 9l6 6m-6 0 6-6',
  arrow:'M9 6l6 6-6 6', home:'M3 10l9-8 9 8v11H3Z'
};
const icon = key => `<svg aria-hidden="true" viewBox="0 0 24 24"><path d="${paths[key]}" ${['toggle','play','pause','prev','next'].includes(key)?'fill="currentColor"':''}/></svg>`;
const btn = (key,label,style='',attrs='') => `<button class="btn ${style}" data-do="${key}" ${attrs}>${label}</button>`;
// Preview.java exports the native hit targets in Dashboard.NAMES order.
const keys=['bluetooth','settings','eq','prev','play','next','apps','home','player','theme','wifi'];
const rect = ([x,y,w,h]) => `left:${x}px;top:${y}px;width:${w}px;height:${h}px`;
// The optional button is separate from the rendered header so hiding it removes its hit target too.
const wifiIcon = `<svg aria-hidden="true" viewBox="-44 -44 88 88">
  <circle r="28" fill="var(--panel)" stroke="var(--line)" stroke-width="1"/>
  <path stroke-width="3" d="M-15 -5L-11 -8 -6 -10 0 -11 6 -10 11 -8 15 -5M-10 1L-6 -2 0 -3 6 -2 10 1M-5 6L-2 4.5 2 4.5 5 6"/>
  <circle cy="11.6" r="2.6" fill="var(--accent)" stroke="none"/></svg>`;
const hot = key => `<button data-do="${key}" aria-label="${actions[key]}" class="hot" style="${rect(LAYOUT.boxes[keys.indexOf(key)])}">${key==='wifi'?wifiIcon:''}</button>`;
const nav = ['home','bluetooth','player','theme','settings'].map(hot).join('');

const still = (key='plate') => `<img class="backdrop" draggable="false" src="${theme[key]}" alt="">`;
function swatch(car) {
  const t=variant(car.key,theme.light);
  return `<button data-do="choose-${t.key}" aria-pressed="${theme===t}" style="--paint:${t.accent};--paint2:${t.accent2};--tint:${t.tab};--ground:${t.base}">
    <img alt="" draggable="false" src="${car.poster}"><span>${t.name}</span></button>`;
}
function appearance() {
  viewport.dataset.theme = theme.id;
  viewport.dataset.mode = theme.light?'light':'dark';
  const mode=$('[data-do=brightness]');
  const label=theme.light?'Dark mode':'Light mode';
  mode.innerHTML=icon(theme.light?'moon':'sun')+'<span>'+label+'</span>';
  mode.title=label;
  mode.setAttribute('aria-label',label);
  const root = document.documentElement.style;
  for (const prop of ['base','accent','accent2','panel','line','tab','edge','play']) root.setProperty('--'+prop, theme[prop]);
  // Keep the outer simulator controls readable on their fixed dark surround.
  if (!$('#finishes').children.length) $('#finishes').innerHTML=themes.map(swatch).join('');
  for (const el of $('#finishes').children) {
    const car=byId(el.dataset.do.slice(7));
    el.style.setProperty('--paint',car.accent);
    el.style.setProperty('--tint',car.tab);
    el.setAttribute('aria-pressed',car.key===theme.key);
  }
}
appearance();
// One deadline per selection. A hidden tab, panel or touch defers an overdue
// change until one second after Home becomes eligible, without catch-up swaps.
let shuffleTimer,shuffleDue;
const down=new Set();
function eligible(){
  return state.page==='home' && overlay.hidden && !document.hidden && document.hasFocus() &&
    !down.size && ['off','0'].includes(state.speed);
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
  catch { toast('Setting changed for this visit only'); }
}
function scheduleShuffle(){
  clearTimeout(shuffleTimer);
  if(!state.animated || !shuffleSeconds){shuffleDue=0;return;}
  if(!eligible())return;
  const now=performance.now();
  if(!shuffleDue)shuffleDue=now+shuffleSeconds*1000;
  shuffleTimer=setTimeout(()=>{
    if(!eligible() || !state.animated || !shuffleSeconds)return;
    const others=themes.filter(t=>t.key!==theme.key);
    const next=others[Math.floor(Math.random()*others.length)];
    selectTheme(variant(next.key,theme.light));
  },Math.max(1000,Math.ceil(shuffleDue-now)));
}
function selectTheme(t) {
  if(theme.key!==t.key)nextMood=0;
  theme=t;
  shuffleDue=0;
  appearance();
  render('home');
  try { localStorage.setItem(themeKey,t.id); } catch { toast('Theme changed for this visit only'); }
}
function garage() {
  return `<section class="settings garage"><div class="row">${btn('back',icon('back')+'Back')}<h2>Themes</h2>${btn('mode',theme.light?'Dark mode':'Light mode')}</div>
    <div class="garage-grid">${themes.map(swatch).join('')}</div></section>`;
}
const expressionKey='quietdrive.preview.expressionMs';
let repeatMs=5000;
try{
  if(localStorage.getItem(expressionKey)==='3000')repeatMs=3000;
}catch{ /* Storage is optional. */ }
function toggleExpressionTimer(){
  if(!state.animated)return;
  repeatMs=repeatMs===5000?3000:5000;
  $('[data-do=expression-timer] span').textContent=repeatMs/1000+' sec';
  try {localStorage.setItem(expressionKey,String(repeatMs));}
  catch{toast('Setting changed for this visit only');}
}
function enableCarTap(stage,poster){
  if(stage.querySelector('.car-tap'))return;
  const button=document.createElement('button');
  button.className='car-tap';
  button.type='button';
  button.setAttribute('aria-label','Next expression for '+poster.alt);
  button.addEventListener('click',event=>{
    event.stopPropagation();
    if(!canPerform(stage) || !poster.naturalWidth)return;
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
const mayMove = () => state.animated && !reduced.matches && document.hasFocus() && !document.hidden && ['off','0'].includes(state.speed);
let scrollTitle, motionTimer, nextMood=0;
function canPerform(stage){
  return stage?.isConnected && state.page==='home' && overlay.hidden && mayMove() &&
    preferences['Car animation'] && preferences['Show car'] && byId(theme.key).expressions;
}
function stopExpression(){
  clearTimeout(motionTimer);
  $('.stage.expressing')?.classList.remove('expressing');
  $('.expression')?.remove();
}
// A tap replaces the current expression. Schedule the next one relative to
// its start, even when a delayed frame arrives after the 2-second gesture.
function armGesture(immediate=false){
  stopExpression();
  const stage=$('.stage');
  if(!canPerform(stage))return;
  const poster=stage.querySelector('.poster');
  enableCarTap(stage,poster);
  function play(){
    if(!canPerform(stage))return;
    if(!poster.complete){motionTimer=setTimeout(play,40);return;}
    if(!poster.naturalWidth)return;
    const layer=document.createElement('canvas');
    layer.className='expression';
    layer.width=836;
    layer.height=470;
    layer.setAttribute('aria-hidden','true');
    const ctx=layer.getContext('2d');
    if(!ctx)return;
    const start=performance.now(), mood=nextMood;
    nextMood=(mood+1)%5;
    layer.dataset.mood=mood;
    function tick(){
      if(!canPerform(stage))return stopExpression();
      const elapsed=performance.now()-start;
      if(elapsed>=2000){
        stopExpression();
        motionTimer=setTimeout(play,elapsed>=repeatMs?repeatMs:Math.ceil(repeatMs-elapsed));
        return;
      }
      ctx.clearRect(0,0,836,470);
      window.drawCar(ctx,poster,theme.key,mood,elapsed/2000);
      motionTimer=setTimeout(tick,Math.ceil(40-elapsed%40));
    }
    tick();
    stage.append(layer);
    stage.classList.add('expressing');
  }
  if(immediate)play();else motionTimer=setTimeout(play,950);
}
function stopMotion() {
  stopExpression();
  $('.car-tap')?.remove();
  if (scrollTitle) scrollTitle.cancel();
  scrollTitle=null;
  $('.ticker')?.classList.remove('moving');
}
function startMotion() {
  stopMotion();
  $('header [data-do=replay]').disabled = !mayMove() || !preferences['Car animation'] || !preferences['Show car'] || !byId(theme.key).expressions;
  if (!mayMove()) return;
  const text=$('.ticker');
  if (text) document.fonts.ready.then(()=>{
    if (!text.isConnected || !mayMove()) return;
    const extra=text.scrollWidth-text.clientWidth;
    if (extra<=1 || scrollTitle) return;
    text.classList.add('moving');
    const travel=Math.max(1500,1100*extra/parseFloat(getComputedStyle(text).fontSize));
    const duration=3300+2*travel;
    const end='translateX(-'+extra+'px)';
    scrollTitle=text.animate([{transform:'none'},{offset:1800/duration,transform:'none'},
      {offset:(1800+travel)/duration,transform:end},{offset:(3300+travel)/duration,transform:end},
      {transform:'none'}],{duration,iterations:state.page==='home'?Infinity:1});
  });
  armGesture();
}
let timer, tip, returnFocus;
function cancel() { clearTimeout(timer); }
function toast(text) {
  clearTimeout(tip);
  notice.textContent = text;
  notice.hidden = false;
  tip = setTimeout(()=>notice.hidden=true,2400);
}
function closeDialog() {
  if (overlay.hidden) return;
  overlay.hidden = true;
  overlay.replaceChildren();
  canvas.inert = false;
  if (returnFocus?.isConnected) returnFocus.focus({preventScroll:true});
  armGesture();
  scheduleShuffle();
}
function dialog(title,content,action='',dismiss=action?'Cancel':'Done') {
  closeDialog();
  returnFocus = document.activeElement;
  canvas.inert = true;
  overlay.innerHTML = `<div class="dialog" role="dialog" aria-modal="true" aria-labelledby="dialog-title">
    <h2 id="dialog-title">${title}</h2>${content}<div class="row">${btn('close',dismiss)}${action}</div></div>`;
  overlay.hidden = false;
  stopExpression();
  scheduleShuffle();
  overlay.querySelector('button').focus({preventScroll:true});
}
function external(title,body) { dialog(title,`<p class="message">${body}</p>`); }

// External sites open only when a visitor follows a link.
function github(path,label,style='') {
  return `<a class="btn ${style}" href="https://github.com/${path}" target="_blank" rel="noopener noreferrer">${label}</a>`;
}
function recommended() {
  const apps=[
    ['NewPipe','Video while parked','TeamNewPipe/NewPipe'],
    ['Metrolist','Stream music','MetrolistGroup/Metrolist'],
    ['Auxio','Offline music','OxygenCobalt/Auxio'],
    ['LocalSend','Share files over Wi-Fi','localsend/localsend']
  ];
  dialog('Recommended apps',`
    <p class="message">APK downloads come from F-Droid.</p>
    <div class="grid recommendations">
      <a class="btn featured-app" href="https://play.google.com/store/apps/details?id=com.google.android.apps.mapslite" target="_blank" rel="noopener noreferrer">
        <div>Google Maps Go<span>Lightweight maps · Requires Chrome</span></div><span>Play Store ↗</span>
      </a>
      <a class="btn featured-app" href="https://f-droid.org/repo/com.termux_1002.apk" target="_blank" rel="noopener noreferrer">
        <div>Termux<span>Terminal · F-Droid · 108 MiB</span></div><span>Download APK ↗</span>
      </a>
      <a class="btn featured-app" href="https://f-droid.org/repo/info.plateaukao.einkbro_160800.apk" target="_blank" rel="noopener noreferrer">
        <div>EinkBro<span>WebView browser · F-Droid · 4.6 MiB</span></div><span>Download APK ↗</span>
      </a>${apps.map(([name,use,repo])=>github(repo+'/releases/latest',
      `${name}<span>${use}</span>`)).join('')}</div>`,'','Back');
  overlay.querySelector('.dialog').classList.add('app-links');
}
function updates() {
  const edition=state.animated?'Animated':'Static';
  const version=$('#version').textContent;
  const suffix=state.animated?'.apk':'-Static.apk';
  const releases='vijayindalkar/quiet-drive/releases';
  const href=releases+'/latest/download/QuietDrive'+suffix;
  const reinstall=releases+'/download/v'+version+'/QuietDrive-'+version+suffix;
  dialog('App updates',`
    <p class="source">Offline preview · v${version} · ${edition}</p>
    <p class="message">This preview can’t check your stereo. Download the stable APK or browse GitHub for test builds. Install only while parked.</p>
    ${github(href,'Download latest '+edition+' APK','primary')}
    ${github(releases,'Latest including tests')}`,
    github(reinstall,'Reinstall '+version),'Back');
}

function gauge() {
  if (state.speed==='off') return '';
  const unknown=state.speed==='-1';
  return `<div class="speed"><strong>${unknown?'––':state.speed}</strong>km/h${unknown?'<span>No signal</span>':''}</div>`;
}
function stage(known) {
  const asset=byId(theme.key);
  const [song,artist,,length]=tracks[state.track];
  return `<div class="stage ${theme.key}" style="${rect(theme.pose)}" aria-label="${theme.name}">
    <img class="poster" src="${asset.poster}" alt="${asset.name}" draggable="false">
    </div><div class="track-label ${known?'timed':''} ${state.speed!=='off'?'with-speed':''}">
      <div class="label"><span><i></i><i></i><i></i><i></i></span>${known?(state.playing?'NOW PLAYING':'PAUSED'):'AUDIO SOURCE'}</div>
      <h2 class="clip"><span class="ticker">${known?song:'Bluetooth'}</span></h2>
      <p>${known?artist:'Use the stereo music tab'}</p>
      ${known?`<div class="meter"><div id="progress" style="width:${100*state.time/length}%"></div>
      <div class="times"><span id="elapsed">${format(state.time)}</span><span>${format(length)}</span></div></div>`:''}
      ${gauge()}</div>`;
}
function home() {
  const known=state.session && !state.private;
  return (preferences['Show car']?still()+stage(known):still('Ribbon')+gauge()) + nav +
    (preferences[wifiLabel]?hot('wifi'):'') +
    `<img class="dock" alt="" src="${preferences['Playback controls']?theme.dock:theme.shortcuts}">` +
    hot('eq')+hot('apps') +
    (preferences['Playback controls'] ?
       `<div class="home-transport" aria-hidden="true">${icon('prev')}
        <div class="home-control">${known?(state.playing?'<i></i><i></i>':icon('play')):icon('toggle')}</div>
        ${icon('next')}</div>` +
       hot('prev')+hot('play')+hot('next')
       : '');
}
function bookRows(query='') {
  const recent = state.tab==='Recents';
  const rows = recent ? recents.filter(r=>state.filter==='All'||r[1]===state.filter) : contacts.map((_,i)=>[i]);
  return rows.filter(([i])=>(contacts[i]+' 00000 0000'+i).toLowerCase().includes(query.trim().toLowerCase()))
    .map(([i,type,time])=>btn('person-'+i,`${contacts[i]} <span class="subtle">${recent?type+' · '+time:'00000 0000'+i}</span>`))
    .join('') || '<p class="message">No matches</p>';
}
function devicesPanel() {
  const saved=state.private?[]:devices;
  const connected=saved.filter(device=>device.connected);
  const list=state.saved?saved:connected;
  const title=state.saved?'Saved devices':'Connected now';
  const toggle=state.saved?'Connected ('+connected.length+')':'Saved ('+saved.length+')';
  const rows=list.map(d=>btn('manage',d.name+'<span>'+(d.connected?'Connected':'Paired')+'</span>',
    'device'+(d.connected?' chosen':''))).join('');
  return `<div class="row device-title"><h2>${title}</h2>${saved.length?btn('saved',toggle):''}</div>
    ${rows||'<p class="message">No live connection reported by Android. Open Stereo Bluetooth to see the active phone.</p>'}
    ${state.private?btn('stock','Open Bluetooth','primary'):btn('manage','Manage devices','primary')}`;
}
function phonePanel() {
  const tab = state.tab;
  if (tab==='Devices') return devicesPanel();
  if (tab==='Dial pad') return `<div class="row">${btn('clear','Clear')}<output id="digits">${state.digits||'Enter number'}</output>
    ${btn('erase',icon('clear'),'','aria-label="Delete digit"')}</div>
    <div class="digits">${[...'123456789*0#'].map(n=>btn('digit-'+n,n)).join('')}</div>${btn('dial','Continue to dialer','primary')}`;
  const title = `<h2>${tab}</h2>`;
  if (state.private) return title+`<p class="message">The stereo keeps Bluetooth data inside its own app. Open Stereo Bluetooth to see ${tab==='Recents'?'recent calls':tab.toLowerCase()}.</p>${btn('stock','Open Bluetooth','primary')}`;
  const search = '<input type="search" class="field" id="search" placeholder="Search name or number" aria-label="Search contacts" autocomplete="off">';
  const filters = `<div class="row">${['All','Incoming','Outgoing','Missed'].map(kind=>btn('filter-'+kind,kind,state.filter===kind?'chosen':'')).join('')}</div>`;
  return title+(tab==='Contacts'?search:filters)+`<div id="rows" class="list">${bookRows()}</div>`;
}
function bluetooth() {
  return still('Bluetooth')+nav+`<div class="content">
    <aside class="stack">${['Devices','Contacts','Recents','Dial pad'].map(t=>btn('tab-'+t,icon(t)+t,state.tab===t?'chosen':'')).join('')}
    ${btn('stock',icon('bt')+'Stereo Bluetooth')}</aside>
    <div class="panel">${phonePanel()}</div></div>`;
}
function format(t) { return Math.floor(t/60)+':'+String(t%60).padStart(2,'0'); }
function player() {
  const [song,artist,album,length] = tracks[state.track];
  const metadata = state.private ? '<h2>Bluetooth audio</h2><p class="message">Track details are only available in the stereo app.</p>' :
    `<h2 class="clip"><span class="ticker">${song}</span></h2><p>${artist} · ${album}</p>
    <input type="range" id="seek" min="0" max="${length}" value="${state.time}" aria-label="Seek">
    <label for="seek"><span id="elapsed">${format(state.time)}</span><span>${format(length)}</span></label>`;
  return still('Player')+nav+`<div class="content player"><div class="song">
    <div class="source">${icon('bt')}${state.private?'Stereo Bluetooth':'iPhone · Bluetooth'}</div>
    ${metadata}<div class="transport">${['prev','play','next'].map(key=>
      btn(key,icon(key==='play'&&state.playing&&!state.private?'pause':key),key==='play'?'primary':'',`aria-label="${actions[key]}"`)).join('')}</div></div>
    <aside>${btn('eq',icon('eq')+'Equalizer')}${btn('stock',icon('bt')+'Stereo Bluetooth')}</aside></div>`;
}

const speeds = {off:'Off','0':'0 km/h','48':'48 km/h','-1':'No signal'};
function setSpeed(value) {
  state.speed=value;
  $('#speed').value=value;
  render('home');
}
function settings(apps) {
  const link = (id,label,detail='') => btn(id,label+(detail?'<span>'+detail+'</span>':icon('arrow')));
  const toggle = key => btn('pref-'+key,key+'<span>'+(preferences[key]?'On':'Off')+'</span>','',`aria-pressed="${preferences[key]}"`);
  const items = apps ? ['Bluetooth','Equalizer','Music','Radio','Files','Settings'].map((label,i)=>
    link(['stock','eq','player','radio','files','settings'][i],label)).join('') :
    link('theme','Themes',theme.name+(theme.light?' · Light':' · Dark'))+link('checks','Setup &amp; checks')+
    toggle(wifiLabel)+link('recommended','Recommended apps')+
    link('pick-bt','Bluetooth app',state.bt)+link('pick-eq','Equalizer app',state.eq)+
    link('speed','Vehicle speed',speeds[state.speed])+link('songs','Song access')+
    (state.animated?link('shuffle',shuffleLabel,shuffleOptions.get(shuffleSeconds))+
      link('expression-timer','Expression timer',repeatMs/1000+' sec'):'')+
    Object.keys(preferences).filter(key=>key!==wifiLabel && (state.animated || !['Car animation','Automatic slide'].includes(key)))
      .map(toggle).join('')+
    link('default','Default home app')+link('default-browser','Default browser')+
    link('system','System settings')+link('details','Bluetooth details')+link('replay','Preview home');
  return `<div class="settings"><div class="row">${btn('back',icon('back')+'Back')}<h2>${apps?'All apps':'Settings'}</h2>
    ${apps?'':btn('updates',icon('updates')+'Check for updates')}</div><div class="grid">${items}</div></div>`;
}
let fromThemes='home';
function render(page, intro=false, slide=false) {
  cancel();
  stopMotion();
  closeDialog();
  notice.hidden = true;
  if (page!=='bluetooth') { state.digits=''; state.tab='Devices'; state.saved=false; }
  if (page==='themes' && state.page!=='themes') fromThemes=state.page;
  state.page = page;
  const old = canvas.lastElementChild;
  const view = document.createElement('div');
  view.className = 'page';
  view.innerHTML = page==='home'?home():page==='bluetooth'?bluetooth():page==='player'?player():page==='themes'?garage():settings(page==='apps');
  if (preferences['Show system bar']) view.insertAdjacentHTML('beforeend',
    `<div class="system-bar"><button data-do="back" aria-label="System back">${icon('back')}</button><button data-do="home" aria-label="System home">${icon('home')}</button><button data-do="system">Android settings</button></div>`);
  if (old && slide) {
    old.inert = true;
    old.classList.add('old');
    view.classList.add('switching');
    canvas.append(view);
    setTimeout(()=>old.remove(),450);
  } else canvas.replaceChildren(view);
  startMotion();
  scheduleShuffle();
  if (intro && mayMove() && preferences['Automatic slide'] && preferences['Car animation'])
    timer=setTimeout(()=>render('bluetooth',false,true),8600);
}
function transport(action) {
  if (state.private) { toast('Media button simulated · Stereo Bluetooth'); return; }
  state.session = true;
  if (action==='play') state.playing = !state.playing;
  else {
    state.track = (state.track+(action==='prev'?tracks.length-1:1))%tracks.length;
    state.time = 0;
  }
  render(state.page);
}
setInterval(()=>{
  if (document.hidden || !state.playing || state.private) return;
  state.time++;
  if (state.time>=tracks[state.track][3]) {
    state.track = (state.track+1)%tracks.length;
    state.time = 0;
    if (overlay.hidden && ['home','player'].includes(state.page)) render(state.page);
  }
  if ($('#seek')) $('#seek').value=state.time;
  if ($('#elapsed')) $('#elapsed').textContent=format(state.time);
  if ($('#progress')) $('#progress').style.width=(100*state.time/tracks[state.track][3])+'%';
},1000);
function askDial(who) {
  if (!who) { toast('Enter a number first'); return; }
  dialog('Continue to dialer?',`<p class="message">${who}<br>This preview cannot place calls.</p>`,btn('confirm','Simulate','primary'));
}
function doAction(key) {
  switch(key) {
    case 'theme': render('themes');return;
    case 'updates': updates();return;
    case 'expression-timer': toggleExpressionTimer();return;
    case 'shuffle': shufflePicker();return;
    case 'recommended': recommended();return;
    case 'wifi': external('Wi-Fi','On the stereo, this opens Android’s Wi-Fi controls. The preview can’t change your network.');return;
    case 'mode': case 'brightness': selectTheme(variant(theme.key,!theme.light));return;
    case 'static': case 'animated':
      state.animated=key==='animated';
      for (const el of document.querySelectorAll('header .segment button')) el.setAttribute('aria-pressed',el.dataset.do===key);
      render('home');return;
    case 'checks':
      dialog('Setup &amp; checks',`<p class="message">Browser preview · ${state.animated?'Animated':'Still'}<br>
        Bluetooth shortcut · ${state.bt}<br>Song access · ${state.private?'Private':'Visible'}<br>
        Media · ${state.private?'Unavailable':tracks[state.track][0]}<br>Speed · ${speeds[state.speed]}</p>`+btn('default','Default home app'));return;
    case 'speed':
      dialog('Vehicle speed',`<p class="message">Simulation only. The stereo uses a paired OBD-II adapter.</p>
        <div class="grid">${[...$('#speed').options].map(o=>btn('speed-'+o.value,o.text,state.speed===o.value?'chosen':'')).join('')}</div>`);return;
    case 'replay': render('home',true); return;
    case 'expand': {
      const wide = document.body.classList.toggle('expanded');
      const b = $('button[data-do="expand"]');
      b.title = wide?'Restore size':'Expand preview';
      b.setAttribute('aria-label',b.title);
      b.querySelector('path').setAttribute('d',wide?'M4 10h6V4m4 0v6h6m0 4h-6v6m-4 0v-6H4':'M4 10V4h6m4 0h6v6m0 4v6h-6m-4 0H4v-6');
      return;
    }
    case 'visible': case 'private':
      state.private = key==='private';
      state.saved=false;
      for (const el of document.querySelectorAll('footer .segment button')) el.setAttribute('aria-pressed',el.dataset.do===key);
      render(['player','home'].includes(state.page)?state.page:'bluetooth');return;
    case 'home': case 'player': case 'settings': case 'apps': render(key); return;
    case 'bluetooth': state.tab='Devices'; state.saved=false; render('bluetooth'); return;
    case 'saved': state.saved=!state.saved; render('bluetooth'); return;
    case 'back':
      if (!overlay.hidden) closeDialog();
      else if (state.page==='themes') render(fromThemes);
      else if (state.page==='bluetooth' && state.tab!=='Devices') doAction('bluetooth');
      else render('home');
      return;
    case 'prev': case 'next': case 'play': transport(key); return;
    case 'close': closeDialog(); return;
    case 'confirm': closeDialog(); toast('Dialer preview complete · No call placed'); return;
    case 'stock': external(state.bt,'On the stereo, this opens your selected Bluetooth app for pairing, calls and audio.'); return;
    case 'details': external('Bluetooth details','Selected app · '+state.bt+'<br>Android 9 · '+(state.private?'Private stereo module':'Visible to Android')); return;
    case 'songs': external('Song access','On the stereo, notification access can let Quiet Drive read track details from supported media sessions. The preview uses sample tracks only.'); return;
    case 'manage': external('Manage devices','Pair or disconnect a phone in the stereo’s Bluetooth settings. This preview cannot change your devices.'); return;
    case 'eq': external(state.eq,'This shortcut opens the stereo’s own sound controls. Equalizer adjustments stay on the stereo.'); return;
    case 'radio': case 'files': external(key==='radio'?'Radio':'Files','This shortcut opens an installed stereo app.'); return;
    case 'default-browser':
      external('Default browser','On the stereo, install EinkBro, then open Android’s default app settings and choose Browser app → EinkBro. This preview leaves your settings unchanged.');return;
    case 'system': case 'default': external(key==='system'?'System settings':'Default home app','On the stereo this opens Android settings. Your browser settings are unchanged.'); return;
    case 'dial': askDial(state.digits);return;
    case 'clear': case 'erase': state.digits=key==='clear'?'':state.digits.slice(0,-1);break;
    default:
      if (key.startsWith('choose-')) { selectTheme(variant(key.slice(7),theme.light));return; }
      if (key.startsWith('shuffle-')) { chooseShuffle(Number(key.slice(8)));return; }
      if (key.startsWith('speed-')) { setSpeed(key.slice(6));return; }
      if (key.startsWith('person-')) { askDial(contacts[Number(key.slice(7))]); return; }
      if (key.startsWith('digit-')) state.digits=(state.digits+key.slice(6)).slice(0,18);
      else if (key.startsWith('tab-')) { state.tab=key.slice(4);state.saved=false;state.digits='';render('bluetooth');return; }
      else if (key.startsWith('filter-')) { state.filter=key.slice(7);render('bluetooth');return; }
      else if (key.startsWith('pref-')) {
        const k=key.slice(5);
        preferences[k]=!preferences[k];
        render('settings');
        if(k===wifiLabel){
          try{localStorage.setItem(wifiKey,preferences[k]?'on':'off');}
          catch{toast('Setting changed for this visit only');}
        }
        return;
      }
      else if (key.startsWith('pick-')) {
        const id=key.slice(5), bt=id==='bt';
        const choices=bt?['Bluetooth','BT Music']:['Equalizer','Sound settings'];
        dialog(bt?'Bluetooth app':'Equalizer app',choices.map(c=>btn('set-'+id+'-'+c,c,state[id]===c?'chosen':'')).join(''));return;
      } else if (key.startsWith('set-')) {state[key.slice(4,6)]=key.slice(7);render('settings');return;}
  }
  if ($('#digits')) $('#digits').textContent=state.digits||'Enter number';
}
document.addEventListener('pointerdown',e=>{cancel();down.add(e.pointerId);scheduleShuffle();},true);
for(const name of ['pointerup','pointercancel'])document.addEventListener(name,e=>{
  down.delete(e.pointerId);scheduleShuffle();
},true);
window.addEventListener('blur',()=>{down.clear();updateMotion();});
window.addEventListener('focus',updateMotion);
document.addEventListener('keydown',e=>{
  cancel();
  if (e.key==='Escape') doAction('back');
  if (e.target.matches('input, select') || !overlay.hidden) return;
  if (state.page==='bluetooth' && state.tab==='Dial pad') {
    if (/^[0-9*#]$/.test(e.key)) doAction('digit-'+e.key);
    if (e.key==='Backspace') doAction('erase');
  }
});
document.addEventListener('click',e=>{
  cancel();
  const b=e.target.closest('button[data-do]');
  if (b) doAction(b.dataset.do);
  else if (e.target===overlay) closeDialog();
});
document.addEventListener('input',e=>{
  if (e.target.id==='search') $('#rows').innerHTML=bookRows(e.target.value);
  if (e.target.id==='seek') {
    state.time=Number(e.target.value);state.session=true;
    $('#elapsed').textContent=format(state.time);
  }
});
$('#speed').addEventListener('change',e=>setSpeed(e.target.value));
function updateMotion() {
  cancel();
  if(document.hidden)down.clear();
  scheduleShuffle();
  startMotion();
}
document.addEventListener('visibilitychange', updateMotion);
reduced.addEventListener('change', updateMotion);
render('home',true);
