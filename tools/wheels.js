  // Supplemental wheel masks in the same coordinate system as the sprint.
  // [x, y, projected radii, shear, visible arch, invisible half to rebuild]
  const fleet={
    flash:[-1,93.2],pearl:[-1,93.2],wagon:[-1,82],
    king:[1,89,
      [324,351,65,89,0,'M260 349C257 249 329 249 336 314L344 387Q349 410 379 419L386 449L282 449Z','right'],
      [121,309,19,70,.05,'M100 290Q98 212 137 281L155 356L148 396L99 396Z','left']],
    storm:[1,111,
      [283,296,89,106,.016,'M193 295Q231 113 275 205L286 335Q286 369 345 383L345 417L197 417Z','right'],
      [56,251,17,69,-.063,'M34 245Q59 106 75 202L77 329L33 341Z']],
    coast:[1,99,
      [273,340,47.8,79,.038,'M211 355Q219 135 277 253Q294 346 329 366L332 442L224 442Z','right'],
      [74,292,13,62,-.017,'M56 298Q60 113 95 254L97 362L57 380Z']],
    tow:[-1,68,
      [451,383,40,46,.026,'M381 395L446 372L459 315Q503 306 514 381L504 456L377 456Z','upper-left'],
      [208,387,39,36,0,'M148 345Q191 369 267 399L261 449L141 449Z','top'],
      [624,368,11,37,.05,'M595 350Q612 253 641 345L641 430L593 430Z']]
  };

  // Reconstruct occluded rim sections from the opposite side once, then
  // rotate in the plane of the wheel, not in the plane of the screen.
  function projectedWheel(image,key,spec,index){
    const [x,y,rx,ry,shear,outline,hidden]=spec;
    const arch=new Path2D(outline);
    const r=Math.ceil(ry),disk=surface(2*r,2*r,true);
    disk.translate(r,r);
    disk.transform(r/rx,0,-r*shear/rx,r/ry,0,0);
    disk.drawImage(image,-x,-y);
    const pixels=disk.getImageData(0,0,2*r,2*r),color=pixels.data;
    const original=color.slice();
    const sidewall=key==='king' || key==='storm' && index===0;
    const fiveSpoke=key==='coast' && index===0;
    const turn=TAU*2/5,cs=Math.cos(turn),sn=Math.sin(turn);
    for(let j=0;j<2*r;j++)for(let i=0;i<2*r;i++){
      const a=(i+.5-r)/r,b=(j+.5-r)/r,rho=Math.hypot(a,b);
      const p=(j*2*r+i)*4;
      if(rho>=1){color[p+3]=0;continue;}
      let blend=0,opposite=color.length-p-4;
      if(fiveSpoke){
        // Rebuild the segment hidden by the fender from two spokes away.
        blend=smooth((a-.46*b-.39)/.07);
        const dx=Math.floor((1+a*cs-b*sn)*r),dy=Math.floor((1+a*sn+b*cs)*r);
        opposite=(dy*2*r+dx)*4;
      }else if(hidden==='upper-left'){
        blend=smooth((-a+.12)/.20)*smooth((-b+.05)/.25);
      }else if(hidden==='top')blend=smooth((.31*a-b+.29)/.37);
      else if(hidden==='right')blend=smooth((a-.17*b+.10)/.20);
      else if(hidden==='left')blend=smooth((.11*b-a+.10)/.20);
      if(blend){
        for(let k=0;k<4;k++)color[p+k]+=blend*(original[opposite+k]-color[p+k]);
      }
      // Keep the inset hubs and brake assemblies fixed on deeply recessed
      // wheels. The angular sidewall lettering indicates actual rotation.
      if(sidewall)color[p+3]*=smooth((rho-(key==='storm'?.84:index===0?.8:.76))/.04);
      if(hidden==='top')color[p+3]*=.7;
      color[p+3]*=smooth((1-rho)*28);
    }
    disk.putImageData(pixels,0,0);
    return (c,angle)=>{
      c.save();
      c.clip(arch);
      c.translate(x,y);
      c.transform(rx/r,0,ry/r*shear,ry/r,0,0);
      c.rotate(angle);
      c.drawImage(disk.canvas,-r,-r);
      c.restore();
    };
  }

  function axleRenderer(image,key){
    // Pearl is the same vehicle in a different finish, shifted (+18,+50).
    // Keep the original wheel projection, suspension and brake assemblies.
    if(rigs[key] || key==='pearl'){
      const pearl=key==='pearl',rig=pearl?'flash':key;
      let cutout=image;
      if(pearl){
        const shifted=surface(W,H);
        shifted.drawImage(image,-18,-50);
        cutout=shifted.canvas;
      }
      cache.set(cutout,prepare(cutout,rig));
      return (c,x,speed,ride)=>{
        c.save();
        if(pearl)c.translate(18,50);
        draw(c,cutout,rig,-x,speed/180,ride);
        c.restore();
      };
    }
    const [,radius,...geometry]=fleet[key];
    const wheels=geometry.map((wheel,i)=>projectedWheel(image,key,wheel,i));
    const [cx,cy]=geometry[0];
    return (c,x,speed,ride)=>{
      c.save();
      c.translate(cx,cy+.35*ride.heave);
      c.rotate(.41*ride.pitch);
      c.translate(-cx,-cy);
      c.drawImage(image,0,0);
      for(const wheel of wheels)wheel(c,x/radius);
      c.restore();
    };
  }
