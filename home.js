// Home header uses 1024 × 576 native layout units on the 1280 × 720 preview.
// Other pages use the original artwork and retain their existing hit targets.
function homeHeader(){
  const action=(key,x,w,content,extra='')=>
    '<button data-do="'+key+'" aria-label="'+actions[key]+'" style="left:'+x*1.25+'px;width:'+w*1.25+'px" '+extra+'>'+content+'</button>';
  const tab=(key,x,w,glyph)=>action(key,x,w,'<span>'+glyph+actions[key]+'</span>');
  const circle=(key,x,glyph)=>action(key,x,80,'<i>'+glyph+'</i>');
  const bolt='<svg viewBox="0 0 32 32" aria-hidden="true"><path d="M17 2h12l-9.8 10.6H27L8.2 30l4.4-12H5z"/></svg>';
  const gear='<svg viewBox="0 0 32 32" aria-hidden="true"><path d="M14 2h4l1 4 3 1 4-1 2 4-3 3 1 3-1 3 3 3-2 4-4-1-3 1-1 4h-4l-1-4-3-1-4 1-2-4 3-3-1-3 1-3-3-3 2-4 4 1 3-1Z"/><circle cx="16" cy="16" r="5"/></svg>';
  const waveform='<svg viewBox="0 0 32 32" aria-hidden="true"><path d="M5 11v14m7-19v19m8-16v16m7-12v12" stroke-width="4.4"/></svg>';
  return '<nav class="dash-head" aria-label="Home navigation">'+
    tab('home',24,144,icon('home'))+tab('bluetooth',176,188,icon('bt'))+tab('player',372,208,waveform)+
    '<button id="race" aria-pressed="false" title="Ka-Chow!"><span>'+bolt+'Ka-Chow!</span></button>'+
    (preferences[wifiLabel]?action('wifi',748,80,wifiIcon):'')+
    circle('theme',836,'<b class="stripes"></b>')+circle('settings',924,gear)+'</nav>';
}
