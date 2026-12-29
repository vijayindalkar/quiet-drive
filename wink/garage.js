// Rig the owner's supplied textures in their original coordinates. The small
// animated patches are for desktop previews only. Coordinates are in pixels.
const rigs={
 wagon:{pose:[.47,22,11],rect:[320,104,172,220],step:61},
 flash:{pose:[.5,-18,-50],rect:[292,18,294,108],step:65},
 storm:{pose:[.45,-110,-106],rect:[246,114,296,42],step:70},
 king:{pose:[.72,-69,-48],rect:[244,255,174,189],step:70},
 tow:{pose:[.526,-20,-117],rect:[90,107,196,186],step:62,mirror:true},
 coast:{pose:[1.05,-42,21],rect:[0,12,342,374],step:83,mirror:true}
};
const silhouettes={
 storm:'M309 750Q307 695 335 617Q357 570 413 519L585 539L598 552L589 533L383 498L373 481L372 472L406 487L579 518L661 517L687 488Q755 387 829 413Q963 397 1218 414Q1268 401 1312 438L1433 557L1512 561Q1713 535 1759 535Q1795 534 1838 555Q1940 580 2013 675Q2049 711 2042 755L2031 851Q2026 927 2013 973Q2035 998 1953 1026Q1826 1099 1651 1098L1460 1103L1178 1114L1016 1094Q991 1144 891 1145Q776 1149 689 1029L551 995L381 974Q327 964 328 818Z M625 555L614 533L645 533Z',
 king:'M219 393 Q219 351 224 339 L241 336 L252 132 Q252 114 283 114 Q425 111 490 119 Q517 121 529 139 L588 256 Q739 260 777 293 L840 382 L913 398 Q920 382 974 398 L999 407 Q1126 433 1132 526 Q1138 579 1059 605 Q1030 648 965 651 Q921 652 901 636 Q777 645 674 644 Q650 674 614 675 H522 Q491 662 464 611 L362 578 Q351 611 285 606 C262 607 242 568 244 487 Q219 431 219 393 Z M272 337 L325 337 Q397 273 423 268 Q464 254 554 256 L518 143 Q512 125 489 124 Q427 119 280 119 Q262 119 262 135 Z',
 coast:'M94 194 Q98 137 143 120 L179 111 L211 68 Q245 18 291 10 Q414 -8 522 32 Q558 43 613 134 Q638 130 639 140 Q638 150 620 151 Q695 156 732 184 Q786 237 779 288 C772 315 755 343 726 359 Q709 388 625 388 C553 383 473 374 410 354 Q396 401 352 400 C284 406 266 398 243 334 L234 323 Q218 317 201 316 Q199 344 139 340 C110 343 87 336 94 194 Z'
};
function garageMovie(key,img) {
  const {pose:[s,dx,dy],rect,step,mirror}=rigs[key];
  const make=(width,height)=>Object.assign(document.createElement('canvas'),{width,height});
  const poster=make(836,470),base=poster.getContext('2d');
  base.imageSmoothingQuality='high';
  base.setTransform(s,0,0,s,dx,dy);
  if(key==='wagon')base.drawImage(img,0,0);
  else if(key==='flash')base.drawImage(dashboardLayer(img),0,0);
  else {
    const mask=key==='tow'?towPath():new Path2D(silhouettes[key]);
    base.save();base.clip(mask,'evenodd');base.drawImage(img,0,0);base.restore();
    // Perspective puts the far tire higher on screen. Join both contact
    // patches with one sloped penumbra, baked once into the shared poster.
    base.save();base.resetTransform();base.globalCompositeOperation='destination-over';
    const shadow=(x,y,w,h,angle=0,alpha=.84)=>{
      base.save();base.translate(x,y);base.rotate(angle);base.scale(w,h);base.globalAlpha=alpha;
      const stop=base.createRadialGradient(0,0,0,0,0,1);
      stop.addColorStop(0,'#020307');stop.addColorStop(.48,'#070a10ac');stop.addColorStop(1,'#10151b00');
      base.fillStyle=stop;base.fillRect(-1,-1,2,2);base.restore();
    };
    if(key==='king'){
      // The supplied photograph ends just above the tire's contact patch.
      base.fillStyle='#20151a';
      base.beginPath();base.ellipse(338,428,44,17,0,0,Math.PI*2);base.fill();
      shadow(337,444,90,12);shadow(149,389,70,11);shadow(624,421,76,11);
      shadow(405,414,364,32,.052);shadow(223,402,157,26,.25,.62);
    }else if(key==='coast'){
      shadow(115,379,104,14);shadow(292,443,112,13);shadow(634,425,110,14);
      shadow(218,400,188,30,.28);shadow(478,420,340,34,-.015);
    }else if(key==='storm'){
      shadow(64,333,78,10);shadow(288,410,122,15);
      shadow(210,363,223,31,.31);shadow(487,388,322,30,-.015);
    }else{
      shadow(416,430,320,32);shadow(207,447,99,13);shadow(439,449,103,13);shadow(601,423,74,11);
    }
    base.restore();
  }
  const patch=make(rect[2],rect[3]),c=patch.getContext('2d');
  const ease=x=>x<0?0:x>1?1:x*x*(3-2*x);
  function flare(x,y,r,amt,rgb) {
    c.save();c.globalCompositeOperation='lighter';c.globalAlpha=amt;
    const g=c.createRadialGradient(x,y,0,x,y,r);
    for(const [p,a] of [[0,1],[.13,.92],[.33,.54],[.5,.23],[1,0]])g.addColorStop(p,'rgba('+rgb+','+a+')');
    c.fillStyle=g;c.fillRect(x-r,y-r,2*r,2*r);c.restore();
  }
  const wagon=t=>{
    // Upper and lower lids meet in a cheeky upward arc, inside the windscreen.
    const p=ease((t-.05)/.24)*ease((.73-t)/.26);
    if(p>.005){
      c.save();
      c.clip(new Path2D('M719 300 C793 249 889 213 985 225 L941 368 Q832 355 720 370 Z'));
      c.globalAlpha=Math.min(1,p*6);
      const lid=c.createLinearGradient(0,223,0,369);
      lid.addColorStop(0,'#d0cfda');lid.addColorStop(.56,'#f6f4f6');lid.addColorStop(1,'#9ba5b1');
      c.lineCap='round';c.lineWidth=6+3*p;c.strokeStyle='#111e2e';c.fillStyle=lid;
      for(const upper of [false,true]){
        const x=720,y=upper?304+24*p:374-46*p;
        const edge=new Path2D();
        edge.moveTo(x,y);
        if(upper)edge.bezierCurveTo(793+10*p,253+21*p,889+2*p,217+50*p,985,230+82*p);
        else edge.bezierCurveTo(803,362-88*p,891,362-95*p,985,373-61*p);
        const fill=new Path2D(edge);fill.lineTo(988,upper?140:375);fill.lineTo(720,upper?140:375);fill.closePath();
        c.fill(fill);c.stroke(edge);
      }
      c.restore();
    }
    const a=Math.pow(Math.sin(Math.PI*ease((t-.36)/.63)),2);
    if(a>.001){
      flare(768,517,109,a*.77,'174,239,255');flare(768,517,49,a,'255,254,240');
      c.save();c.translate(768,517);c.scale(a,a);c.globalAlpha=a;c.fillStyle='#fff';
      c.fill(new Path2D('M-88 0 Q-5 -5 0 -59 Q4 -4 88 0 Q5 3 0 59 Q-4 4 -88 0Z'));c.restore();
    }
  };
  const flash=t=>{
    // A single warm reflection chases the individual amber lenses.
    for(const [x,y] of [[730,301],[751,299],[769,298],[1023,282],[1044,280],[1067,280],[1091,279]]){
      const amount=Math.exp(-Math.pow((t-.22-(x-730)/648)/.16,2));
      flare(x,y,71,amount*.66,'255,113,9');
      flare(x,y,28,amount,'255,198,66');
    }
  };
  const storm=t=>{
    // Move both irises together behind the fixed brow.
    c.clip(new Path2D('M814 516Q894 503 1006 511L1045 514Q1235 506 1366 514L1406 554L1015 557L954 545Q912 531 811 555Z'));
    const x=-32*ease(t*5)+68*ease((t-.30)*4)-36*ease((t-.75)*4);
    for(const [u,v] of [[956,526],[1129,527]]){
      const g=c.createLinearGradient(u,508,u,557);
      g.addColorStop(0,'#beb4ad');g.addColorStop(.24,'#efe7e3');g.addColorStop(1,'#fff6f3');
      if(u===956){c.fillStyle=g;c.fillRect(808,502,600,59);}
      c.save();c.translate(x,0);c.beginPath();c.ellipse(u,v,50,29,.18,0,Math.PI*2);c.clip();
      c.drawImage(img,0,0);c.restore();
    }
  };
  const king=t=>{
    // Project the rim around a vertical kingpin. The tire and fender
    // overlap the rim, so their screen-space boundary stays fixed.
    const yaw=.215*Math.sin(4*Math.PI*t)*Math.sin(Math.PI*t);
    if(Math.abs(yaw)<.009)return;
    const wheel=new Path2D('M456 504 C457 467 474 443 498 443 C533 443 557 469 562 512 C569 568 574 631 602 637 L646 644 Q639 662 610 675 L514 675 C466 630 448 593 456 504 Z');
    const face=new Path2D('M459 506 Q461 452 499 445 Q545 451 558 510 C565 560 572 631 599 640 L640 648 L611 673 L526 673 C471 635 456 591 459 506 Z');
    const stretch=Math.cos(yaw)-1.25*Math.sin(yaw);
    c.save();c.clip(new Path2D(silhouettes.king),'evenodd');c.clip(wheel);
    c.fillStyle='#170f13';c.fillRect(450,439,205,242);
    // Tread revealed as the wheel turns away from the camera.
    const rubber=c.createLinearGradient(451,0,504,0);
    rubber.addColorStop(0,'#0f0c14');rubber.addColorStop(.38,'#30252a');rubber.addColorStop(1,'#160f15');
    c.fillStyle=rubber;c.fillRect(451,456,70,196);
    c.lineWidth=1.8;c.strokeStyle='#161018';
    c.stroke(new Path2D('M479 448 C454 511 460 637 537 681 M490 448 C460 516 469 632 546 680'));
    c.translate(550+28*Math.sin(yaw),556);
    c.transform(stretch,0,.09,1,0,0);
    const wheelFace=flip=>{
      c.save();c.scale(flip,1);c.transform(1,0,-.09,1,0,0);c.translate(-550,-556);
      c.clip(face);c.drawImage(img,0,0);c.restore();
    };
    // Extend the silver rim behind the nose with its symmetric half.
    c.save();c.beginPath();c.ellipse(0,0,65,83,0,0,Math.PI*2);c.clip();wheelFace(-1);c.restore();
    wheelFace(1);
    c.restore();
  };
  const tow=t=>{
    const warm=ease(t*1.38);
    flare(391,593,168,warm*.77,'255,151,44');
    flare(391,593,71,warm,'255,238,174');
    flare(391,593,39,warm,'255,255,234');
    c.beginPath();c.ellipse(391,593,25,29,.15,0,Math.PI*2);c.fillStyle='rgba(255,255,211,'+warm*.77+')';c.fill();
  };
  const coast=t=>{
    // The hinge lies along the front pillar. Project an outward swing
    // into the camera plane, letting the trailing edge approach the viewer.
    const door=new Path2D('M168 121 Q180 114 192 105 Q232 25 269 24 Q279 24 278 33 L267 129 L243 145 Q237 151 237 298 L170 281 Q152 216 148 168 Q147 135 168 121Z');
    const phase=ease(t),a=.59*phase;
    if(a<.01)return;
    c.save();c.clip(door);
    const inside=c.createLinearGradient(159,27,194,291);
    inside.addColorStop(0,'#24354d');inside.addColorStop(.55,'#101a29');inside.addColorStop(1,'#080c14');
    c.fillStyle=inside;c.fillRect(135,13,160,305);
    c.fillStyle='#243044';
    c.fill(new Path2D('M245 153 Q210 155 194 174 L191 182 Q217 166 244 167Z'));
    c.strokeStyle='#121925';c.lineWidth=4;
    c.stroke(new Path2D('M244 175 Q219 155 218 176 Q218 199 240 205'));
    c.lineWidth=7;c.strokeStyle='#314261';c.stroke(door);
    c.fillStyle='#28374d';c.fill(new Path2D('M174 271L160 175Q162 159 179 181L203 249L238 261L237 292Z'));
    c.strokeStyle='#617796';c.lineWidth=2;c.stroke(new Path2D('M184 266L229 279'));c.restore();
    const sx=Math.cos(a)+1.21*Math.sin(a),depth=Math.sin(a);
    c.save();c.translate(252,139);
    c.transform(sx,-.18*depth,.06*(sx-1)+.035*depth,1+.035*depth,-71*depth,6*depth);
    c.translate(-252,-139);
    c.save();c.translate(9*depth,4*depth);c.fillStyle='#192538';c.fill(door);
    c.strokeStyle='#394865';c.lineWidth=1.2;c.stroke(door);c.restore();
    c.save();c.clip(door);c.drawImage(img,0,0);
    const gloss=c.createLinearGradient(148,190,265,190);
    gloss.addColorStop(0,'#284585');gloss.addColorStop(.52,'#e6f2ff');gloss.addColorStop(1,'#6a9cde');
    c.globalAlpha=.18*phase;c.fillStyle=gloss;c.fillRect(144,13,143,295);
    c.globalAlpha=.28*phase;c.fillStyle='#1a3150';
    c.fill(new Path2D('M196 99Q236 28 267 28 Q277 27 275 37 L263 108 Q229 91 196 99Z'));
    c.restore();
    c.strokeStyle='rgba(22,39,62,'+phase*.7+')';c.lineWidth=1.3;c.stroke(door);c.restore();
  };
  return i=>{
    if(i<0)return poster.toDataURL('image/webp',.94);
    c.resetTransform();c.clearRect(0,0,patch.width,patch.height);
    c.save();
    c.setTransform(s,0,0,s,dx-rect[0],dy-rect[1]);
    ({wagon,flash,storm,king,tow,coast})[key]((i+.5)/(mirror?10:20));c.restore();
    return patch.toDataURL('image/webp',key==='coast'?.89:.94);
  };
}
