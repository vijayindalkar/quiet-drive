package in.quietdrive.home;

/** Geometry and vector drawing shared by Android and the desktop preview. */
final class Dashboard {
    static final class Palette {
        final String key,name;
        final boolean light;
        final int base,ink,panel,line,accent,accent2,play,active,muted,detail,soft,tab,tabLine,pressed;
        final int x,y,pw,ph,step;
        final boolean mirror;
        Palette(String key,String name,int base,int accent,int accent2, int x,int y,int pw,int ph,int step,boolean mirror){
            this(false,key,name,base,accent,accent2,x,y,pw,ph,step,mirror);
        }
        // Daylight changes the palette, never the car's animation rig or identity.
        Palette(Palette car,int base,int accent,int accent2){
            this(true,car.key,car.name,base,accent,accent2,car.x,car.y,car.pw,car.ph,car.step,car.mirror);
        }
        private Palette(boolean light,String key,String name,int base,int accent,int accent2,
                        int x,int y,int pw,int ph,int step,boolean mirror){
            this.key=key;this.name=name;this.light=light;
            this.x=x;this.y=y;this.pw=pw;this.ph=ph;this.step=step;this.mirror=mirror;
            this.base=base;this.accent=accent;this.accent2=accent2;
            ink=light?mix(0xff10141e,accent,.14f):0xfffffafd;
            panel=light?mix(base,0xffffffff,.74f):mix(base,0xffffffff,.065f);
            line=light?mix(base,ink,.18f):mix(base,0xffffffff,.17f);
            play=light?0xffffffff:0xff100f16;
            active=light?mix(base,accent,.13f):mix(base,accent,.25f);
            muted=light?mix(base,ink,.76f):mix(base,0xfff3f4ff,.74f);
            detail=light?mix(base,ink,.76f):mix(base,0xfff3f4ff,.83f);
            soft=detail;
            tab=light?mix(base,accent,.08f):mix(base,accent,.145f);
            tabLine=light?mix(base,accent,.44f):mix(base,accent,.46f);
            pressed=mix(accent,ink,.24f);
        }
        int alpha(int opacity){return (base&0x00ffffff)|(opacity<<24);}
        String scenery(){return this==DAY?"day":key;}
        Palette mode(boolean daylight){
            if(daylight==light)return this;
            for(Palette p:daylight?LIGHTS:THEMES)if(key.equals(p.key))return p;
            throw new IllegalStateException(key);
        }
        String still(){return key.equals("pearl")?"drive.webp":"garage/"+key+".webp";}
        boolean hasGesture(){return pw>0&&ph>0;}
        String clip(){return key.equals("pearl")?"wink/":"garage/"+key+"/";}
        int frame(int i){return mirror&&i>=10?19-i:i;}
    }
    static final Palette NIGHT=new Palette("wagon","WagonR",0xff061715,0xff41e4bb,0xffffce73,320,104,172,220,61,false);
    static final Palette FLASH=new Palette("flash","Flash Red",0xff110e14,0xffff5754,0xffffcf46,292,18,294,108,65,false);
    static final Palette PEARL=new Palette("pearl","Pearl",0xff171619,0xffff9a74,0xffffdbc2,360,176,164,72,40,false);
    static final Palette DAY=new Palette(PEARL,0xfff6f2ea,0xff983719,0xff783118);
    static final Palette[] THEMES={NIGHT,FLASH,
        new Palette("storm","Storm Blue",0xff090e1f,0xff619aff,0xff82e8ff,246,114,296,42,70,false),
        new Palette("king","Dinoco",0xff061921,0xff38dafa,0xffffad65,244,255,174,189,70,false),
        new Palette("tow","Copper",0xff1b110f,0xffff994b,0xff72e1bf,90,107,196,186,62,true),
        new Palette("coast","Pacific",0xff101124,0xffacbaff,0xff6debd6,0,12,342,374,83,true),
        PEARL,
        new Palette("doc","Doc Hudson",0xff070f20,0xff72acff,0xffffbe5c,0,0,0,0,76,false),
        new Palette("luigi","Luigi",0xff1b1507,0xffffd64e,0xff77dd99,0,0,0,0,60,false),
        new Palette("ramone","Ramone",0xff1a0a24,0xffeb7bfa,0xffffad5e,0,0,0,0,80,false),
        new Palette("fillmore","Fillmore",0xff0e1a13,0xffa3df76,0xffeea9ff,0,0,0,0,83,false),
        new Palette("flo","Flo",0xff061d22,0xff67eddb,0xffff97ac,0,0,0,0,67,false)};
    static final Palette[] LIGHTS={
        new Palette(NIGHT,0xffe7f6f1,0xff006049,0xff835006),
        new Palette(FLASH,0xfffff1ed,0xffab1127,0xff783d00),
        new Palette(THEMES[2],0xffedf2ff,0xff173fa6,0xff055c78),
        new Palette(THEMES[3],0xffe5f7fc,0xff005e80,0xff963c04),
        new Palette(THEMES[4],0xfffff0df,0xff903c14,0xff075448),
        new Palette(THEMES[5],0xffeeedff,0xff51429d,0xff005e58),
        DAY,
        new Palette(THEMES[7],0xffe8f0fc,0xff214587,0xff854400),
        new Palette(THEMES[8],0xfffff6da,0xff855000,0xff146438),
        new Palette(THEMES[9],0xfffaebff,0xff812281,0xff8a380a),
        new Palette(THEMES[10],0xffedf7df,0xff395d16,0xff762689),
        new Palette(THEMES[11],0xffe3faf7,0xff035961,0xff9e224d)};
    final Palette palette;
    static final int BLUETOOTH=0, SETTINGS=1, EQUALIZER=2, PREV=3, PLAY=4, NEXT=5, APPS=6, HOME_TAB=7, PLAYER=8, THEME=9, WIFI=10, KA_CHOW=11;
    static final String[] NAMES={"Bluetooth","Settings","Equalizer","Previous track","Play or pause","Next track","All apps","Home","Audio player","Themes","Wi-Fi","Race Lightning McQueen and WagonR"};
    static final int DURATION=8600;
    static final int INTERVAL=5000, QUICK_INTERVAL=3000; // Start to start, including the animation.
    int section=HOME_TAB;
    boolean showSpeed;
    int speed=-1;
    long elapsed=-1,duration=-1;
    String speedStatus="";
    boolean stageOnly;
    boolean showCar=true,hasSession=false,playing=false;
    String song="", secondary="";
    float motion=1;
    static boolean inHeader(int key){
        return key==HOME_TAB||key==PLAYER||key==BLUETOOTH||key==SETTINGS||key==THEME;
    }
    float scale(int key){return inHeader(key)||key==WIFI||key==KA_CHOW?navUnit:u;}
    final float navUnit;
    final int headerHeight;
    static final class Box {
        final int x, y, w, h;
        Box(float cx, float cy, float width, float height) {
            w=Math.round(width); h=Math.round(height);
            x=Math.round(cx-w*.5f); y=Math.round(cy-h*.5f);
        }
    }
    interface Ink {
        void box(int fill,int edge,float line,float x,float y,float w,float h,float radius);
        void path(int color,float line,boolean close,float... xy);
        void text(String value,boolean serif,float atX,float baseline,float size,int color);
        void scenery(int alpha,float left,float top,float width,float height);
        void glow(int rgb,float x,float y,float rx,float ry);
        void title(String value,float x,float y,float size,float max,int color);
        void strand(int color,float line,float[] cubic);
        void car(float cx,float cy,float width,float amount);
        void fit(String label,float x,float y,float size,float maxWidth,int color);

    }
    final float w,h,u;
    final Box[] boxes=new Box[NAMES.length];
    final boolean portrait;
    final float centerY,amp,stageW,stageX,stageY;
    final boolean transport;
    Dashboard(int width,int height,boolean transport,Palette palette) {
        this.palette=palette;
        this.transport=transport;
        w=width;h=height;
        portrait=h>w*0.91f;
        // Eight-unit grid. The 1024 x 576 design scales with the usable screen.
        u=portrait?Math.min(w/592f,h/720f):Math.min(w/1024f,h/512f);
        float top=64*u, row=h-80*u;
        float playY=portrait?row-128*u:row;
        float center=w/2;
        navUnit=Math.min(w/1024f,h/480f);
        float n=navUnit,navY=portrait?64*n:top;
        // Reserve one slot for the Home race so the tab targets never shift.
        boxes[HOME_TAB]=new Box(96*n,navY,144*n,88*n);
        boxes[BLUETOOTH]=new Box(270*n,navY,188*n,88*n);
        boxes[PLAYER]=new Box(476*n,navY,208*n,88*n);
        boxes[KA_CHOW]=new Box(w-324*n,navY,84*n,88*n);
        boxes[WIFI]=new Box(w-236*n,navY,84*n,88*n);
        boxes[THEME]=new Box(w-148*n,navY,84*n,88*n);
        boxes[SETTINGS]=new Box(w-60*n,navY,84*n,88*n);
        headerHeight=Math.round(navY+48*n);
        boxes[EQUALIZER]=new Box(152*u,row,224*u,96*u);
        boxes[APPS]=new Box(w-152*u,row,224*u,96*u);
        if(transport) {
            boxes[PREV]=new Box(center-120*u,playY,104*u,104*u);
            boxes[PLAY]=new Box(center,playY,112*u,112*u);
            boxes[NEXT]=new Box(center+120*u,playY,104*u,104*u);
        }
        float bottom=transport?playY:row;
        centerY=(top+bottom)*.5f-8*u;
        amp=Math.min((bottom-top-112*u)*.49f,144*u);
        stageW=portrait?Math.min(w*.96f,amp*3.18f):Math.min(w*.60f,(bottom-top-96*u)*836/470);
        stageX=carX(palette);
        stageY=carY(palette);
    }
    float carX(Palette car){
        return portrait?w*.5f:w*.6640625f-(car.key.equals("pearl")?12*u:0);
    }
    float carY(Palette car){
        return centerY+(portrait?64*u:-8*u)-(car.key.equals("pearl")?.062f*stageW:0);
    }
    static float spl(float a,float b,float s) {return a+(b-a)*s;}
    // Two smooth curves run through the same endpoints. Interpolated contours form a ribbon.
    private static final float[] A={0,0,-.03f,-.03f, .06f,.20f,-.13f,-.56f,-.74f,-.57f,-.14f,.28f,.60f,.70f,.50f,.10f,-.23f,-.34f,-.22f,-.05f,0,0,0};
    private static final float[] B={0,0,.02f,.065f,.16f,.09f,-.09f,-.12f,.10f,.41f,.64f,.55f,.05f,-.59f,-.92f,-.94f,-.58f,-.13f,.18f,.24f,.12f,.03f,0};
    // Cache the fixed curve and phase terms once. The 1 GB head unit only has to
    // compute sin/cos of a single moving phase per frame, even at full width.
    private static final int STRANDS=31, SAMPLES=STRANDS*A.length;
    private static final float[] SHAPE=new float[SAMPLES], SIN=new float[SAMPLES],
        COS=new float[SAMPLES], THICKNESS=new float[STRANDS];
    private static final int[] COLORS=new int[STRANDS],DAY_COLORS=new int[STRANDS];
    static {
        for(int k=0;k<STRANDS;k++) {
            float f=(float)k/(STRANDS-1);
            float fold=(float)Math.sin(Math.PI*f);
            THICKNESS[k]=1.33f-.37f*fold;
            COLORS[k]=f<.5f?mix(0xeaffb68f,0x84df694a,f*2):mix(0x84df694a,0xeaf39973,f*2-1);
            DAY_COLORS[k]=f<.5f?mix(0xeaa84924,0x85ce6535,f*2):mix(0x85ce6535,0xeaa43d26,f*2-1);
            for(int i=0;i<A.length;i++) {
                int sample=k*A.length+i;
                float portion=(float)i/(A.length-1);
                float envelope=(float)Math.sin(Math.PI*portion);
                SHAPE[sample]=spl(A[i],B[i],f)+fold*.105f*(float)Math.sin(portion*14.4+f*4.2)*envelope;
                double start=portion*13.7-f*2.5;
                SIN[sample]=(float)Math.sin(start)*envelope;
                COS[sample]=(float)Math.cos(start)*envelope;
            }
        }
    }
    private final float[] knots=new float[A.length];
    private final float[] curve=new float[2+6*(A.length-1)];
    static int mix(int a,int b,float q) {
        int c=0;
        for(int i=0;i<32;i+=8) c |= Math.round(spl((a>>>i)&255,(b>>>i)&255,q))<<i;
        return c;
    }
    private void ribbon(Ink p,float progress) {
        // One short entrance, never an indication of the audio level or connection state.
        float remaining=1-progress;
        float sweep=remaining*remaining;
        float dx=w/(A.length-1);
        float extent=amp*(1-.86f*remaining*remaining*remaining);
        float phaseSin=(float)Math.sin(progress*5.6);
        float phaseCos=(float)Math.cos(progress*5.6);
        for(int k=0;k<STRANDS;k++) {
            for(int i=0;i<A.length;i++) {
                int sample=k*A.length+i;
                float intro=SIN[sample]*phaseCos-COS[sample]*phaseSin;
                float y=(1-.95f*sweep)*SHAPE[sample]+sweep*1.15f*intro;
                knots[i]=centerY+extent*y;
            }
            curve[0]=0;curve[1]=knots[0];
            for(int i=0;i<knots.length-1;i++) {
                int c=2+6*i;
                curve[c]=(i+1f/3)*dx;
                curve[c+1]=knots[i]+(knots[i+1]-knots[Math.max(0,i-1)])/6;
                curve[c+2]=(i+2f/3)*dx;
                curve[c+3]=knots[i+1]-(knots[Math.min(i+2,A.length-1)]-knots[i])/6;
                curve[c+4]=(i+1)*dx;curve[c+5]=knots[i+1];
            }
            p.strand(palette.light?DAY_COLORS[k]:COLORS[k],Math.max(.72f,u*THICKNESS[k]),curve);
        }
    }

    static String time(long ms) {
        if(ms<0)return "–:––";
        long t=ms/1000;
        return t/60+":"+(t%60<10?"0":"")+t%60;
    }
    // One headline at a time. The optional live reading takes priority over music.
    private static final int CAPTION=16, LABEL=20, SUBHEAD=24, HEADLINE=48;
    private void speed(Ink p,float x,float y,float k) {
        if(!showSpeed)return;
        String number=speed<0?"––":String.valueOf(speed);
        float after=x+(number.length()*32+8)*k;
        p.text(number,false,x,y,HEADLINE*k,palette.ink);
        p.text("km/h",false,after,y,LABEL*k,palette.accent2);
        if(speed<0)p.fit(speedStatus,after+64*k,y,CAPTION*k,160*k,palette.detail);
    }
    void dock(Ink p) {
        if(!transport||portrait)return;
        float y=h-80*u;
        // Tinted glass with two hairlines. No offscreen blur or extra bitmap.
        int edge=palette.light?0x302c1608:0x30ffffff;
        p.box(palette.light?0xcdffffff:palette.alpha(176),edge,u,32*u,y-56*u,w-64*u,112*u,40*u);
        p.box(0x0cffffff,palette.light?0xafffffff:0x0dffffff,u,34*u,y-54*u,w-68*u,108*u,38*u);
        for(int i=0;i<2;i++)
            p.box(edge,0,0,i==0?288*u:w-288*u,y-20*u,u,40*u,.5f*u);
    }
    void wave(Ink p,float progress) {
        float sw=Math.max(w,h*16f/9),sh=sw*9f/16;
        p.scenery(palette.light?23:30,(w-sw)*.5f,(h-sh)*.5f,sw,sh);
        motion=showCar?1:progress;
        if(!showCar) {
            ribbon(p,progress);
            if(!stageOnly){
                speed(p,48*u,headerHeight+56*u,u);
                if(section==HOME_TAB&&!song.isEmpty()){
                    float width=(portrait?w:w*.56f)-96*u;
                    float baseline=Math.max(headerHeight+136*u,centerY);
                    p.box(palette.alpha(223),palette.line,u,32*u,baseline-64*u,width+48*u,120*u,24*u);
                    p.title(song,56*u,baseline,HEADLINE*u,width,palette.ink);
                    p.fit(secondary,56*u,baseline+32*u,LABEL*u,width,palette.detail);
                }
            }
            return;
        }
        float y=portrait?centerY+64*u:centerY-8*u;
        // Light on the silhouette, a pool below the wheels and a shaded reading area.
        int primary=palette.accent&0xffffff, secondaryLight=palette.accent2&0xffffff;
        boolean white=palette.key.equals("wagon")||palette.key.equals("pearl");
        int halo=palette.light?(white?0x4b000000:0x22000000):0x72000000;
        p.glow(primary|halo,stageX+.08f*stageW,y-(white?.15f:.06f)*stageW,.60f*stageW,.40f*stageW);
        boolean storm=palette.key.equals("storm");
        int rim=palette.light?0x12000000:storm?0x58000000:0x30000000;
        p.glow(secondaryLight|rim,stageX-(storm?.32f:.16f)*stageW,y+.13f*stageW,.44f*stageW,.14f*stageW);
        p.glow(primary|(palette.light?0x19000000:0x5c000000),stageX,y+.208f*stageW,.52f*stageW,.064f*stageW);
        p.glow(palette.alpha(150),0,y,w*.49f,h*.54f);
        if(stageOnly)return;
        p.car(stageX,stageY,stageW,progress);
        float left=48*u;
        float k=portrait?Math.min(u,Math.max(.48f*u,amp/120f)):u;
        boolean timed=!portrait&&duration>0&&elapsed>=0;
        float mid=portrait?headerHeight+80*k:centerY+(timed?0:24*k);
        float width=portrait?w-left*2:w*.3515625f-left;
        if(showSpeed) {
            speed(p,left,mid-40*k,k);
        }else{
            for(int i=0;i<4;i++){
                float ht=(i==0?10:i==1?20:i==2?16:8)*k;
                p.box(palette.accent2,0,0,left+i*6*k,mid-64*k-ht/2,4*k,ht,2*k);
            }
            String state=hasSession?(playing?"NOW PLAYING":"PAUSED"):song.isEmpty()?"AUDIO SOURCE":"BLUETOOTH";
            p.text(state,false,left+32*k,mid-58*k,CAPTION*k,palette.accent2);
        }
        String title=song.isEmpty()?(hasSession?"Title unavailable":"Bluetooth"):song;
        p.title(title,left,mid+4*k,(showSpeed?SUBHEAD:HEADLINE)*k,width,palette.ink);
        p.fit(secondary.isEmpty()?(hasSession?"Bluetooth audio":"Use the stereo music tab"):secondary,
                left,mid+36*k,LABEL*k,width,palette.detail);
        if(timed){
            float bar=mid+68*k;
            p.box(palette.light?0x362b231f:0x38ffffff,0,0,left,bar,width,4*k,2*k);
            float f=Math.min(1,elapsed/(float)duration);
            p.box(palette.accent,0,0,left,bar,width*f,4*k,2*k);
            p.box(palette.accent,0,0,left+width*f-4*k,bar-2*k,8*k,8*k,4*k);
            p.text(time(elapsed),false,left,bar+28*k,CAPTION*k,palette.detail);
            p.text(time(duration),false,left+width-40*k,bar+28*k,CAPTION*k,palette.detail);
        }
    }
    private void tab(Ink p,int key,float x,float y,boolean pressed) {
        boolean chosen=section==key;
        int color=chosen?palette.accent:palette.detail;
        if(pressed||chosen)p.box(pressed?palette.active:palette.tab,chosen?palette.tabLine:0,1,1,y-28,2*x-2,56,28);
        float cx=40;
        if(key==BLUETOOTH) {
            p.path(color,2.6f,false,cx-9,y-9,cx+9,y+8,cx,y+16,cx,y-16,cx+9,y-8,cx-9,y+9);
        }else if(key==PLAYER) {
            for(int i=0;i<4;i++){
                float level=AudioMotion.level(i,4300*motion);
                float height=6+level*20;
                p.box(color,0,0,cx-12+i*7,y+12-height,4.5f,height,1.8f);
            }
        }else {
            p.path(color,2.6f,true,cx-12,y-2,cx,y-13,cx+12,y-2,cx+12,y+12,cx+4,y+12,
                cx+4,y+3,cx-4,y+3,cx-4,y+12,cx-12,y+12);
        }
        p.text(NAMES[key],false,64,y+7,LABEL,color);
    }
    // The reference circle is 72 units across. Project the rounded bolt once
    // into the button's 84 x 88 touch area, independent of the active palette.
    private static final float[] BOLT={
        -2,-19, 1,-20,5,-21,8,-22, 10,-23,11,-22,10,-19,
        9,-15,7,-10,5,-6, 7,-6,9,-7,11,-6, 14,-4,11,-1,10,2,
        7,8,2,16,-2,20, -5,23,-8,22,-7,18, -5,13,-3,8,-2,4,
        -7,5,-10,3,-9,-1, -7,-7,-5,-14,-2,-19};
    static {
        for(int i=0;i<BOLT.length;i+=2){
            BOLT[i]=42+BOLT[i]*58/72;
            BOLT[i+1]=44+BOLT[i+1]*58/72;
        }
    }
    // Buttons are drawn in local design units. Native views supply focus and activation.
    void button(Ink p,int key,boolean pressed,boolean focus) {
        Box b=boxes[key];
        float x=b.w/scale(key)/2,y=b.h/scale(key)/2;
        int fill=pressed?palette.active:palette.panel;
        if(focus) p.box(0,palette.accent,2,2,2,2*x-4,2*y-4,Math.min(28,y-3));
        switch(key) {
            case BLUETOOTH: case HOME_TAB: case PLAYER:
                tab(p,key,x,y,pressed);
                break;
            case KA_CHOW:
                p.box(0x16000000,0,0,x-31,y-27,62,62,31);
                p.box(0x36000000,0,0,x-30,y-28,60,60,30);
                p.box(pressed?0xffae2b29:0xffcd3935,0,0,x-29,y-29,58,58,29);
                p.strand(0xffffc334,0,BOLT);
                break;
            case WIFI:
                p.box(fill,palette.line,1,x-28,y-28,56,56,28);
                p.path(palette.ink,3,false,x-15,y-5,x-11,y-8,x-6,y-10,x,y-11,x+6,y-10,x+11,y-8,x+15,y-5);
                p.path(palette.ink,3,false,x-10,y+1,x-6,y-2,x,y-3,x+6,y-2,x+10,y+1);
                p.path(palette.ink,3,false,x-5,y+6,x-2,y+4.5f,x+2,y+4.5f,x+5,y+6);
                p.box(palette.accent,0,0,x-2.6f,y+9,5.2f,5.2f,2.6f);
                break;
            case THEME:
                p.box(fill,palette.line,1,x-28,y-28,56,56,28);
                for(int i=0;i<3;i++){
                    float xx=x-19+i*10;
                    p.path(i==0?palette.accent:i==1?palette.accent2:palette.ink,0,true,
                        xx,y+11,xx+10,y-11,xx+17,y-11,xx+7,y+11);
                }
                break;
            case SETTINGS:
                p.box(fill,palette.line,1,x-28,y-28,56,56,28);
                gear(p,x,y);
                break;
            case EQUALIZER:
            case APPS:
                if(pressed||portrait||!transport)p.box(fill,palette.line,1,1,y-32,2*x-2,64,32);
                if(key==EQUALIZER) {
                    sliders(p,48,y);p.text("Equalizer",false,80,y+7,LABEL,palette.ink);
                } else {
                    grid(p,56,y);p.text("All apps",false,88,y+7,LABEL,palette.ink);
                }
                break;
            case PREV:
            case NEXT:
                float s=key==NEXT?1:-1;
                if(pressed) p.box(palette.active,0,0,x-36,y-36,72,72,36);
                p.path(palette.ink,0,true,x-13*s,y-14,x+9*s,y,x-13*s,y+14);
                p.box(palette.ink,0,0,x+11*s-2.2f,y-14,4.4f,28,2);
                break;
            case PLAY:
                p.box((palette.accent&0xffffff)|0x22000000,(palette.accent&0xffffff)|0x54000000,1,x-46,y-46,92,92,46);
                p.box(pressed?palette.pressed:palette.accent,0,0,x-40,y-40,80,80,40);
                if(hasSession){
                    if(playing){
                        p.box(palette.play,0,0,x-13,y-15,9,30,2);
                        p.box(palette.play,0,0,x+4,y-15,9,30,2);
                    } else p.path(palette.play,0,true,x-10,y-16,x+16,y,x-10,y+16);
                    break;
                }
                p.path(palette.play,0,true,x-16,y-15,x+5,y,x-16,y+15);
                p.box(palette.play,0,0,x+8,y-13,4.8f,26,1.3f);
                p.box(palette.play,0,0,x+16.5f,y-13,4.8f,26,1.3f);
                break;
        }
    }
    private void grid(Ink p,float x,float y) {
        for(int i=-1;i<=1;i+=2)for(int j=-1;j<=1;j+=2)
            p.box(palette.accent,0,0,x+i*7-5,y+j*7-5,10,10,2.6f);
    }
    private void sliders(Ink p,float x,float y) {
        for(int i=-1;i<=1;i++) {
            float a=x+10*i,b=y+(i==0?-6:i==1?3:6);
            p.path(palette.accent,2.3f,false,a,y-12,a,y+12);
            p.box(palette.accent,0,0,a-3.45f,b-3.45f,6.9f,6.9f,3.45f);
        }
    }
    private static final double[] TOOTH={-.21,-.135,.135,.21};
    private void gear(Ink p,float x,float y) {
        float[] c=new float[8*4*2];
        for(int k=0;k<32;k++){
            double a=(k/4)*Math.PI/4+TOOTH[k%4];
            double radius=k%4==0||k%4==3?11.2:14;
            c[2*k]=x+(float)(radius*Math.cos(a));
            c[2*k+1]=y+(float)(radius*Math.sin(a));
        }
        p.path(palette.ink,2.1f,true,c);
        p.box(0,palette.ink,2.1f,x-4.55f,y-4.55f,9.1f,9.1f,4.55f);
    }
}
