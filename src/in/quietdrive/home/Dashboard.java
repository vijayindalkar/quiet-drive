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
            this.key=key;this.name=name;this.light=base==0xfff6f2ea;
            this.x=x;this.y=y;this.pw=pw;this.ph=ph;this.step=step;this.mirror=mirror;
            this.base=base;this.accent=accent;this.accent2=accent2;
            ink=light?0xff2b231f:0xfffffafd;
            panel=light?0xfffffcf6:mix(base,0xffffffff,.065f);
            line=light?0xffd6cbbe:mix(base,0xffffffff,.17f);
            play=light?0xfffffcf7:0xff100f16;
            active=light?0xffecdccf:mix(base,accent,.25f);
            muted=light?0xff655a50:mix(base,0xfff3f4ff,.74f);
            detail=light?0xff655a50:mix(base,0xfff3f4ff,.83f);
            soft=detail;
            tab=light?0xfff2e1d4:mix(base,accent,.145f);
            tabLine=light?0xffdeb69f:mix(base,accent,.46f);
            pressed=light?0xff83381f:mix(accent,ink,.32f);
        }
        int alpha(int opacity){return (base&0x00ffffff)|(opacity<<24);}
        String still(){return key.equals("pearl")?"drive.webp":"garage/"+key+".webp";}
        String clip(){return key.equals("pearl")?"wink/":"garage/"+key+"/";}
        int frame(int i){return mirror&&i>=10?19-i:i;}
    }
    static final Palette NIGHT=new Palette("wagon","WagonR",0xff061715,0xff41e4bb,0xffffce73,320,104,172,220,61,false);
    static final Palette FLASH=new Palette("flash","Flash Red",0xff110e14,0xffff5754,0xffffcf46,292,18,294,108,65,false);
    static final Palette PEARL=new Palette("pearl","Pearl",0xff171619,0xffff9a74,0xffffdbc2,360,176,164,72,40,false);
    static final Palette DAY=new Palette("pearl","Light",0xfff6f2ea,0xffa54223,0xff8f3619,360,176,164,72,40,false);
    static final Palette[] THEMES={NIGHT,FLASH,
        new Palette("storm","Storm Blue",0xff090e1f,0xff619aff,0xff82e8ff,246,114,296,42,70,false),
        new Palette("king","Dinoco",0xff061921,0xff38dafa,0xffffad65,244,255,174,189,70,false),
        new Palette("tow","Copper",0xff1b110f,0xffff994b,0xff72e1bf,90,107,196,186,62,true),
        new Palette("coast","Pacific",0xff101124,0xffacbaff,0xff6debd6,0,12,342,374,83,true),
        PEARL};
    final Palette palette;
    static final int BLUETOOTH=0, SETTINGS=1, EQUALIZER=2, PREV=3, PLAY=4, NEXT=5, APPS=6, HOME_TAB=7, PLAYER=8, THEME=9;
    static final String[] NAMES={"Bluetooth","Settings","Equalizer","Previous track","Play or pause","Next track","All apps","Home","Audio player","Themes"};
    static final int DURATION=8600;
    static final int INTERVAL=10000; // Start to start, including the animation.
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
    float scale(int key){return inHeader(key)?navUnit:u;}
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
        void glow(int rgb,float x,float y,float rx,float ry);
        void title(String value,float x,float y,float size,float max,int color);
        void strand(int color,float line,float[] cubic);
        void car(float cx,float cy,float width,float amount);
        void fit(String label,float x,float y,float size,float maxWidth,int color);

    }
    final float w,h,u;
    final Box[] boxes=new Box[NAMES.length];
    final boolean portrait;
    final float centerY,amp;
    final boolean transport;
    Dashboard(int width,int height,boolean transport,Palette palette) {
        this.palette=palette;
        this.transport=transport;
        w=width;h=height;
        portrait=h>w*0.91f;
        u=portrait?Math.min(w/590f,h/710f):Math.min(w/1000f,h/510f);
        float pad=Math.min(w*.072f,52*u);
        float top=portrait?83*u:Math.max(62*u,Math.min(.15f*h,94*u));
        float row=portrait?h-74*u:h-top*1.04f;
        float playY=portrait?row-145*u:row;
        float center=w/2;
        float sideWidth=210*u;
        navUnit=Math.min(w/948f,h/480f);
        float n=navUnit;
        float left=48*n,navY=portrait?65*n:top;
        boxes[HOME_TAB]=new Box(left+85*n,navY,170*n,88*n);
        boxes[BLUETOOTH]=new Box(left+304*n,navY,232*n,88*n);
        boxes[PLAYER]=new Box(left+556*n,navY,236*n,88*n);
        boxes[THEME]=new Box(w-176*n,navY,88*n,88*n);
        boxes[SETTINGS]=new Box(w-left-32*n,navY,88*n,88*n);
        headerHeight=Math.round(navY+48*n);
        boxes[EQUALIZER]=new Box(pad+sideWidth/2,row,sideWidth,92*u);
        boxes[APPS]=new Box(w-pad-sideWidth/2,row,sideWidth,92*u);
        if(transport) {
            boxes[PREV]=new Box(center-116*u,playY,92*u,96*u);
            boxes[PLAY]=new Box(center,playY,108*u,108*u);
            boxes[NEXT]=new Box(center+116*u,playY,92*u,96*u);
        }
        float bottom=transport?playY:row;
        centerY=(top+bottom)*.5f;
        amp=Math.min((bottom-top-112*u)*.49f,portrait?145*u:133*u);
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
    private void speed(Ink p,float x,float y,float k) {
        if(!showSpeed)return;
        int color=speed<0?palette.muted:palette.accent2;
        p.box(palette.panel,palette.line,k,x,y-27*k,148*k,43*k,21.5f*k);
        // Dial and needle, independent of the numeric speed reading.
        float cx=x+25*k,cy=y-4*k;
        for(int i=0;i<9;i++) {
            float a=(float)(Math.PI*(.90+i*.15));
            float dx=(float)Math.cos(a)*k,dy=(float)Math.sin(a)*k;
            p.path(color,k*1.9f,false,cx+dx*9,cy+dy*9,cx+dx*11,cy+dy*11);
        }
        p.path(color,k*2.4f,false,cx-2*k,cy+3*k,cx+6*k,cy-6*k);
        p.text(speed<0?"––":String.valueOf(speed),false,x+47*k,y+2*k,22*k,palette.ink);
        p.text("km/h",false,x+95*k,y+k,15*k,palette.muted);
        if(speed<0)p.fit(speedStatus,x+159*k,y+k,14*k,134*k,palette.muted);
    }
    void wave(Ink p,float progress) {
        motion=showCar?1:progress;
        if(!showCar) {
            ribbon(p,progress);
            if(!stageOnly)speed(p,52*u,headerHeight+35*u,u);
            return;
        }
        float stageW=portrait?Math.min(w*.96f,amp*3.24f):Math.min(w*.596f,amp*4.3f);
        float x=portrait?w*.5f:w*.664f;
        float y=portrait?centerY+54*u:centerY;
        if(palette.key.equals("pearl"))y-=.062f*stageW;
        float baseline=portrait?centerY+54*u:centerY;
        if(!palette.light) {
            p.glow((palette.accent&0xffffff)|0x62000000,x+.077f*stageW,baseline-.03f*stageW,.501f*stageW,.357f*stageW);
            // Three lacquer stripes behind the silhouette.
            for(int k=0;k<3;k++){
                float sx=x+stageW*(.147f+.089f*k), sy=baseline-.226f*stageW;
                float end=sx-.281f*stageW, thick=(k==2?.023f:.072f)*stageW;
                int tint=((k==2?palette.accent2:palette.accent)&0xffffff)|(k==2?0x17000000:0x21000000);
                p.path(tint,0,true,sx,sy,sx+thick,sy,end+thick,baseline+.16f*stageW,end,baseline+.16f*stageW);
            }
            p.glow((palette.accent&0xffffff)|0x55000000,x,baseline+.194f*stageW,.526f*stageW,.078f*stageW);
        }
        if(stageOnly)return;
        p.car(x,y,stageW,progress);
        float left=52*u;
        float k=portrait?Math.min(u,Math.max(.48f*u,amp/120f)):Math.min(u,amp/96f);
        float mid=portrait?headerHeight+52*k:centerY+(showSpeed?-17*k:4*k);
        float width=portrait?w-left*2-(showSpeed?155*k:0):w*.36f-left;
        int highlight=palette.accent2;
        for(int i=0;i<4;i++){
            float ht=(i==0?10:i==1?21:i==2?15:8)*k;
            p.box(highlight,0,0,left+(i*6.4f+1)*k,mid-50*k-ht/2,3.8f*k,ht,2*k);
        }
        String state=hasSession?(playing?"NOW PLAYING":"PAUSED"):"AUDIO SOURCE";
        p.text(state,false,left+38*k,mid-44*k,15*k,highlight);
        String title=song.isEmpty()?(hasSession?"Title unavailable":"Bluetooth"):song;
        p.title(title,left-1*k,mid+7*k,38*k,width,palette.ink);
        p.fit(secondary.isEmpty()?(hasSession?"Bluetooth audio":"Play from your phone"):secondary,
                left,mid+40*k,21*k,width,palette.muted);
        if(!portrait&&duration>0&&elapsed>=0){
            float bar=mid+68*k;
            p.box(palette.line,0,0,left,bar,width,4*k,2*k);
            float f=Math.min(1,elapsed/(float)duration);
            p.box(palette.accent,0,0,left,bar,width*f,4*k,2*k);
            p.box(palette.accent,0,0,left+width*f-4*k,bar-2*k,8*k,8*k,4*k);
            p.text(time(elapsed),false,left,bar+26*k,14*k,palette.muted);
            p.text(time(duration),false,left+width-37*k,bar+26*k,14*k,palette.muted);
        }
        if(portrait)speed(p,w-194*k,mid,k*.88f);
        else speed(p,left,mid+((duration>0&&elapsed>=0)?125:84)*k,k);
    }
    private void tab(Ink p,int key,float x,float y,boolean pressed) {
        boolean chosen=section==key;
        int color=chosen?palette.accent:palette.ink;
        if(pressed||chosen)p.box(pressed?palette.active:palette.tab,chosen?palette.tabLine:0,1,2,y-32,2*x-4,64,32);
        float cx=42;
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
        p.text(NAMES[key],false,68,y+8,23,color);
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
            case THEME:
                p.box(fill,palette.line,1,x-32,y-32,64,64,32);
                for(int i=0;i<3;i++){
                    float xx=x-19+i*10;
                    p.path(i==0?palette.accent:i==1?palette.accent2:palette.ink,0,true,
                        xx,y+11,xx+10,y-11,xx+17,y-11,xx+7,y+11);
                }
                break;
            case SETTINGS:
                p.box(fill,palette.line,1,x-32,y-32,64,64,32);
                gear(p,x,y);
                break;
            case EQUALIZER:
            case APPS:
                p.box(fill,palette.line,1,1,y-34,2*x-2,68,34);
                if(key==EQUALIZER) {
                    sliders(p,41,y);p.text("Equalizer",false,71,y+8,23,palette.ink);
                } else {
                    grid(p,49,y);p.text("All apps",false,79,y+8,23,palette.ink);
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
                p.box(pressed?palette.pressed:palette.accent,0,0,x-46,y-46,92,92,46);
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
