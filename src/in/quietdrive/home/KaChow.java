package in.quietdrive.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import java.io.IOException;
import java.io.InputStream;

/** A single silent race. The owner supplies the clock and drops this renderer at the finish. */
final class KaChow {
    private static final float TURN=(float)(2*Math.PI), DEG=360/TURN;
    private static final String LABEL="KA-CHOW!";
    private static final RectF POSTER=new RectF(0,0,836,470), UNIT=new RectF(-1,-1,1,1);

    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Shader asphalt=new LinearGradient(0,-2,0,1,
        new int[]{0x00070912,0x93151723,0xab070a13,0x000e1013},
        new float[]{0,.47f,.75f,1},Shader.TileMode.CLAMP);
    private final Shader shadow=new RadialGradient(0,0,1,0xd609090c,0x0009090c,Shader.TileMode.CLAMP);
    private final Shader gold=new LinearGradient(0,-38,0,38,0xfffeef93,0xffffae22,Shader.TileMode.CLAMP);
    private final Path flag=new Path(), streaks=new Path(), sparks=new Path(), dots=new Path();
    private final Path badge=polygon(-97,-4,-129,-19,-64,-24,-78,-45,-31,-33,-20,-57,1,-36,
        35,-61,39,-33,95,-54,77,-25,126,-26,101,-6,137,8,72,16,98,44,41,30,30,53,
        7,32,-27,58,-32,33,-99,51,-73,22,-139,21);
    private final float baseline;
    private final Car flash,wagon;

    KaChow(Context context){
        ink.setStrokeJoin(Paint.Join.ROUND);
        ink.setTypeface(Typeface.create("sans-serif-black",Typeface.ITALIC));
        ink.setTextSize(36);
        ink.setTextAlign(Paint.Align.CENTER);
        ink.setTextScaleX(Math.min(1,199/ink.measureText(LABEL)));
        baseline=-(ink.ascent()+ink.descent())*.5f-2;
        for(int i=0;i<5;i++)for(int j=-4;j<3;j++)
            if(((i+j)&1)==0)flag.addRect(i,j,i+1,j+1,Path.Direction.CW);
        trail(.27f,.62f,.008f);trail(.22f,.42f,.016f);trail(.17f,.72f,.008f);
        trail(.11f,.40f,.014f);trail(.065f,.57f,.006f);
        star(-119,-46,10);star(117,39,9);star(144,-35,6);
        for(int j=3;j<7;j++)for(int i=-12;i<=12;i++)
            dots.addCircle(i*7+(j%2)*3.5f,j*6,j*.39f,Path.Direction.CW);
        flash=load(context,true);
        wagon=load(context,false);
    }

    private static Path polygon(float... xy){
        Path p=new Path(); p.moveTo(xy[0],xy[1]);
        for(int i=2;i<xy.length;i+=2)p.lineTo(xy[i],xy[i+1]);
        p.close();return p;
    }
    private void star(float x,float y,float s){
        float r=s*.23f;
        sparks.moveTo(x,y-s);sparks.lineTo(x+r,y-r);sparks.lineTo(x+s*.85f,y);
        sparks.lineTo(x+r,y+r);sparks.lineTo(x,y+s);sparks.lineTo(x-r,y+r);
        sparks.lineTo(x-s*.85f,y);sparks.lineTo(x-r,y-r);sparks.close();
    }
    private void trail(float y,float w,float h){
        streaks.moveTo(.78f,-y);streaks.lineTo(.78f+w,-y-h);
        streaks.lineTo(.78f,-y-h*1.45f);streaks.close();
    }
    private static Car load(Context ctx,boolean red){
        try(InputStream in=ctx.getAssets().open(red?"garage/flash.webp":"garage/wagon.webp")){
            BitmapFactory.Options opt=new BitmapFactory.Options();
            opt.inScaled=false;opt.inSampleSize=2;
            Bitmap b=BitmapFactory.decodeStream(in,null,opt);
            return b==null?null:new Car(b,red);
        }catch(IOException|RuntimeException|OutOfMemoryError unavailable){return null;}
    }

    private static float ease(float t){
        t=Math.max(0,Math.min(1,t));
        return t*t*(3-2*t);
    }

    /** Coordinates are local to the clear band below navigation and above the dock. */
    void draw(Canvas c,int width,int height,float t){
        if(width<=0||height<=0||!(t>0&&t<1))return;
        float size=Math.min(width*.415f,height*.965f);
        int mark=c.save();
        try{
            c.clipRect(0,0,width,height);
            if(flash==null&&wagon==null){
                burst(c,width*.5f,height*.5f,size*.72f,.5f);
                return;
            }
            float ground=height*.5f+size*.318f;
            float distance=(width+2.2f*size)*(t+.61f*(float)Math.sin(TURN*t)/TURN);
            float start=width+.05f*size,lead=start-distance;
            float gap=size*(1.14f-.11f*(float)Math.sin(Math.PI*t));
            road(c,width,ground,size,t);
            float pitch=-.007f*(float)Math.sin(TURN*t);
            race(c,flash,lead,ground-size*.047f,size,start,pitch);
            race(c,wagon,lead+gap,ground,size,start,pitch);
            burst(c,lead+(gap+size)*.5f,ground-size*.596f,size*.594f,t);
        }finally{c.restoreToCount(mark);}
    }

    private void road(Canvas c,int width,float y,float size,float t){
        float fade=ease(t*10)*ease((1-t)*10),depth=size*.16f;
        int mark=c.save();
        c.translate(0,y);
        c.save();c.scale(1,depth);
        ink.setShader(asphalt);ink.setAlpha((int)(255*fade));
        c.drawRect(0,-2,width,1,ink);ink.setShader(null);c.restore();
        ink.setColor(0xfffff2bd);ink.setAlpha((int)(144*fade));ink.setStrokeWidth(1.5f);
        c.drawLine(0,.47f*depth,width,.47f*depth,ink);
        ink.setColor(0xffffe8cb);ink.setAlpha((int)(107*fade));ink.setStrokeWidth(2);
        float step=Math.max(size*.28f,width/32f);
        for(float x=(3*t%1-1)*step;x<width;x+=step)
            c.drawLine(x,-.68f*depth,x+step*.68f,-.68f*depth,ink);
        c.translate(width*.13f,0);c.skew(-.78f,0);
        float tile=size*.034f;c.scale(tile,tile);
        ink.setColor(0xfffff2d7);ink.setAlpha((int)(115*fade));c.drawPath(flag,ink);
        c.restoreToCount(mark);
    }

    private void race(Canvas c,Car car,float x,float y,float size,float start,float pitch){
        if(car==null||x+size<0||x>start-.05f*size)return;
        int mark=c.save();
        c.translate(x,y);
        c.save();c.scale(size,size);
        ink.setShader(car.light);ink.setAlpha((int)(255*ease((x+size)/(.52f*size))));
        c.drawPath(streaks,ink);c.restore();
        float scale=size/836,roll=(start-x)/scale;
        c.scale(scale,scale);
        c.save();c.translate(426,0);c.scale(376,14);
        ink.setShader(shadow);ink.setAlpha(255);c.drawRect(UNIT,ink);
        ink.setShader(null);c.restore();
        c.translate(0,-car.contact);
        float lift=1.45f*(float)Math.sin(roll/97)+.62f*(float)Math.cos(roll/44);
        car.draw(c,ink,roll,lift,pitch+.002f*(float)Math.sin(roll/109),255);
        c.restoreToCount(mark);
    }

    private void burst(Canvas c,float x,float y,float size,float t){
        float phase=(t-.29f)/.42f;
        if(phase<=0||phase>=1)return;
        float a=ease(phase/.19f)*ease((1-phase)/.16f);
        float scale=size*(.85f+.15f*a+.11f*(float)Math.sin(Math.PI*Math.min(1,phase/.27f)))/208;
        int opacity=(int)(255*a),mark=c.save();
        c.translate(x,y);c.rotate(-6.59f);c.scale(scale,scale);
        c.save();c.translate(-3,5);
        ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(9);ink.setColor(0xff31171f);
        ink.setAlpha(opacity);c.drawPath(badge,ink);
        ink.setStyle(Paint.Style.FILL);ink.setColor(0xffe04d31);
        ink.setAlpha(opacity);c.drawPath(badge,ink);c.restore();
        ink.setShader(gold);c.drawPath(badge,ink);ink.setShader(null);
        ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(3);ink.setColor(0xfffffcdb);
        ink.setAlpha(opacity);c.drawPath(badge,ink);
        ink.setStyle(Paint.Style.FILL);c.drawPath(sparks,ink);
        c.save();c.clipPath(badge);ink.setColor(0xfff57832);ink.setAlpha((int)(102*a));
        c.drawPath(dots,ink);c.restore();
        ink.setColor(0xfffff5c8);ink.setAlpha(opacity);ink.setStyle(Paint.Style.STROKE);
        ink.setStrokeWidth(2);c.drawText(LABEL,0,baseline,ink);
        ink.setStyle(Paint.Style.FILL);ink.setColor(0xff2b1821);ink.setAlpha(opacity);
        c.drawText(LABEL,0,baseline,ink);
        c.restoreToCount(mark);
    }

    /** Poster-space motion shared by a manual replay and either half of a shuffle. */
    static final class Entry {
        static final int MS=1500;
        private final Car car;
        private final int direction;

        // A positive sign means the car faces right. Unknown portraits stay still.
        static int direction(String key){
            if(key==null)return 0;
            switch(key){
                case "flash": case "pearl": case "wagon": case "tow": return -1;
                case "storm": case "king": case "coast": return 1;
                default: return 0;
            }
        }
        static Entry forPoster(String key,Bitmap poster){
            if(poster==null||direction(key)==0)return null;
            try{return new Entry(poster,key);}
            catch(RuntimeException|OutOfMemoryError unavailable){return null;}
        }
        private Entry(Bitmap poster,String key){
            direction=direction(key);
            car=new Car(poster,key);
        }

        // The last 16% is reserved for the springs, with both wheels stationary.
        static float fraction(float t){
            float u=Math.max(0,Math.min(1,t/.84f));
            return (1-u)*(1-u)*(1+.38f*u);
        }
        void draw(Canvas c,Paint p,float distance,float t){
            if(t>=1){c.drawBitmap(car.poster,null,POSTER,p);return;}
            float u=Math.min(1,t/.84f),bounce=Math.max(0,(t-.84f)/.16f);
            float remain=distance*fraction(t);
            float load=ease(u)*(float)(Math.cos(5.8*bounce)*Math.exp(-4*bounce));
            float lift=1.55f*load+.95f*(1-u)*(float)Math.sin(remain/47);
            int wheelAlpha=Math.round(255*(1-ease((bounce-.14f)/.86f)));
            move(c,p,-direction*remain,lift,direction*.008f*load,wheelAlpha);
        }
        void exit(Canvas c,Paint p,float distance,float t){
            if(t<=0){c.drawBitmap(car.poster,null,POSTER,p);return;}
            float u=Math.min(1,t);
            float offset=direction*distance*u*u*(1.38f-.38f*u);
            float push=ease(u/.23f)*(1-ease((u-.23f)/.5f));
            float lift=-.72f*push+.84f*u*(float)Math.sin(Math.abs(offset)/47);
            move(c,p,offset,lift,-direction*.006f*push,Math.round(255*ease(u/.16f)));
        }
        private void move(Canvas c,Paint p,float offset,float lift,float pitch,int alpha){
            int mark=c.save();
            c.translate(offset,0);
            // Angle is measured from the original parked pose in both directions.
            car.draw(c,p,-offset,lift,pitch,alpha);
            c.restoreToCount(mark);
        }
    }

    private static final class Car {
        final Bitmap poster;
        final Path arches=new Path(),shell=new Path();
        final Wheel front,rear,inset;
        final int contact;
        final float radius,pivot;
        final Shader light;

        Car(Bitmap b,boolean red){this(b,red?"flash":"wagon");}

        Car(Bitmap b,String key){
            poster=b;
            int color="flash".equals(key)?0xffff7231:0xff5dffdf;
            light=new LinearGradient(.78f,0,1.5f,0,color,color&0xffffff,Shader.TileMode.CLAMP);
            if("flash".equals(key)||"pearl".equals(key)){
                // The Pearl poster uses the same source crop translated by (+18,+50).
                boolean pearl="pearl".equals(key);
                int dx=pearl?18:0,dy=pearl?50:0;
                contact=392+dy;radius=93.2f;
                arches.moveTo(337+dx,368+dy);arches.cubicTo(349+dx,358+dy,355+dx,339+dy,361+dx,309+dy);
                arches.cubicTo(370+dx,257+dy,380+dx,219+dy,409+dx,206+dy);arches.cubicTo(439+dx,191+dy,476+dx,210+dy,488+dx,254+dy);
                arches.cubicTo(497+dx,284+dy,497+dx,319+dy,487+dx,339+dy);arches.lineTo(467+dx,397+dy);
                arches.lineTo(347+dx,397+dy);arches.close();
                arches.moveTo(660+dx,360+dy);arches.lineTo(679+dx,354+dy);arches.cubicTo(688+dx,348+dy,688+dx,310+dy,695+dx,276+dy);
                arches.quadTo(706+dx,214+dy,737+dx,210+dy);arches.quadTo(764+dx,208+dy,772+dx,273+dy);
                arches.lineTo(774+dx,299+dy);arches.lineTo(773+dx,388+dy);arches.lineTo(679+dx,388+dy);arches.close();
                front=new Wheel(b,418+dx,297+dy,72,86,.031f,Wheel.FRONT);
                rear=new Wheel(b,734.5f+dx,298.5f+dy,37,71,.022f,Wheel.RING);
                inset=new Wheel(b,722+dx,298+dy,16,39,.02f,Wheel.HUB);
            }else if("wagon".equals(key)){
                contact=442;radius=82;
                arches.moveTo(424,411);arches.cubicTo(423,391,432,328,447,305);
                arches.cubicTo(459,283,474,273,490,272);arches.cubicTo(518,270,534,307,538,351);
                arches.lineTo(538,412);arches.lineTo(538,450);arches.lineTo(373,450);
                arches.lineTo(376,429);arches.lineTo(425,429);arches.close();
                arches.moveTo(695,373);arches.cubicTo(696,348,711,295,726,278);
                arches.cubicTo(743,256,769,259,781,291);arches.lineTo(791,328);
                arches.lineTo(794,430);arches.lineTo(681,433);arches.lineTo(681,400);
                arches.lineTo(698,399);arches.close();
                front=new Wheel(b,482,361,46,65,.052f,Wheel.ALLOY);
                rear=new Wheel(b,754,347,28,58,.038f,Wheel.ALLOY);
                inset=null;
            }else if("storm".equals(key)){
                contact=408;radius=111;
                arches.moveTo(192,294);arches.cubicTo(195,244,224,116,273,201);
                arches.lineTo(287,333);arches.quadTo(288,368,345,381);
                arches.lineTo(354,415);arches.lineTo(188,415);arches.close();
                arches.moveTo(32,246);arches.quadTo(59,106,75,202);
                arches.lineTo(77,335);arches.lineTo(32,336);arches.close();
                front=new Wheel(b,283,296,89,106,.016f,Wheel.STORM);
                rear=new Wheel(b,56,251,17,69,-.063f,Wheel.FAR);
                inset=null;
            }else if("king".equals(key)){
                contact=442;radius=89;
                arches.moveTo(260,349);arches.cubicTo(257,249,329,249,336,314);
                arches.lineTo(344,387);arches.quadTo(349,410,379,419);
                arches.lineTo(386,449);arches.lineTo(282,449);arches.close();
                arches.moveTo(105,292);arches.quadTo(107,230,136,283);
                arches.lineTo(155,356);arches.lineTo(148,396);arches.lineTo(99,396);arches.close();
                front=new Wheel(b,324,351,65,89,0,Wheel.KING);
                rear=new Wheel(b,121,309,19,70,.05f,Wheel.KING_REAR);
                inset=null;
            }else if("coast".equals(key)){
                contact=439;radius=99;
                arches.moveTo(211,355);arches.quadTo(219,135,277,253);
                arches.quadTo(294,346,329,366);arches.lineTo(337,441);
                arches.lineTo(224,442);arches.close();
                arches.moveTo(56,298);arches.quadTo(60,113,95,254);
                arches.lineTo(97,362);arches.lineTo(57,380);arches.close();
                front=new Wheel(b,273,340,47.8f,79,.038f,Wheel.COAST);
                rear=new Wheel(b,74,292,13,62,-.017f,Wheel.FAR);
                inset=null;
            }else{
                contact=449;radius=68;
                arches.moveTo(381,395);arches.lineTo(446,372);arches.lineTo(459,315);
                arches.quadTo(503,306,514,381);arches.lineTo(504,456);
                arches.lineTo(377,456);arches.close();
                arches.moveTo(148,345);arches.quadTo(191,369,267,399);
                arches.lineTo(261,449);arches.lineTo(141,449);arches.close();
                arches.moveTo(595,350);arches.quadTo(612,253,641,345);
                arches.lineTo(641,430);arches.lineTo(593,430);arches.close();
                front=new Wheel(b,451,383,40,46,.026f,Wheel.TOW);
                rear=new Wheel(b,624,368,11,37,.05f,Wheel.FAR);
                inset=new Wheel(front,208,387,39,36);
            }
            // Center pitch between the axles of right-facing posters.
            pivot=front.x>rear.x?(front.x+rear.x)*.5f:570;
            shell.setFillType(Path.FillType.EVEN_ODD);
            shell.addRect(0,0,836,470,Path.Direction.CW);shell.addPath(arches);
        }

        void draw(Canvas c,Paint p,float distance,float heave,float pitch,int opacity){
            // The two axles share a physical rolling radius. Their projected sizes differ.
            float angle=-(distance/radius)*DEG;
            int mark=c.save();
            c.clipPath(arches);c.drawBitmap(poster,null,POSTER,p);
            front.spin(c,p,angle,opacity);rear.spin(c,p,angle,opacity);
            if(inset!=null)inset.spin(c,p,angle,opacity);
            p.setAlpha(255);
            c.restoreToCount(mark);
            mark=c.save();
            // Keep the two clip boundaries coincident. Moving the shell's clip
            // with the suspension opens a slit in the shadow under the tire.
            c.clipPath(shell);
            c.translate(0,heave);c.rotate(pitch*DEG,pivot,contact);
            c.drawBitmap(poster,null,POSTER,p);
            c.restoreToCount(mark);
        }
    }

    /** Rectify each wheel once. Only the rotation and projection run on each frame. */
    private static final class Wheel {
        static final int FRONT=0,RING=1,HUB=2,ALLOY=3;
        static final int KING=4,STORM=5,COAST=6,TOW=7,FAR=8,KING_REAR=9;
        final Bitmap disk;
        final float x,y,rx,ry,shear;
        final boolean alloy,storm,shaded;

        // Tow's other front rim sits in deep shade behind the diagonal bumper.
        Wheel(Wheel near,float x,float y,float rx,float ry){
            this.x=x;this.y=y;this.rx=rx;this.ry=ry;shear=0;
            disk=near.disk;shaded=true;alloy=storm=false;
        }

        Wheel(Bitmap source,float x,float y,float rx,float ry,float shear,int part){
            this.x=x;this.y=y;this.rx=rx;this.ry=ry;this.shear=shear;
            alloy=part==ALLOY;storm=part==STORM;shaded=false;
            // The large Home portrait needs more detail than the smaller sprint.
            final int SIDE=source.getWidth()>400&&part!=HUB&&part!=FAR&&part!=KING_REAR?128:64;
            disk=Bitmap.createBitmap(SIDE,SIDE,Bitmap.Config.ARGB_8888);
            Canvas sample=new Canvas(disk);
            sample.translate(SIDE/2,SIDE/2);sample.scale(SIDE/(2*rx),SIDE/(2*ry));
            sample.skew(-shear,0);sample.translate(-x,-y);
            sample.drawBitmap(source,null,POSTER,new Paint(Paint.FILTER_BITMAP_FLAG));
            int[] data=new int[SIDE*SIDE];disk.getPixels(data,0,SIDE,0,0,SIDE,SIDE);
            // Fill parts hidden by fenders in the rectified disk, before rotation.
            // A half-turn preserves the reading direction of tire lettering.
            for(int i=0;i<data.length;i++){
                float a=(2*(i%SIDE)+1-SIDE)*64f/SIDE,b=(2*(i/SIDE)+1-SIDE)*64f/SIDE,r=a*a+b*b;
                if((part==FRONT&&r>2100&&a<b*.36f)||(part==RING&&a>0)||(part==HUB&&a<-34)
                    ||(part==KING&&a>0)||(storm&&a>.17f*b)||(part==KING_REAR&&a<.06f*b)){
                    data[i]=data[data.length-1-i];
                }else if(part==TOW&&r<=4096){
                    // Feather the edge of the rusted rim behind the bumper.
                    float d=Math.min(10-.24f*b-a,6-.34f*a-b);
                    if(d>0){
                        int near=data[i],far=data[data.length-1-i];
                        int w=Math.min(256,(int)(d*13));
                        int rb=(near&0xff00ff)*(256-w)+(far&0xff00ff)*w;
                        int g=(near&0x00ff00)*(256-w)+(far&0x00ff00)*w;
                        data[i]=0xff000000|((rb>>>8)&0xff00ff)|((g>>>8)&0x00ff00);
                    }
                }else if(part==COAST&&r<=4096&&a>29+.46f*b){
                    // Five spokes. Borrow one two steps around, 144 degrees away.
                    int u=(int)((64-.809017f*a-.587785f*b)*SIDE/128);
                    int v=(int)((64+.587785f*a-.809017f*b)*SIDE/128);
                    data[i]=data[Math.min(SIDE-1,v)*SIDE+Math.min(SIDE-1,u)];
                }
            }
            for(int i=0;i<data.length;i++){
                float a=(2*(i%SIDE)+1-SIDE)*64f/SIDE,b=(2*(i/SIDE)+1-SIDE)*64f/SIDE,r=a*a+b*b;
                if(r>4096||(part==RING&&r<2160)){data[i]=0;continue;}
                int col=data[i],red=(col>>16)&255,green=(col>>8)&255,blue=col&255;
                if((part==FRONT||part==RING)&&r>2390&&red>green+44)data[i]=0xff272323;
                // At Home detail, clear a sliver of the arch beside the tire lettering.
                if(SIDE>64&&part==FRONT&&Math.abs(b)>50&&a/b>.09f&&a/b<.37f)data[i]=0xff292526;
                // On the steel wheels the letters move around the recessed rim.
                if(part==KING||part==KING_REAR){
                    if(r<(part==KING?2630:2350)){data[i]=0;continue;}
                    float gray=Math.max(0,Math.min(1,(red-74)/121f));
                    if(blue>red+20||part==KING&&Math.abs(a)<14)gray=0;
                    int value=(int)(gray*153);
                    data[i]=0xff362629+value*0x010101;
                }
                if(part==TOW){
                    int edge=Math.min(255,(int)((4096-r)*.30f));
                    data[i]=(edge<<24)|(col&0xffffff);
                }
                if(storm&&r<2170){
                    int alpha=Math.min(255,Math.max(0,(blue-8)*8));
                    if(red>green+8)alpha=0;
                    data[i]=(alpha<<24)|(col&0xffffff);
                }
                // The alloy spokes turn in front of a stationary caliper.
                if(alloy&&SIDE>64&&Math.min(blue,green)>red+16)data[i]=0;
                else if(alloy&&r>390&&r<3400){
                    int floor=Math.min(red,Math.min(green,blue));
                    int alpha=Math.min(255,Math.max(0,(floor-20)*6));
                    if(Math.min(blue,green)>red+19)alpha=0;
                    data[i]=(alpha<<24)|(col&0xffffff);
                }
            }
            disk.setPixels(data,0,SIDE,0,0,SIDE,SIDE);
        }

        void spin(Canvas c,Paint p,float angle,int opacity){
            int mark=c.save();
            c.translate(x,y);c.skew(shear,0);c.scale(rx,ry);
            if(storm){
                p.setColor(0xff0d0d10);p.setAlpha(opacity);c.drawOval(-.74f,-.74f,.74f,.74f,p);
                p.setColor(0xff542612);p.setAlpha(opacity);c.drawOval(-.28f,-.40f,.04f,.52f,p);
                p.setColor(0xff73361c);p.setAlpha(opacity);c.drawOval(-.23f,-.31f,-.14f,.41f,p);
                p.setColor(0xffffffff);
            }
            if(alloy){
                p.setColor(0xff19181a);p.setAlpha(opacity);c.drawOval(UNIT,p);
                p.setColor(0xff00b497);p.setAlpha(opacity);c.drawOval(-.88f,-.47f,-.54f,.43f,p);
                p.setColor(0xff007866);p.setAlpha(opacity);c.drawOval(-.83f,-.23f,-.76f,.25f,p);
                p.setColor(0xffffffff);
            }
            p.setAlpha(shaded?opacity/4:opacity);c.rotate(angle);
            c.drawBitmap(disk,null,UNIT,p);
            c.restoreToCount(mark);
        }
    }
}
