// Only the upper and lower eyelids move. The owner's supplied photo is the single
// source texture. Coordinates are in the original frame to avoid resampling the face.
function winkMovie(source){
  const W=1672,H=941;
  const make=(w=W,h=H)=>Object.assign(document.createElement('canvas'),{width:w,height:h});
  const materialMap=make(),m=materialMap.getContext('2d');
  function zone(color,path){m.fillStyle=color;m.fill(new Path2D(path))}
  // The paint, chrome, lamps, tyres, vinyl, glass and mouth have separate materials.
  const body='M109 649 Q111 611 131 585 Q152 546 193 522 Q212 490 295 484 Q364 479 446 490 L565 479 L661 375 Q689 328 712 326 Q766 298 929 297 Q1074 302 1193 331 Q1257 356 1377 439 L1519 434 L1561 496 L1600 554 L1529 658 L1412 782 L1292 842 L1014 847 L1010 734 Q1036 591 957 533 C898 484 827 537 788 623 Q762 668 759 712 Q740 837 694 848 Q574 864 251 856 C164 853 119 825 115 766 Z';
  zone('#f00',body);
  zone('#000','M109 739L113 739L125 799L136 818L124 815Z M1010 772L1028 733 1236 737L1361 651L1430 755 1394 842L1015 849Z');
  zone('#000','M716 838 C773 748 748 677 805 581 C851 493 945 479 997 573 Q1026 614 1027 738 L977 870 H707 Z');
  zone('#000','M1402 828L1416 697 Q1427 519 1517 523 Q1607 544 1592 779L1548 882H1410Z');
  zone('#000','M808 476 Q850 449 907 469L942 470L942 483L911 478L881 478L865 474L829 489Z');
  zone('#000','M163 655 C226 680 409 672 483 638 C420 710 302 793 163 655Z');
  zone('#000','M479 586L516 554L655 527L692 524L670 554L634 577L607 581Z M129 600 L169 546L199 570L175 613Z');
  zone('#000','M741 310L796 275H1119V308L1072 316L971 305L858 301Z');
  zone('#000','M1073 340 L1216 360L1253 467L1076 479Z M1239 370L1357 441L1271 467Z');
  zone('#000','M1218 747L1439 446L1536 443L1555 533L1358 796L1293 795L1368 641Z');
  // Trim curves at the glass, bonnet pins, mouth and the rear number panel.
  zone('#f00','M1000 329 L1072 311 L1217 352 L1322 403 L1378 446 L1245 482 L1024 498 Z');
  zone('#f00','M733 464L850 447L942 466L955 490L777 508Z M750 302L968 298L1073 309L1076 334L757 340Z');
  zone('#f00','M180 515L660 474L730 477L678 516L550 526L182 533Z M491 562 L631 527L694 522 L689 531 L492 566Z M131 589L181 544L205 562L181 617L122 607Z');
  zone('#f00','M1010 680L1035 721L1029 749L1016 760Z M1015 733L1380 645L1321 739L1015 739Z');
  zone('#f00','M156 649C189 672 386 683 482 637 C433 703 315 805 156 649Z');
  zone('#000','M182 665C289 688 424 665 467 650C390 730 297 755 182 662Z');
  zone('#000','M1520 437L1614 469L1645 612L1520 733L1514 519L1461 488Z');
  zone('#000','M603 580L644 538L687 529L663 558L630 576Z');
  zone('#000','M1008 744L1034 740 L1362 738L1310 871L979 862Z');
  zone('#f00','M479 569L535 543L590 542L534 556Z M158 663Q216 718 295 728L268 756L152 685Z');
  // The door and bonnet lettering reverse to racing red over white.
  zone('#ff0','M1030 541H1217V710H1030Z M328 505L559 481L705 474L655 496L456 504L352 516Z');
  const glCanvas=make(),gl=glCanvas.getContext('webgl2',{preserveDrawingBuffer:true,antialias:false});
  const program=gl.createProgram();
  const compile=(kind,code)=>{
    const shader=gl.createShader(kind);gl.shaderSource(shader,code);gl.compileShader(shader);
    if(!gl.getShaderParameter(shader,gl.COMPILE_STATUS))throw new Error(gl.getShaderInfoLog(shader));gl.attachShader(program,shader);
  };
  compile(gl.VERTEX_SHADER,`#version 300 es
    out vec2 uv;
    void main(){vec2 xy=vec2((gl_VertexID<<1)&2,gl_VertexID&2);
      uv=vec2(xy.x,1.-xy.y);gl_Position=vec4(xy*2.-1.,0.,1.);}`);
  compile(gl.FRAGMENT_SHADER,`#version 300 es
    precision highp float;
    in vec2 uv;out vec4 pixel;uniform sampler2D photo,region;
    void main(){
      vec3 src=texture(photo,uv).rgb;
      vec3 mask=texture(region,uv).rgb;
      float r=src.r,g=src.g,b=src.b;
      float saturation=(r-max(b,g))/max(.001,r);
      float amber=smoothstep(.40,.58,g/max(r,.01))*(1.-smoothstep(.24,.39,b/max(r,.01)));
      float coat=mask.r*smoothstep(.012,.20,saturation)*smoothstep(.068,.31,r)*(1.-amber);
      if(r>.95 && b>.6 && b>g-.08 && mask.r>.5)coat=max(coat,smoothstep(.005,.050,r-g));
      float ink=mask.g*smoothstep(.42,.96,min(g,b));
      float lum=r*.69+g*.148+b*.10+.199;
      lum-=.09*(1.-smoothstep(.43,.78,r));
      lum=lum<.919?lum:.919+.088*(1.-exp(-11.36*(lum-.919)));
      vec3 flakes=fract(gl_FragCoord.xyx*vec3(.1009,.1207,.1419));
      flakes+=dot(flakes,flakes.zxy+43.2);
      float k=fract((flakes.x+flakes.y)*flakes.z);
      float iridescence=smoothstep(.96,.999,k);
      float pearl=lum+.009*(k-.5)+.042*iridescence;
      vec3 white=vec3(pearl)+vec3(-.014,.001,.027)*(1.-smoothstep(.67,.995,lum));
      white+=vec3(.012,.005,-.005)*smoothstep(.85,1.,lum);
      vec3 result=mix(src,white,coat);
      result=mix(result,vec3(.858,.043,.065),ink);
      pixel=vec4(result,1.);
    }`);
  gl.linkProgram(program);if(!gl.getProgramParameter(program,gl.LINK_STATUS))throw Error(gl.getProgramInfoLog(program));gl.useProgram(program);
  for(const [index,id,input] of [[0,'photo',source],[1,'region',materialMap]]){
    const tex=gl.createTexture();
    gl.activeTexture(gl.TEXTURE0+index);gl.bindTexture(gl.TEXTURE_2D,tex);
    gl.texParameteri(gl.TEXTURE_2D,gl.TEXTURE_MIN_FILTER,gl.NEAREST);gl.texParameteri(gl.TEXTURE_2D,gl.TEXTURE_MAG_FILTER,gl.NEAREST);
    gl.texImage2D(gl.TEXTURE_2D,0,gl.RGBA,gl.RGBA,gl.UNSIGNED_BYTE,input);
    gl.uniform1i(gl.getUniformLocation(program,id),index);
  }
  gl.drawArrays(gl.TRIANGLES,0,3);
  const stage=make(),c=stage.getContext('2d');
  const line=(a,b,t)=>a+(b-a)*t;
  const contour=new Path2D('M781 397 C867 377 937 367 1035 400 C1030 419 1027 456 1017 468 Q1014 476 990 474 L975 471L975 457L958 454L956 475 C890 458 857 454 796 465 L724 477 Z');
  function render(t) {
    c.clearRect(0,0,W,H);c.drawImage(glCanvas,0,0);
    if(t<=0)return stage;
    c.save();
    c.clip(contour);
    c.globalAlpha=Math.min(1,t*7);
    // The crease follows the sloping windshield. Each lid rolls in from its own edge.
    const x=line(780,751,t),y=line(403,454,t);
    const endY=line(404,452,t),edge=line(1034,1022,t);
    const upper=new Path2D();
    upper.moveTo(x,y);upper.bezierCurveTo(line(844,829,t),line(385,407,t),line(943,933,t),line(362,410,t),edge,endY);
    const lower=new Path2D();
    lower.moveTo(x,line(486,454,t));
    lower.bezierCurveTo(line(859,829,t),line(453,407,t),line(946,933,t),line(469,410,t),edge,line(477,452,t));
    const paint=(path,up)=>{
      const area=new Path2D(path);
      area.lineTo(1056,up?341:509);area.lineTo(up?813:710,up?335:509);
      if(up)area.lineTo(780,399);
      area.closePath();
      const gradient=c.createLinearGradient(0,up?372:421,0,up?462:488);
      if(up){gradient.addColorStop(0,'#bdc0c8');gradient.addColorStop(.44,'#c5c7d1');gradient.addColorStop(.77,'#c4c7d3');gradient.addColorStop(1,'#9598a4');}
      else{gradient.addColorStop(0,'#acaebd');gradient.addColorStop(.45,'#d1d2da');gradient.addColorStop(1,'#adafba');}
      c.fillStyle=gradient;c.fill(area);
      c.lineCap='round';c.lineWidth=7;c.strokeStyle='rgba(38,42,59,.23)';c.stroke(path);
      c.lineWidth=3.25+1.3*t;c.strokeStyle=up?'#33333f':'#47444c';c.stroke(path);
      c.translate(0,up?-3:3);c.lineWidth=1.3;c.strokeStyle='rgba(247,249,255,.82)';c.stroke(path);c.translate(0,up?3:-3);
    };
    paint(lower,false);paint(upper,true);
    // The pressure line at the inner corner joins the raised upper lid.
    c.beginPath();c.moveTo(781,400);c.quadraticCurveTo(line(779,765,t),line(402,424,t),x,y);
    c.lineWidth=2.4;c.strokeStyle='rgba(39,44,61,'+(.44*t)+')';c.stroke();
    c.restore();return stage;
  }
  return render;
}

// Within the launcher the same moving car sits on the theme's own surface.
// Trace the body, wheel edges, roof lamp, wing and light gap at full scale.
function dashboardLayer(photo) {
  const layer=Object.assign(document.createElement('canvas'),{width:1672,height:940});
  const c=layer.getContext('2d');
  const outline=new Path2D('M111.7 667 Q111 629 130 598 Q156 554 200 522 C227 480 324 484 452 495 L572 482 L671 368 Q692 335 728 323 L715 323 L703 315 L699 315 Q700 295 711 280 L797 274 L799 272 L979 261 L983 260 L1088 256 L1121 264 Q1133 274 1131 303 L1104 302 L1099 316 Q1182 316 1309 392 L1576 363.8 Q1635 354 1636 393 L1637 448 L1628 487 L1614 461 L1591 453 Q1659 493 1616 627 Q1600 669 1580 691 C1582 767 1555 843 1509 854 Q1499 856 1467 855 L1416 855 Q1379 854 1359 818 L1281 831 L968 841 Q943 876 900 883 L825 883 Q752 881 712 836 Q690 853 648 850 L401 854 Q371 880 256 864 L209 845 C150 833 130 814 120 754 Z');
  function contact(x,y,w,h,alpha) {
    c.save();c.translate(x,y);c.scale(w,h);const g=c.createRadialGradient(0,0,.03,0,0,1);
    g.addColorStop(0,'rgba(7,7,13,'+alpha+')');g.addColorStop(.62,'rgba(12,12,16,'+(alpha*.51)+')');g.addColorStop(1,'rgba(12,12,16,0)');
    c.fillStyle=g;c.fillRect(-1,-1,2,2);c.restore();
  }
  contact(841,843,820,83,.62);contact(836,874,244,37,.91);contact(1441,850,181,24,.82);contact(333,858,282,28,.82);
  // Both the original high-resolution track photo and Pearl use this outline.
  c.save();c.clip(outline,'evenodd');c.imageSmoothingQuality='high';
  c.drawImage(photo,0,0,1672,941);c.restore();
  return layer;
}
