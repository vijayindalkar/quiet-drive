  // The full 633 × 484 McQueen pose is race-only. Reuse the garage's WagonR.
  const mcqueenTexture=MCQUEEN_TEXTURE;
  const silhouette=new Path2D(
    'M19 216 C19 161 49 146 98 140 L139 136 C157 91 168 42 192 34 C240 15 311 8 382 3 '+
    'L414 15 C470 -1 475 -1 480 6 C501 40 522 64 522 109 C561 94 606 136 627 191 '+
    'Q635 209 616 220 L578 248 Q552 260 516 222 L500 226 C487 291 475 337 435 329 '+
    'L409 325 L363 351 Q351 396 331 404 Q321 407 288 393 L274 399 Q279 434 269 440 '+
    'L214 479 C185 497 132 432 110 368 C50 350 45 323 26 269 Q19 250 19 216Z');
  const glint=new Path2D('M-14 0L-2 -2L0 -17L2 -2L14 0L2 2L0 17L-2 2Z');
  const slope=2.4,checkWidth=3*22,stripe=y=>-300+(y-171)*slope;

  function road(c,half,t){
    const fade=smooth(t*10)*smooth((1-t)*10);
    c.save();c.globalAlpha=fade;
    const asphalt=c.createLinearGradient(0,0,0,320);
    asphalt.addColorStop(0,'#07091200');asphalt.addColorStop(.47,'#232531e7');
    asphalt.addColorStop(.75,'#0c101bef');asphalt.addColorStop(1,'#0e101368');
    c.fillStyle=asphalt;c.fillRect(-half,0,2*half,320);
    c.beginPath();c.moveTo(-half,314);c.lineTo(half,314);
    c.strokeStyle='#fff2bd73';c.lineWidth=1.35;c.stroke();
    c.beginPath();
    for(let x=-half-85+(t*235)%85;x<half;x+=85){c.moveTo(x,187);c.lineTo(x+51,187);}
    c.strokeStyle='#fff2bd58';c.lineWidth=2;c.stroke();
    c.beginPath();c.rect(-half,12,2*half,308);c.clip();
    c.transform(1,0,slope,1,stripe(171),171);c.scale(checkWidth/3,12);c.transform(1,-.38,0,1,0,0);
    c.fillStyle='#111420f7';c.fillRect(-3,-16,3,29);
    c.fillStyle='#fff7e5eb';
    for(let i=-3;i<0;i++)for(let j=-16;j<13;j++)if((i+j)%2===0)c.fillRect(i,j,1,1);
    c.restore();
  }
  function shadow(c,x,y,w,h,alpha){
    c.save();c.translate(x,y);c.scale(w,h);c.globalAlpha=alpha;
    const shade=c.createRadialGradient(0,0,0,0,0,1);
    shade.addColorStop(0,'#09090cd6');shade.addColorStop(1,'#09090c00');
    c.fillStyle=shade;c.fillRect(-1,-1,2,2);c.restore();
  }
  function tongue(c,k){
    // Both sides are anchored inside the mouth on the reference drawing.
    const end=329-512*k,low=405+65*k;
    c.save();c.lineJoin='round';c.globalAlpha=smooth(k*6);
    c.beginPath();c.moveTo(227,325);
    c.bezierCurveTo(226,306,274,300,290,287);
    c.bezierCurveTo(304,277,330,255,338,256);
    c.quadraticCurveTo(359,277,363,349);
    c.bezierCurveTo(360,379,341-22*k,405,329-35*k,410);
    c.bezierCurveTo(325-90*k,410+7*k,end+74*k,low+9*k,end,low);
    c.bezierCurveTo(end-24-44*k,low-2,end-79+3*k,low-43,end-88+59*k,low-60);
    c.bezierCurveTo(end-101+123*k,low-84,212-52*k,351-15*k,227,325);c.closePath();
    c.strokeStyle='#50182b';c.lineWidth=4;c.stroke();
    const rose=c.createLinearGradient(0,296,18,480);
    rose.addColorStop(0,'#53202f');rose.addColorStop(.42,'#b24c60');
    rose.addColorStop(.81,'#ec8085');rose.addColorStop(1,'#ac3c51');
    c.fillStyle=rose;c.fill();
    c.clip();
    c.beginPath();c.moveTo(364,329);
    c.bezierCurveTo(349,374,325,386,284,392);
    c.bezierCurveTo(224,400,end+72*k,low-6,end,low-9);
    c.quadraticCurveTo(end-54,low-14,end-56,low-43);
    c.lineTo(end-120,low);c.lineTo(end-120,low+22);c.lineTo(378,low+22);c.lineTo(378,329);c.closePath();
    c.globalAlpha=k;c.fillStyle='#761f3762';c.fill();
    c.globalAlpha=smooth(k*6);c.beginPath();c.moveTo(297,297);
    c.bezierCurveTo(302-58*k,337,319-212*k,366,end+32*k,low-20);
    c.bezierCurveTo(267-180*k,370,292-62*k,336,297,297);
    c.fillStyle='#74253e6b';c.fill();
    if(k>.5){
      c.beginPath();c.moveTo(end-39,low-41);
      c.quadraticCurveTo(end-28,low-61,end+68,low-68);
      c.quadraticCurveTo(end-19,low-55,end-39,low-33);
      c.globalAlpha=smooth((k-.5)*2);c.fillStyle='#ffc2af9b';c.fill();
    }
    c.restore();
  }
  function embers(c,t){
    c.save();c.translate(249,-118);c.save();c.scale(84,21);
    const heat=c.createRadialGradient(0,0,0,0,0,1);
    heat.addColorStop(0,'#fff094d5');heat.addColorStop(1,'#ff691300');
    c.globalAlpha=200/255;c.fillStyle=heat;c.fillRect(-1,-1,2,2);c.restore();
    for(let i=0;i<36;i++){
      const age=(t*6.5+i*.618034)%1,dx=88+(i*41%136);
      const dy=(i*17%57)-45,tail=(1-age)*.11,y=dy*age+26*age*age;
      c.strokeStyle=i%3===0?'#ffa32b':'#ffed98';c.globalAlpha=244/255*(1-age);
      c.lineWidth=i%5===0?2.2:1.2;
      c.beginPath();c.moveTo(age*dx,y);c.lineTo((age+tail)*dx,y+tail*(dy+52*age));c.stroke();
    }
    c.restore();
  }
  function finish(c,image,x,k,t){
    c.save();c.translate(x,310);embers(c,t);shadow(c,145,-4,178,12,243/255);
    c.scale(.535,.535);c.translate(0,-484);
    c.translate(190,481);c.rotate(-1.7*Math.PI/180*(1-k)*Math.sin(t*28));c.translate(-190,-481);
    c.save();c.clip(silhouette);c.drawImage(image,0,0,633,484);c.restore();
    if(k>0)tongue(c,k);
    c.restore();
    const sparkle=smooth((t-.453)/.037)*smooth((.565-t)/.076);
    if(sparkle>0){
      c.save();c.translate(stripe(302)-checkWidth,302);c.scale(sparkle,sparkle);
      c.fillStyle='#ffd44b';c.fill(glint);c.scale(.64,.64);c.fillStyle='#fff';c.fill(glint);
      c.restore();
    }
  }
  function paint(run,t){
    const {canvas,c,images}=run;
    const w=panel.clientWidth,h=panel.clientHeight-140-170;
    if(canvas.width!==w||canvas.height!==h){
      canvas.width=w;canvas.height=h;canvas.style.height=h+'px';c.imageSmoothingQuality='high';
    }
    c.clearRect(0,0,w,h);
    if(!(t>0&&t<1))return;
    // Share the Android finish plane. Both racers meet the same slanted
    // edge in their lane and the still-mode midpoint catches the reach.
    const u=Math.min(h/320,w/858),half=w/(2*u),d=2*t-1;
    const offset=-(half+470)*d*(.043+.957*d*d);
    const reach=smooth((t-.28)/.204)*(1-smooth((t-.685)/.19));
    const x=offset-305,scale=318/W,roll=(half+165-x)/scale;
    const velocity=(half+470)*2*(.043+2.871*d*d)*1000/duration;
    c.save();c.translate(w/2,h/2-160*u);c.scale(u,u);
    road(c,half,t);
    trails(c,x,171,318,'#5dffdf');
    c.save();c.translate(x,171);c.scale(scale,scale);
    shadow(c,426,0,376,14,1);c.translate(0,-442);
    if(run.still)c.drawImage(images.wagon,0,0,W,H);
    else draw(c,images.wagon,'wagon',roll,velocity/scale/125,{
      heave:1.45*Math.sin(roll/97)+.62*Math.cos(roll/44),
      pitch:-.007*Math.sin(TAU*t)+.002*Math.sin(roll/109)
    });
    c.restore();
    finish(c,images.mcqueen,42+offset+52*(1-smooth((t-.22)/.27)),reach,t);
    burst(c,67,48,136,t);
    c.restore();
  }
