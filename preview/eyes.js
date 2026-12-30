// Quiet Drive • windshield choreography. Coordinates use the 836 × 470 cutouts.
// Each eye has an iris ellipse, two glass edges and a contact curve for the lids.
(() => {
  'use strict';
  const rigs={
    wagon:{
      lid:['#dedee6','#faf9fa','#a5b0bf'],ink:'#142233',line:3,white:[['#ece9ed','#ebe7ed','#f2ecf0'],['#efe9eb','#eceaed','#d9dce5']],
      step:8, lead:1, bias:-1,
      iris:'M235 151C260 132 300 140 360 156C394 131 445 115 486 123L466 186Q420 177 357 185Q297 176 215 186Z',
      glass:'M236 146C253 127 301 132 360 151C395 124 444 107 487 116L466 186Q420 177 357 185Q297 176 215 186Z',
      eyes:[
        [[326,156,29.3,24.4,-.68],[234,150,257,130,307,138,360,154],[213,187,252,183,309,179,357,186],[222,174,258,151,310,147,358,170]],
        [[422.5,151.3,33.9,27.8,-.68],[360,154,397,129,442,111,486,120],[357,186,396,179,441,180,467,186],[358,170,395,141,436,140,473,163]]
      ]},
    flash:{
      lid:['#b52232','#df3031','#912135'],ink:'#531d2c',line:2,white:[['#adb3c5','#b4bac9','#c1c3d0'],['#c1c6d3','#c4c6d0','#c8c9ce']],
      step:8.6,lead:1,bias:1,slope:-.06,
      glass:'M313 143Q336 130 376 142L375 148C404 138 462 132 499 150L492 182Q491 188 483 188L471 186L469 179L462 178L459 186Q415 176 376 183L335 189L273 190Z',
      eyes:[
        [[326.7,168.8,24.2,11.7,-.67],[310,146,328,136,356,137,374,145],[273,191,302,190,331,190,353,187],[289,177,310,160,343,152,362,167]],
        [[397.3,164.5,25.5,13.5,-.50],[373,151,415,138,462,138,501,153],[353,187,396,180,449,180,491,192],[362,167,400,154,452,146,497,172]]
      ]},
    storm:{
      lid:['#191921','#34333c','#24232d'],ink:'#0d0d14',line:1.7,white:[['#f7f1ee','#f9f3f1','#fcf7f5'],['#fdf6f1','#fdf6f3','#fffaf6']],
      step:12,lead:0,bias:1,
      iris:'M256 125Q312 121 360 125Q421 122 505 125L525 143L346 145C322 147 320 130 255 144Z',
      glass:'M256 124Q312 119 360 124Q421 120 505 124L525 143L346 145C322 147 320 130 255 144Z',
      eyes:[
        [[320.5,131,22.6,12.6,.17],[256,124,293,120,332,121,360,124],[254,145,310,131,311,147,362,145],[255,137,282,129,329,126,361,136]],
        [[398,131,22.3,12.4,.19],[360,124,414,121,471,121,505,124],[362,145,414,145,469,143,525,144],[361,136,401,127,477,128,517,137]]
      ]},
    king:{
      lid:['#2ab4e0','#58cdf0','#148db6'],ink:'#14486a',line:2,white:[['#c2d5e3','#cfdef1','#daecf1'],['#e4f3fb','#f4fcff','#fcffff']],
      step:6.2,lead:1,bias:1,
      iris:'M292 198Q306 185 370 192L374 196Q473 187 513 201L525 217Q464 215 386 219Q338 217 292 221Z',
      glass:'M292 194Q307 181 369 187L374 191Q473 182 511 198L525 217Q464 215 386 219Q338 217 292 221Z',
      eyes:[
        [[317.5,203.9,18.7,13.4,.35],[291,198,304,186,337,186,372,192],[291,221,315,219,344,217,374,220],[291,207,318,199,347,197,373,208]],
        [[404.3,202.8,18.4,14.2,.26],[372,194,425,190,480,188,514,200],[374,220,421,217,456,215,527,217],[373,208,411,198,465,197,523,210]]
      ]},
    tow:{
      lid:['#b56c45','#d08a5a','#8f462d'],ink:'#543225',line:2.4,white:[['#fffbd9','#fffcdc','#fffde0'],['#fffdeb','#ffffef','#fffff8']],
      step:9,lead:0,bias:-1,slope:.08,
      glass:'M334 77Q341 53 425 68L426 78Q467 79 485 119L478 165Q448 155 388 165Q334 143 309 143Z',
      eyes:[
        [[366.6,145.4,16.2,16.4,.21],[331,84,343,58,392,62,425,70],[308,143,337,145,361,155,389,165],[313,136,335,119,377,123,396,141]],
        [[421.5,149.7,16.8,16,.48],[424,80,453,82,472,93,485,124],[389,165,423,159,454,157,479,166],[396,141,425,126,456,129,482,146]]
      ]},
    coast:{
      lid:['#91adcd','#b4d4f4','#7293be'],ink:'#293a54',line:3,white:[['#e9fcfa','#e8fcfd','#f3ffff'],['#fbffff','#fdffff','#ffffff']],
      step:11,lead:0,bias:-1,slope:.06,
      glass:'M260 102C299 61 361 74 416 101C472 85 537 105 587 141L603 179Q549 169 418 162L256 157Z',
      eyes:[
        [[348.2,134,30.3,21,.26],[257,107,299,76,359,83,416,107],[255,157,314,158,368,160,416,162],[256,135,298,111,356,113,416,143]],
        [[461.2,143.7,30.6,21,.23],[416,107,472,100,542,107,591,149],[416,162,471,164,546,169,604,180],[416,143,470,120,524,124,598,167]]
      ]}
  };
  // The track and pearl cutouts share geometry with different framing and paint.
  const f=rigs.flash;
  rigs.pearl={...f,lid:['#b5bac5','#d3d6de','#afb5bf'],ink:'#3c4152',step:7,lead:0,bias:-1,offset:[18,50]};
  const ease=x=>x<=0?0:x>=1?1:x*x*(3-2*x);
  function gradient(c,x,y,r,b,colors){
    const g=c.createLinearGradient(x,y,r,b);
    g.addColorStop(0,colors[0]); g.addColorStop(.51,colors[1]); g.addColorStop(1,colors[2]); return g;
  }
  function iris(c,img,rig,eye,dx,dy){
    if(Math.abs(dx)+Math.abs(dy)<.02)return;
    const [x,y,a,b,theta]=eye[0], [ox,oy]=rig.offset||[0,0];
    c.save();
    // Erase just the area swept by the original eye, then move the intact iris.
    c.beginPath();c.ellipse(x,y,a+3.7,b+2.6,theta,0,Math.PI*2);
    c.fillStyle=rig===rigs.storm?gradient(c,0,122,0,140,['#ded6d0','#faf5f2','#f9f5f3']):gradient(c,x-a,y,x+a,y,rig.white[eye===rig.eyes[0]?0:1]);
    const baseAlpha=c.globalAlpha, distance=Math.abs(dx)+Math.abs(dy);
    c.globalAlpha=baseAlpha*Math.min(1,distance*1.4);c.fill();
    c.globalAlpha=baseAlpha*Math.min(1,distance*3);
    c.translate(dx,dy);
    c.beginPath();c.ellipse(x,y,a+.5,b+.2,theta,0,Math.PI*2); c.clip();
    c.drawImage(img,-ox,-oy); c.restore();
  }
  function lid(c,r,amounts,upper){
    const amount=Math.max(...amounts);
    if(amount<.002)return;
    const idx=upper?1:2;
    const [left,right]=r.eyes;
    const branches=r.eyes.map((eye,i)=>eye[idx].map((v,k)=>v+(eye[3][k]-v)*amounts[i]));
    const [a,b]=branches;
    // Both lids on this edge follow a continuous arc into the bridge.
    // Let the opening eye's inside control point absorb the wink.
    const primary=amounts[0]>amounts[1]?a:b, n=primary===a?6:0;
    const cx=primary[n],cy=primary[n+1];
    const d=Math.abs(amounts[0]-amounts[1]);
    if(primary===a)b[2]+=(cx-b[2])*.80*d;
    else a[4]+=(cx-a[4])*.80*d;
    const path=new Path2D();path.moveTo(a[0],a[1]);
    path.bezierCurveTo(a[2],a[3],a[4],a[5],cx,cy);
    path.bezierCurveTo(...b.slice(2));
    const fill=new Path2D(path);
    const y=upper?0:290;
    fill.lineTo(650,y);fill.lineTo(175,y);fill.closePath();
    // Continue the arc into the A-pillars, with the outer windshield mask as a stop.
    c.save();c.globalAlpha*=Math.min(1,amount*8);
    c.fillStyle=gradient(c,0,Math.min(left[1][3],right[1][5]),0,Math.max(left[2][7],right[2][7])+5,r.lid);
    c.fill(fill);
    c.lineJoin=c.lineCap='round';
    c.strokeStyle=r.ink;c.lineWidth=r.line*(upper?.91:.48)+amount*.55;
    c.stroke(path); c.restore();
  }
  window.drawEyes=function(c,img,key,mood,t){
    const r=rigs[key];
    if(!r||!(t>0&&t<1))return;
    const beat=(a,b,d,e)=>ease((t-a)/(b-a))*ease((e-t)/(e-d));
    let upper=[0,0],lower=[0,0],gaze=0;
    const lead=r.lead,other=1-lead;
    switch(mood){
      case 0:{
        gaze=r.bias*beat(.03,.20,.52,.82)*.75;
        upper[lead]=lower[lead]=beat(.28,.415,.55,.755);
        upper[other]=.11*beat(.22,.40,.49,.76);
        lower[other]=(key==='tow'?.045:.16)*beat(.24,.44,.50,.75);
        break;
      }
      case 1:{
        gaze=r.bias*(beat(.04,.18,.26,.40)*.61-beat(.26,.40,.73,.89));
        upper[lead]=.65*beat(.24,.45,.63,.83);
        upper[other]=.28*beat(.25,.43,.61,.8);
        lower[lead]=lower[other]=.24*beat(.31,.46,.54,.72);
        break;
      }
      case 2:{
        const h=beat(.07,.215,.29,.46)*.92+beat(.43,.582,.655,.85);
        upper[0]=upper[1]=0;
        lower[0]=lower[1]=h*(key==='tow'?.22:.47);
        gaze=0;break;
      }
      case 3:{
        const first=beat(.10,.231,.286,.435),second=beat(.477,.594,.65,.816);
        upper[lead]=lower[lead]=first;
        upper[other]=lower[other]=second;
        gaze=r.bias*(first-second)*.45;break;
      }
      case 4:{
        gaze=r.bias*(beat(.065,.254,.33,.50)-beat(.34,.515,.67,.89));
        if(key==='wagon'||key==='coast'){
          upper[other]=lower[other]=beat(.42,.56,.63,.78);
        }else if(key==='flash'||key==='king'){
          upper[0]=upper[1]=lower[0]=lower[1]=beat(.31,.423,.46,.57);
        }else if(key==='tow'){
          lower[0]=lower[1]=beat(.23,.43,.65,.82)*.22;
        }else if(key==='pearl'){
          upper[lead]=upper[other]=.54*beat(.31,.48,.60,.76);
        }
        break;
      }
      default:return;
    }
    if(!gaze&&!upper[0]&&!upper[1]&&!lower[0]&&!lower[1])return;
    c.save();
    if(r.offset)c.translate(...r.offset);
    c.clip(r.path||(r.path=new Path2D(r.glass)));
    c.save();
    if(r.iris)c.clip(r.irisPath||(r.irisPath=new Path2D(r.iris)));
    for(let i=0;i<2;i++)iris(c,img,r,r.eyes[i],r.step*gaze,r.step*gaze*(r.slope||0));
    c.restore();
    lid(c,r,lower,false);
    lid(c,r,upper,true);
    c.restore();
  };
})();
