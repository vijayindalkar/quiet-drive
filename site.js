'use strict';
const releases = 'https://github.com/vijayindalkar/quiet-drive/releases';
const versions = [
  ['2.6.9', 'Shuffle timer', 'Choose a timer in Settings → Shuffle themes. Link the Bluetooth player to try Auto titles with sample tracks.', 'Latest test'],
  ['2.6.8', 'Maps Go', 'Open Settings → Recommended apps. Google Maps Go requires Chrome and opens in Google Play.', 'Test'],
  ['2.6.7', 'Photo finish', 'Tap the lightning bolt on Home. Watch Lightning McQueen stretch his tongue across the line just ahead of WagonR.', 'Test'],
  ['2.6.6', 'Theme relay', 'Choose a car to see the handoff. Seven cars roll in and perform five expressions. The others appear behind a checkered flag.', 'Test'],
  ['2.6.5', 'Flash Red', 'Select Flash Red or WagonR to see it roll in. Tap the lightning bolt on Home to race both cars.', 'Test'],
  ['2.6.4', 'Home race', 'Tap Ka-Chow! on Home to race Flash Red and WagonR. Tap again or press Escape to stop.', 'Test'],
  ['2.6.3', 'Factory Bluetooth', 'Try Audio player → Link Bluetooth → Use Bluetooth, then request a sample title.', 'Test'],
  ['2.6', 'Wi-Fi and updates', 'Tap Wi-Fi on Home or open Settings to explore recommended apps and update options.', 'Stable'],
  ['2.5', 'Theme shuffle', 'Try theme shuffle in Settings or see the connected and saved devices in Bluetooth.'],
  ['2.4', 'GitHub updates', 'Open Settings to explore the first in-app updater.'],
  ['2.3', 'Day and night', 'Select a car and switch between light and dark palettes.'],
  ['2.2', 'WagonR Sport', 'Choose the sporty WagonR, then replay its animation.'],
  ['2.1', 'Original dashboard', 'Try the original car themes and select a simulated speed.']
];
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
  if(status==='Test' || status==='Latest test') choice.classList.add('test');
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
// interval, keeping older demos and every other preference isolated.
const shuffleKey='quietdrive.preview.shuffle';
const allowedSeconds=[0,30,300,600,900];
window.addEventListener('message',event=>{
  const viewer=find('viewer');
  if(viewer.dataset.version!=='2.6.9' || event.source!==viewer.querySelector('iframe')?.contentWindow ||
    event.data?.type!=='quietdrive.shuffle' || !allowedSeconds.includes(event.data.seconds))return;
  try {localStorage.setItem(shuffleKey,String(event.data.seconds));} catch { /* Private browsing. */ }
});
function show() {
  const [version,name,hint,status]=versions.find(row=>row[0]===location.hash.slice(1)) || versions[0];
  const viewer=find('viewer');
  if (viewer.dataset.version===version) return;
  if (find('race').getAttribute('aria-pressed')==='true') find('race').click();
  find('race').hidden=['2.6.4','2.6.5','2.6.6','2.6.7','2.6.8','2.6.9'].includes(version);
  viewer.dataset.version=version;
  viewer.classList.toggle('early',Number.parseFloat(version)<2.5);
  find('picker').value=version;
  for (const anchor of find('history').children) {
    if (anchor.hash==='#'+version) anchor.setAttribute('aria-current','page');
    else anchor.removeAttribute('aria-current');
  }
  const label='Quiet Drive '+version;
  document.title=label+' · '+name+' · Dashboard archive';
  const test=status==='Latest test'||status==='Test';
  find('kind').textContent=test?'Test simulation based on 2.6.':'Original '+version+' preview.';
  find('hint').textContent=hint;
  find('download').textContent='Download '+version+(test?' · Test':'');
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
  if(version==='2.6.9'){
    try{
      const stored=localStorage.getItem(shuffleKey);
      if(stored==='on' || allowedSeconds.some(s=>s>0 && String(s)===stored))frame.src+='#'+stored;
    }catch { /* Storage is optional. */ }
  }
  viewer.replaceChildren(frame);
}
find('picker').addEventListener('change',e=>{ location.hash=e.target.value; });
window.addEventListener('hashchange',show);
show();
