/* Quiet Drive · motion proofs. Camera is fixed. All anchors are measured in
   the 836 × 470 cutouts. No additional image buffers or per-frame decoding. */
(() => {
  'use strict';
  const cool=[127,224,255], ice=[165,200,255], gold=[255,169,56], warm=[255,214,140];
  // contact = nearest wheel's tire patch. sign = direction of the nose.
  // lamp = centre, half-axes, angle, projected halo radius, colour.
  const cars={
    wagon:{contact:[480,443],sign:-1,travel:1,facet:[283,274],edge:[563,174],
      a:[373,374,9,9,0,47,warm], b:[87,368,9,9,0,41,warm],
      indicator:[372,283,17,4,-.1,37,gold]},
    flash:{contact:[417,391],sign:-1,travel:.82,facet:[336,248],edge:[213,225],
      a:[271,231,24,6,-.21,51,cool],b:[67,240,9,6,-.79,32,cool],
      indicator:[308,227,15,5,-.54,36,gold]},
    pearl:{contact:[435,440],sign:-1,travel:.74,facet:[184,284],edge:[165,294],
      a:[289,281,24,6,-.23,51,ice],b:[85,290,9,6,-.79,33,ice],
      indicator:[326,277,15,5,-.54,37,gold]},
    storm:{contact:[285,408],sign:1,travel:.67,facet:[663,282],edge:[367,188],
      a:[389,217,12,4,1.05,40,ice],b:[788,205,12,3.5,.92,35,ice],
      indicator:[385,271,9,3,-1.14,26,gold]},
    king:{contact:[333,444],sign:1,travel:1.04,facet:[723,346],edge:[174,289],
      // This model has two painted numbers and no headlamp lenses.
      a:[514,327,16,10,0,38,cool],b:[695,319,14,9,0,31,cool],paint:true},
    tow:{contact:[443,449],sign:-1,travel:1.32,facet:[310,268],edge:[367,200],
      // Keep the empty socket empty, even during the two-beat accents.
      a:[185.6,195.1,14.6,15.5,.14,66,warm]},
    coast:{contact:[290,441],sign:1,travel:.85,facet:[580,232],edge:[218,139],
      a:[365,223,25,14,.92,62,ice],b:[740,249,22,10,.96,48,ice],
      indicator:[294,259,11,3,.16,30,gold]}
  };
  const clamp=x=>Math.min(1,Math.max(0,x));
  const ease=x=>clamp(x)**2*(3-2*clamp(x));
  const beat=(t,p,l,r=l)=>t<p?ease(1+(t-p)/l):ease(1-(t-p)/r);
  function glow(c,x,y,r,col,strength){
    if(strength<.005)return;
    // Dissolve before the cutout edge so the bloom never ends in a box.
    const radius=Math.min(r,x-1,y-1,835-x,469-y);
    if(radius<1)return;
    const g=c.createRadialGradient(x,y,0,x,y,radius);
    const color='rgba('+col.join(',')+',';
    g.addColorStop(0,'rgba(255,255,251,'+clamp(strength)+')');
    g.addColorStop(.18,color+clamp(strength*.90)+')');
    g.addColorStop(.44,color+clamp(strength*.36)+')');
    g.addColorStop(.75,color+clamp(strength*.10)+')');
    g.addColorStop(1,color+'0)');
    c.fillStyle=g;
    c.fillRect(x-radius,y-radius,2*radius,2*radius);
  }
  function spark(c,x,y,amount,r=22,col=warm,tilt=-.18){
    if(amount<.01)return;
    glow(c,x,y,r*1.6,col,.57*amount);
    c.save();
    c.translate(x,y);
    c.rotate(tilt+.24*(1-amount));
    c.globalAlpha*=clamp(amount);
    c.fillStyle='#fffef8';
    const s=r*Math.sqrt(amount), a=s*.074;
    c.beginPath();
    c.moveTo(0,-s*.85);
    c.quadraticCurveTo(a*.6,-a*.6,s*1.16,0);
    c.quadraticCurveTo(a*.6,a*.6,0,s*.85);
    c.quadraticCurveTo(-a*.6,a*.6,-s*1.16,0);
    c.quadraticCurveTo(-a*.6,-a*.6,0,-s*.85);
    c.fill();
    c.beginPath();c.arc(0,0,a*1.8,0,Math.PI*2);c.fill();
    c.restore();
  }
  function lamp(c,rig,lens,amount){
    if(!lens||amount<.007)return;
    const [x,y,w,h,angle,r,col]=lens;
    if(rig.paint){
      spark(c,x-w*.5,y-h*.6,amount,20,col);
      return;
    }
    glow(c,x,y,r,col,amount);
    c.save();
    c.translate(x,y);c.rotate(angle);c.scale(w,h);
    c.globalAlpha*=clamp(amount);
    const g=c.createRadialGradient(0,0,.15,0,0,1.14);
    g.addColorStop(0,'#fffffc');g.addColorStop(.54,'#ffffffe0');
    g.addColorStop(1,'#ffffff00');c.fillStyle=g;
    c.fillRect(-1.14,-1.14,2.28,2.28);
    c.restore();
  }
  // Pass a narrow reflection along a section of real chrome or lens.
  function sweep(c,t,path,amount,col,width=4){
    if(t<=0||t>=1||amount<.01)return;
    const length=path.length/2-1;
    function point(u){
      const v=clamp(u)*length,i=Math.min(length-1,Math.floor(v))*2,f=v-i/2;
      return [path[i]+f*(path[i+2]-path[i]),path[i+1]+f*(path[i+3]-path[i+1])];
    }
    const [x,y]=point(t),alpha=amount*ease(t/.21)*ease((1-t)/.24);
    glow(c,x,y,width*8,col,alpha);
    c.save();
    c.lineCap='round';c.lineWidth=width;
    c.strokeStyle='white';
    for(let i=0;i<9;i++){
      const b=t-i*.035;
      if(b<=0)break;
      c.save();c.globalAlpha*=alpha*(1-i/9)**2;
      c.beginPath();c.moveTo(...point(b));c.lineTo(...point(b-.04));c.stroke();
      c.restore();
    }
    c.restore();
  }
  function signature(c,k,p,t){
    const b=(peak,attack,decay)=>beat(t,peak,attack,decay);
    switch(k){
      case 'wagon':
        sweep(c,(t-.11)/.43,[134,251,126,242,115,238,103,231],1,cool,5);
        sweep(c,(t-.29)/.5,[336,254,353,246,387,240,413,234,430,229],1,cool,5);
        spark(c,429,229,b(.76,.13,.18),23,cool);
        break;
      case 'flash':
        sweep(c,(t-.08)/.35,[344,100,355,99,366,97],1,gold,6);
        sweep(c,(t-.35)/.39,[492,91,511,90,530,89],1,gold,6);
        glow(c,514,90,52,gold,b(.68,.18,.22)*.83);
        spark(c,521,90,b(.68,.11,.19),17,gold);
        break;
      case 'pearl':
        sweep(c,(t-.13)/.5,[129,316,154,314,183,312,218,308],.85,cool,3.4);
        spark(c,190,286,b(.51,.14,.25),30,cool);
        spark(c,219,306,b(.66,.14,.18),18,warm);
        break;
      case 'storm':
        sweep(c,(t-.12)/.63,[347,166,368,190,394,232,385,276],1,ice,5.2);
        sweep(c,(t-.25)/.6,[743,154,768,180,799,220,799,257],.91,ice,4);
        spark(c,394,232,b(.545,.11,.18),19,ice);
        break;
      case 'king':
        sweep(c,(t-.06)/.44,[126,37,208,34,292,39],.87,cool,3);
        spark(c,294,38,b(.48,.13,.18),19,cool);
        spark(c,505,318,b(.60,.12,.21),23,warm);
        spark(c,689,311,b(.73,.10,.19),17,warm);
        break;
      case 'tow':
        lamp(c,p,p.a,.45*b(.23,.12,.13)+b(.56,.23,.33));
        spark(c,183,194,b(.56,.17,.24),27,gold);
        spark(c,675,143,b(.78,.07,.13),14,warm);
        break;
      case 'coast':
        lamp(c,p,p.b,.7*b(.37,.26,.26));
        lamp(c,p,p.a,.86*b(.56,.29,.33));
        sweep(c,(t-.28)/.5,[341,198,360,228,385,255,414,256],.87,ice,3);
        spark(c,389,257,b(.61,.14,.2),26,ice);
        break;
    }
  }
  function accents(c,key,p,m,t){
    const b=(peak,attack,decay)=>beat(t,peak,attack,decay);
    c.save();
    c.globalCompositeOperation='screen';
    switch(m){
      case 0:
        spark(c,...p.facet,b(.50,.15,.25),26,key==='storm'?ice:warm);
        lamp(c,p,p.a,.27*b(.64,.21,.24));
        break;
      case 1:
        if(p.indicator)lamp(c,p,p.indicator,.87*b(.32,.13,.15)+.7*b(.62,.14,.18));
        else if(key==='king')spark(c,222,271,b(.45,.13,.22),22,cool);
        else lamp(c,p,p.a,.61*b(.32,.12,.13)+.38*b(.59,.11,.15));
        spark(c,...p.edge,b(.68,.09,.17),17,key==='tow'?warm:cool);
        break;
      case 2: {
        const lift=.55*b(.27,.19,.21)+.93*b(.62,.24,.3);
        lamp(c,p,p.a,lift);
        lamp(c,p,p.b,lift*.92);
        if(key==='tow')spark(c,300,296,b(.63,.13,.16),18,warm);
        if(key==='king')spark(c,202,269,b(.49,.08,.15),17,warm);
        break;
      }
      case 3:
        lamp(c,p,p.b||p.a,.87*b(.27,.14,.19));
        lamp(c,p,p.a,.97*b(.63,.15,.20));
        if(!p.paint)spark(c,p.a[0],p.a[1],b(.68,.10,.16),16,p.a[6]);
        break;
      case 4:signature(c,key,p,t);break;
    }
    c.restore();
  }
  // Micro pitch in radians about the nearest contact patch. A rebound is
  // smaller than the preceding dip, so touches and shadows stay registered.
  function pitch(k,m,t){
    const b=(peak,attack,decay)=>beat(t,peak,attack,decay);
    if(m===0)return .0058*b(.40,.31,.34)-.0022*b(.76,.21,.20);
    if(m===1)return -.0035*b(.19,.13,.15)+.0068*b(.48,.17,.27)-.0017*b(.76,.13,.14);
    if(m===2)return .004*b(.12,.10,.13)-.008*b(.29,.15,.19)+.005*b(.45,.14,.17)-.009*b(.63,.17,.20)+.002*b(.83,.13,.12);
    if(m===3)return .006*b(.27,.18,.17)-.006*b(.61,.17,.19)+.0019*b(.81,.13,.14);
    switch(k){
      case 'wagon':return .004*b(.35,.24,.29)-.003*b(.68,.24,.23);
      case 'flash':return .005*b(.24,.18,.18)-.004*b(.57,.26,.28);
      case 'pearl':return -.004*b(.55,.36,.29);
      case 'storm':return .006*b(.48,.30,.34);
      case 'king':return -.006*b(.37,.21,.22)+.003*b(.73,.23,.21);
      case 'tow':return .007*b(.20,.14,.13)-.008*b(.44,.18,.21)+.006*b(.64,.16,.18)-.002*b(.81,.11,.12);
      case 'coast':return .004*b(.37,.23,.26)-.005*b(.63,.23,.30);
    }
  }
  // Start on the same still but stagger anticipation and recovery by vehicle.
  // For |offset| < .25 this curve is strictly increasing. A small additional
  // pause between the two teasing winks keeps their contacts distinct.
  const phrasing={wagon:0,flash:.15,pearl:-.12,storm:.20,king:-.06,tow:.08,coast:-.18};
  const phase=(key,mood,t)=>{
    const tempo=phrasing[key]+(mood===3?.08*(1-2*t):0);
    return t+t*(1-t)*tempo;
  };
  window.drawCar=(ctx,image,key,mood,t)=>{
    const rig=cars[key];
    if(!rig||!(t>0&&t<1)||!Number.isInteger(mood)||mood<0||mood>4){
      ctx.drawImage(image,0,0);return;
    }
    t=phase(key,mood,t);
    const [x,y]=rig.contact;
    ctx.save();
    try{
      ctx.translate(x,y);
      ctx.rotate(rig.sign*rig.travel*pitch(key,mood,t));
      ctx.translate(-x,-y);
      ctx.drawImage(image,0,0);
      if(window.drawEyes){
        ctx.save();
        try{window.drawEyes(ctx,image,key,mood,t);}finally{ctx.restore();}
      }
      accents(ctx,key,rig,mood,t);
    }finally{ctx.restore();}
  };
})();
