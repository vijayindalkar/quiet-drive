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

/** A single race. The dashboard supplies the clock and drops this renderer at the finish. */
final class KaChow {
    static final int DURATION_MS=2850, BADGE_MS=827;
    // The stock clip opens with a short engine rev before the first syllable.
    private static final int REV_MS=375, BADGE_LENGTH_MS=1650;
    private static final float TURN=(float)(2*Math.PI), DEG=360/TURN;
    private static final String LABEL="KA-CHOW!";
    private static final RectF POSTER=new RectF(0,0,836,470), UNIT=new RectF(-1,-1,1,1);

    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Shader asphalt=new LinearGradient(0,0,0,320,
        new int[]{0x00070912,0xe7232531,0xef0c101b,0x680e1013},
        new float[]{0,.47f,.75f,1},Shader.TileMode.CLAMP);
    private final Shader shadow=new RadialGradient(0,0,1,0xd609090c,0x0009090c,Shader.TileMode.CLAMP);
    private final Shader gold=new LinearGradient(0,-38,0,38,0xfffeef93,0xffffae22,Shader.TileMode.CLAMP);
    private final Path flag=new Path(), streaks=new Path(), sparks=new Path(), dots=new Path();
    private final Path badge=polygon(-97,-4,-129,-19,-64,-24,-78,-45,-31,-33,-20,-57,1,-36,
        35,-61,39,-33,95,-54,77,-25,126,-26,101,-6,137,8,72,16,98,44,41,30,30,53,
        7,32,-27,58,-32,33,-99,51,-73,22,-139,21);
    private final float baseline;
    private final Car wagon;
    private final Bitmap mcqueen;
    private static final RectF RED=new RectF(0,0,633,484);
    private final Path body=new Path(),tongue=new Path(),fold=new Path(),glint=new Path();
    private final Shader embers=new RadialGradient(0,0,1,0xd5fff094,0x00ff6913,Shader.TileMode.CLAMP);
    private final Shader rose=new LinearGradient(0,296,18,480,
        new int[]{0xff53202f,0xffb24c60,0xffec8085,0xffac3c51},
        new float[]{0,.42f,.81f,1},Shader.TileMode.CLAMP);

    KaChow(Context context){
        ink.setStrokeJoin(Paint.Join.ROUND);
        ink.setTypeface(Typeface.create("sans-serif-black",Typeface.ITALIC));
        ink.setTextSize(36);
        ink.setTextAlign(Paint.Align.CENTER);
        ink.setTextScaleX(Math.min(1,199/ink.measureText(LABEL)));
        baseline=-(ink.ascent()+ink.descent())*.5f-2;
        for(int i=-3;i<0;i++)for(int j=-16;j<13;j++)
            if(((i+j)&1)==0)flag.addRect(i,j,i+1,j+1,Path.Direction.CW);
        trail(.27f,.62f,.008f);trail(.22f,.42f,.016f);trail(.17f,.72f,.008f);
        trail(.11f,.40f,.014f);trail(.065f,.57f,.006f);
        star(-119,-46,10);star(117,39,9);star(144,-35,6);
        for(int j=3;j<7;j++)for(int i=-12;i<=12;i++)
            dots.addCircle(i*7+(j%2)*3.5f,j*6,j*.39f,Path.Direction.CW);
        glint.moveTo(-14,0);glint.lineTo(-2,-2);glint.lineTo(0,-17);glint.lineTo(2,-2);
        glint.lineTo(14,0);glint.lineTo(2,2);glint.lineTo(0,17);glint.lineTo(-2,2);glint.close();
        // Clip only this race texture. Keep the owner's original pose and the theme posters separate.
        body.moveTo(19,216);
        body.cubicTo(19,161,49,146,98,140);body.lineTo(139,136);
        body.cubicTo(157,91,168,42,192,34);body.cubicTo(240,15,311,8,382,3);
        body.lineTo(414,15);body.cubicTo(470,-1,475,-1,480,6);
        body.cubicTo(501,40,522,64,522,109);
        body.cubicTo(561,94,606,136,627,191);
        body.quadTo(635,209,616,220);body.lineTo(578,248);
        body.quadTo(552,260,516,222);body.lineTo(500,226);
        body.cubicTo(487,291,475,337,435,329);body.lineTo(409,325);
        body.lineTo(363,351);body.quadTo(351,396,331,404);
        body.quadTo(321,407,288,393);body.lineTo(274,399);
        body.quadTo(279,434,269,440);body.lineTo(214,479);
        body.cubicTo(185,497,132,432,110,368);
        body.cubicTo(50,350,45,323,26,269);body.quadTo(19,250,19,216);body.close();
        mcqueen=load(context,"mcqueen.webp");
        Bitmap b=load(context,"garage/wagon.webp");
        Car challenger;
        try{challenger=b==null?null:new Car(b,"wagon");}
        catch(RuntimeException|OutOfMemoryError unavailable){challenger=null;}
        wagon=challenger;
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
    private static Bitmap load(Context ctx,String asset){
        try(InputStream in=ctx.getAssets().open(asset)){
            BitmapFactory.Options opt=new BitmapFactory.Options();
            opt.inScaled=false;opt.inSampleSize=2;
            return BitmapFactory.decodeStream(in,null,opt);
        }catch(IOException|RuntimeException|OutOfMemoryError unavailable){return null;}
    }

    private static float ease(float t){
        t=Math.max(0,Math.min(1,t));
        return t*t*(3-2*t);
    }

    // One track plane. Compare the front of each car with the stripe in its own lane.
    static final float SLOPE=2.4f, RED_SCALE=.535f, CHECK_WIDTH=3*22;
    static float stripe(float y){return -300+(y-171)*SLOPE;}
    static float travel(float half,float t){
        float d=2*t-1;
        return -(half+470)*d*(.043f+.957f*d*d);
    }
    static float reach(float t){return ease((t-.28f)/.204f)*(1-ease((t-.685f)/.19f));}
    static float redX(float run,float t){return 42+run+52*(1-ease((t-.22f)/.27f));}
    static float wagonX(float run){return -305+run;}
    static float tipX(float k){return 329-512*k;}
    static float tipY(float k){return 405+65*k;}

    /** Return true only on frames that actually draw the caption. Still mode uses t = 0.5. */
    boolean draw(Canvas c,int width,int height,float t){
        if(width<=0||height<=0||!(t>0&&t<1))return false;
        int mark=c.save();
        try{
            c.clipRect(0,0,width,height);
            float u=Math.min(height/320f,width/858f),half=width/(2*u);
            c.translate(width*.5f,height*.5f-160*u);c.scale(u,u);
            if(mcqueen==null||wagon==null)return burst(c,0,160,208,t);
            float run=travel(half,t);
            road(c,half,t);
            race(c,wagon,wagonX(run),171,318,half+165,-.007f*(float)Math.sin(TURN*t));
            finish(c,redX(run,t),reach(t),t);
            return burst(c,67,48,136,t);
        }finally{c.restoreToCount(mark);}
    }

    private void road(Canvas c,float half,float t){
        float fade=ease(t*10)*ease((1-t)*10);
        int mark=c.save();
        ink.setShader(asphalt);ink.setAlpha((int)(255*fade));
        c.drawRect(-half,0,half,320,ink);ink.setShader(null);
        ink.setColor(0xfffff2bd);ink.setAlpha((int)(115*fade));ink.setStrokeWidth(1.35f);
        c.drawLine(-half,314,half,314,ink);
        ink.setAlpha((int)(88*fade));ink.setStrokeWidth(2);
        for(float x=-half-85+(t*235)%85;x<half;x+=85)c.drawLine(x,187,x+51,187,ink);
        c.clipRect(-half,12,half,320);
        c.translate(stripe(171),171);c.skew(SLOPE,0);c.scale(CHECK_WIDTH/3,12);c.skew(0,-.38f);
        ink.setColor(0xff111420);ink.setAlpha((int)(247*fade));c.drawRect(-3,-16,0,13,ink);
        ink.setColor(0xfffff7e5);ink.setAlpha((int)(235*fade));c.drawPath(flag,ink);
        c.restoreToCount(mark);
    }

    private void finish(Canvas c,float x,float k,float t){
        int mark=c.save();
        c.translate(x,310);
        // A few hot flecks stream from the skidding rim, behind the body.
        c.save();c.translate(249,-118);
        c.save();c.scale(84,21);ink.setShader(embers);ink.setAlpha(200);
        c.drawRect(UNIT,ink);ink.setShader(null);c.restore();
        for(int i=0;i<36;i++){
            float age=(t*6.5f+i*.618034f)%1,dx=88+(i*41%136);
            float dy=(i*17%57)-45,tail=(1-age)*.11f;
            float y=dy*age+26*age*age;
            ink.setColor(i%3==0?0xffffa32b:0xffffed98);
            ink.setAlpha((int)(244*(1-age)));ink.setStrokeWidth(i%5==0?2.2f:1.2f);
            c.drawLine(age*dx,y,(age+tail)*dx,y+tail*(dy+52*age),ink);
        }
        c.restore();
        c.save();c.translate(145,-4);c.scale(178,12);
        ink.setShader(shadow);ink.setAlpha(243);c.drawRect(UNIT,ink);ink.setShader(null);c.restore();
        c.scale(RED_SCALE,RED_SCALE);c.translate(0,-484);
        // Load comes off the back wheel as McQueen dives toward the stripe.
        float air=(1-k)*(float)Math.sin(t*28);
        c.rotate(-1.7f*air,190,481);
        c.save();c.clipPath(body);
        ink.setColor(0xffffffff);c.drawBitmap(mcqueen,null,RED,ink);c.restore();
        if(k>0){
            float end=tipX(k),low=tipY(k);
            // The sides unroll from fixed corners of the mouth. Keep the tip rounded at full reach.
            tongue.reset();tongue.moveTo(227,325);
            tongue.cubicTo(226,306,274,300,290,287);
            tongue.cubicTo(304,277,330,255,338,256);
            tongue.quadTo(359,277,363,349);
            tongue.cubicTo(360,379,341-22*k,405,329-35*k,410);
            tongue.cubicTo(325-90*k,410+7*k,end+74*k,low+9*k,end,low);
            tongue.cubicTo(end-24-44*k,low-2,end-79+3*k,low-43,end-88+59*k,low-60);
            tongue.cubicTo(end-101+123*k,low-84,212-52*k,351-15*k,227,325);tongue.close();
            ink.setColor(0xff50182b);ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(4);
            int opacity=(int)(255*ease(k*6));
            ink.setAlpha(opacity);c.drawPath(tongue,ink);
            ink.setStyle(Paint.Style.FILL);ink.setShader(rose);c.drawPath(tongue,ink);ink.setShader(null);
            // A soft lower lip curls under as the tip skims the track.
            c.save();c.clipPath(tongue);
            fold.reset();fold.moveTo(364,329);
            fold.cubicTo(349,374,325,386,284,392);
            fold.cubicTo(224,400,end+72*k,low-6,end,low-9);
            fold.quadTo(end-54,low-14,end-56,low-43);
            fold.lineTo(end-120,low);fold.lineTo(end-120,low+22);fold.lineTo(378,low+22);fold.lineTo(378,329);fold.close();
            ink.setColor(0xff761f37);ink.setAlpha((int)(98*k));c.drawPath(fold,ink);
            fold.reset();fold.moveTo(297,297);
            fold.cubicTo(302-58*k,337,319-212*k,366,end+32*k,low-20);
            fold.cubicTo(267-180*k,370,292-62*k,336,297,297);
            ink.setColor(0xff74253e);ink.setAlpha((int)(opacity*.42f));c.drawPath(fold,ink);
            if(k>.5f){
                fold.reset();fold.moveTo(end-39,low-41);
                fold.quadTo(end-28,low-61,end+68,low-68);
                fold.quadTo(end-19,low-55,end-39,low-33);
                ink.setColor(0xffffc2af);ink.setAlpha((int)(155*ease((k-.5f)*2)));c.drawPath(fold,ink);
            }
            c.restore();
        }
        c.restoreToCount(mark);
        float sparkle=ease((t-.453f)/.037f)*ease((.565f-t)/.076f);
        if(sparkle>0){
            c.save();c.translate(stripe(302)-CHECK_WIDTH,302);c.scale(sparkle,sparkle);
            ink.setColor(0xffffd44b);c.drawPath(glint,ink);
            c.scale(.64f,.64f);ink.setColor(0xffffffff);c.drawPath(glint,ink);c.restore();
        }
    }

    private void race(Canvas c,Car car,float x,float y,float size,float start,float pitch){
        if(car==null)return;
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

    private boolean burst(Canvas c,float x,float y,float size,float t){
        int ms=Math.round(t*DURATION_MS)-BADGE_MS;
        if(ms<0||ms>=BADGE_LENGTH_MS)return false;
        float a=(.12f+.88f*ease(ms/(float)REV_MS))*ease((BADGE_LENGTH_MS-ms)/185f);
        float pop=ms<REV_MS?ease(ms/(float)REV_MS):1-ease((ms-REV_MS)/205f);
        float scale=size*(.85f+.15f*a+.11f*pop)/208;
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
        return true;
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
