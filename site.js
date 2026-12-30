'use strict';
const releases = 'https://github.com/vijayindalkar/quiet-drive/releases';
const compareVersion=new Intl.Collator('en',{numeric:true}).compare;
const versions = [
  ['2.6.10', 'Skip refresh', 'Link Bluetooth to refresh the sample title after a skip. In Animated mode, tap a parked car to see its next expression.', 'Latest stable'],
  ['2.6.9', 'Shuffle timer', 'Choose a timer in Settings → Shuffle themes. Link the Bluetooth player to try Auto titles with sample tracks.', 'Test'],
  ['2.6.8', 'Maps Go', 'Open Settings → Recommended apps. Google Maps Go requires Chrome and opens in Google Play.', 'Test'],
  ['2.6.7', 'Photo finish', 'Tap the lightning bolt on Home. Watch Lightning McQueen stretch his tongue across the line just ahead of WagonR.', 'Test'],
  ['2.6.6', 'Theme relay', 'Choose a car to see the handoff. Seven cars roll in and perform five expressions. The others appear behind a checkered flag.', 'Test'],
  ['2.6.5', 'Flash Red', 'Select Flash Red or WagonR to see it roll in. Tap the lightning bolt on Home to race both cars.', 'Test'],
  ['2.6.4', 'Home race', 'Tap Ka-Chow! on Home to race Flash Red and WagonR. Tap again or press Escape to stop.', 'Test'],
  ['2.6.3', 'Factory Bluetooth', 'Try Audio player → Link Bluetooth → Use Bluetooth, then request a sample title.', 'Test'],
  ['2.6', 'Wi-Fi and updates', 'Tap Wi-Fi on Home or open Settings to explore recommended apps and update options.', 'Previous stable'],
  ['2.5', 'Theme shuffle', 'Try theme shuffle in Settings or see the connected and saved devices in Bluetooth.'],
  ['2.4', 'GitHub updates', 'Open Settings to explore the first in-app updater.'],
  ['2.3', 'Day and night', 'Select a car and switch between light and dark palettes.'],
  ['2.2', 'WagonR Sport', 'Choose the sporty WagonR, then replay its animation.'],
  ['2.1', 'Original dashboard', 'Try the original car themes and select a simulated speed.']
].sort((a,b)=>compareVersion(b[0],a[0]));
const tests = [
  ['2.6.2', 'Bluetooth player and return shortcut'],
  ['2.6.1', 'Theme check and player choice'],
  ['2.5.1', 'Bluetooth link test'],
  ['2.4.1', 'Bluetooth audio test']
];
const find = id => document.getElementById(id);
for (const [version, name, , status] of versions) {
  const choice=document.createElement('a');
  choice.href='#'+version;
  if(status==='Test') choice.classList.add('test');
  choice.innerHTML='<b>'+version+'</b> '+name+(status?'<small>'+status+'</small>':'');
  find('history').append(choice);
  const label=version+' · '+name+(status?' ('+status+')':'');
  find('picker').add(new Option(label,version));
}
for (const [version,name] of tests) {
  const link=document.createElement('a');
  link.href=releases+'/tag/v'+version;
  link.target='_blank';
  link.rel='noopener';
  link.textContent=version+' · '+name+' ↗';
  find('tests').append(link);
}
// A sandboxed preview cannot access localStorage. Pass only the selected
// timers, keeping older demos and every other preference isolated.
const shuffleKey='quietdrive.preview.shuffle';
const allowedSeconds=[0,30,300,600,900];
const expressionKey='quietdrive.preview.expressionMs';
window.addEventListener('message',event=>{
  const viewer=find('viewer');
  if(event.source!==viewer.querySelector('iframe')?.contentWindow)return;
  const version=viewer.dataset.version;
  try{
    if(compareVersion(version,'2.6.9')>=0 && event.data?.type==='quietdrive.shuffle' && allowedSeconds.includes(event.data.seconds)){
      localStorage.setItem(shuffleKey,String(event.data.seconds));
    }
    if(compareVersion(version,'2.6.10')>=0 && event.data?.type==='quietdrive.expression' && [3000,5000].includes(event.data.ms)){
      localStorage.setItem(expressionKey,String(event.data.ms));
    }
  }catch{ /* Private browsing. */ }
});
function show() {
  const [version,name,hint,status]=versions.find(row=>row[0]===location.hash.slice(1)) || versions[0];
  const viewer=find('viewer');
  if (viewer.dataset.version===version) return;
  if (find('race').getAttribute('aria-pressed')==='true') find('race').click();
  find('race').hidden=compareVersion(version,'2.6.4')>=0;
  viewer.dataset.version=version;
  viewer.classList.toggle('early',compareVersion(version,'2.5')<0);
  find('picker').value=version;
  for (const anchor of find('history').children) {
    if (anchor.hash==='#'+version) anchor.setAttribute('aria-current','page');
    else anchor.removeAttribute('aria-current');
  }
  const label='Quiet Drive '+version;
  document.title=label+' · '+name+' · Dashboard archive';
  const test=status==='Test';
  const latest=status==='Latest stable';
  find('kind').textContent=latest?'Stable '+version+' simulation.':
    test?'Test simulation based on 2.6.':'Original '+version+' preview.';
  find('hint').textContent=hint;
  find('download').textContent='Download '+version+(test?' · Test':latest?' · Stable':'');
  find('notes').href=releases+'/tag/v'+version;
  const apk=releases+'/download/v'+version+'/QuietDrive-'+version;
  find('animated').href=apk+'.apk';
  find('still').href=apk+'-Static.apk';
  const frame=document.createElement('iframe');
  frame.title=label+' interactive dashboard';
  frame.setAttribute('sandbox','allow-scripts allow-popups allow-popups-to-escape-sandbox allow-downloads');
  const loading=find('loading');
  loading.hidden=false;
  loading.textContent='Loading '+label+'…';
  frame.addEventListener('load',()=>{
    if (frame.isConnected) loading.hidden=true;
  },{once:true});
  frame.src='previews/'+version+'.html';
  find('popout').href=frame.src;
  if(compareVersion(version,'2.6.9')>=0){
    try{
      const stored=localStorage.getItem(shuffleKey);
      const shuffle=stored==='on' || allowedSeconds.some(s=>s>0 && String(s)===stored)?stored:'';
      const fast=compareVersion(version,'2.6.10')>=0 && localStorage.getItem(expressionKey)==='3000';
      if(shuffle||fast)frame.src+='#'+shuffle+(fast?',3000':'');
    }catch { /* Storage is optional. */ }
  }
  viewer.replaceChildren(frame);
}
find('picker').addEventListener('change',e=>{ location.hash=e.target.value; });
window.addEventListener('hashchange',show);
show();
