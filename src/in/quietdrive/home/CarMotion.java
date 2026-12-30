package in.quietdrive.home;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/** Five two-second expressions. All measurements use the original 836 by 470 illustration. */
final class CarMotion {
    static final boolean ENABLED=true;
    private static final int COOL=0x7fe0ff, ICE=0xa5c8ff, GOLD=0xffa938, WARM=0xffd68c;
    private static final RectF AREA=new RectF(0,0,836,470);
    private final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Path star=new Path();
    private final CarEyes eyes;
    private final String key;
    private final float[] pose,near,far,indicator,trace,trace2;
    private final Shader cool=glow(COOL),ice=glow(ICE),gold=glow(GOLD),warm=glow(WARM);
    private final Shader lens=new RadialGradient(0,0,1.14f,
        new int[]{0xfffffffc,0xe0ffffff,0x00ffffff},new float[]{0,.54f,1},Shader.TileMode.CLAMP);

    CarMotion(Dashboard.Palette theme){
        key=theme.key;
        eyes=new CarEyes(key);
        // Pose = tire contact, signed suspension travel, timing offset, two reflection points.
        // Lens = center, radii, angle (rad), halo radius and tint. A missing lens stays dark.
        switch(key){
            case "wagon":
                pose=new float[]{480,443,-1,0,283,274,563,174};
                near=new float[]{373,374,9,9,0,47,WARM};far=new float[]{87,368,9,9,0,41,WARM};
                indicator=new float[]{372,283,17,4,-.1f,37,GOLD};
                trace=new float[]{134,251,126,242,115,238,103,231};
                trace2=new float[]{336,254,353,246,387,240,413,234,430,229};break;
            case "flash":
                pose=new float[]{417,391,-.82f,.15f,336,248,213,225};
                near=new float[]{271,231,24,6,-.21f,51,COOL};far=new float[]{67,240,9,6,-.79f,32,COOL};
                indicator=new float[]{308,227,15,5,-.54f,36,GOLD};
                trace=new float[]{344,100,355,99,366,97};trace2=new float[]{492,91,511,90,530,89};break;
            case "pearl":
                pose=new float[]{435,440,-.74f,-.12f,184,284,165,294};
                near=new float[]{289,281,24,6,-.23f,51,ICE};far=new float[]{85,290,9,6,-.79f,33,ICE};
                indicator=new float[]{326,277,15,5,-.54f,37,GOLD};
                trace=new float[]{129,316,154,314,183,312,218,308};trace2=null;break;
            case "storm":
                pose=new float[]{285,408,.67f,.20f,663,282,367,188};
                near=new float[]{389,217,12,4,1.05f,40,ICE};far=new float[]{788,205,12,3.5f,.92f,35,ICE};
                indicator=new float[]{385,271,9,3,-1.14f,26,GOLD};
                trace=new float[]{347,166,368,190,394,232,385,276};
                trace2=new float[]{743,154,768,180,799,220,799,257};break;
            case "king":
                pose=new float[]{333,444,1.04f,-.06f,723,346,174,289};
                near=new float[]{514,327,16,10,0,38,COOL};far=new float[]{695,319,14,9,0,31,COOL};
                indicator=null;trace=new float[]{126,37,208,34,292,39};trace2=null;break;
            case "tow":
                pose=new float[]{443,449,-1.32f,.08f,310,268,367,200};
                near=new float[]{185.6f,195.1f,14.6f,15.5f,.14f,66,WARM};
                far=indicator=trace=trace2=null;break;
            case "coast":
                pose=new float[]{290,441,.85f,-.18f,580,232,218,139};
                near=new float[]{365,223,25,14,.92f,62,ICE};far=new float[]{740,249,22,10,.96f,48,ICE};
                indicator=new float[]{294,259,11,3,.16f,30,GOLD};
                trace=new float[]{341,198,360,228,385,255,414,256};trace2=null;break;
            default:throw new IllegalArgumentException(key);
        }
        star.moveTo(0,-.85f);star.quadTo(.044f,-.044f,1.16f,0);
        star.quadTo(.044f,.044f,0,.85f);star.quadTo(-.044f,.044f,-1.16f,0);
        star.quadTo(-.044f,-.044f,0,-.85f);star.close();
        star.addCircle(0,0,.133f,Path.Direction.CW);
        brush.setStrokeCap(Paint.Cap.ROUND);
    }

    private static Shader glow(int rgb){
        return new RadialGradient(0,0,1,new int[]{0xfffffffb,0xe6000000|rgb,0x5c000000|rgb,0x19000000|rgb,rgb},
            new float[]{0,.18f,.44f,.75f,1},Shader.TileMode.CLAMP);
    }
    private static int alpha(float f){return Math.max(0,Math.min(255,Math.round(255*f)));}
    private static float ease(float x){return x<=0?0:x>=1?1:x*x*(3-2*x);}
    private static float beat(float t,float peak,float attack,float decay){
        return ease(1-Math.abs(t-peak)/(t<peak?attack:decay));
    }
    private void bloom(Canvas c,float x,float y,float r,int tint,float power){
        if(power<.005f)return;
        r=Math.min(r,Math.min(Math.min(x-1,835-x),Math.min(y-1,469-y)));
        if(r<1)return;
        brush.setShader(tint==COOL?cool:tint==ICE?ice:tint==GOLD?gold:warm);
        brush.setAlpha(alpha(power));
        int save=c.save();c.translate(x,y);c.scale(r,r);
        c.drawRect(-1,-1,1,1,brush);
        c.restoreToCount(save);brush.setShader(null);
    }
    private void spark(Canvas c,float x,float y,float amount,float radius,int tint){
        if(amount<.01f)return;
        bloom(c,x,y,radius*1.6f,tint,.57f*amount);
        float size=radius*(float)Math.sqrt(amount);
        int save=c.save();c.translate(x,y);c.rotate((.06f-.24f*amount)*57.296f);c.scale(size,size);
        brush.setColor(0xfffffef8);brush.setAlpha(alpha(amount));
        c.drawPath(star,brush);c.restoreToCount(save);
    }
    private void lamp(Canvas c,float[] a,float power){
        if(a==null||power<.007f)return;
        if(key.equals("king")){
            // The painted race numbers catch a glint. They are not lamps.
            spark(c,a[0]-.5f*a[2],a[1]-.6f*a[3],power,20,(int)a[6]);return;
        }
        bloom(c,a[0],a[1],a[5],(int)a[6],power);
        int save=c.save();c.translate(a[0],a[1]);c.rotate(a[4]*57.296f);c.scale(a[2],a[3]);
        brush.setShader(lens);brush.setAlpha(alpha(power));
        c.drawRect(-1.14f,-1.14f,1.14f,1.14f,brush);brush.setShader(null);
        c.restoreToCount(save);
    }

    private static float point(float[] path,float u,int axis){
        int n=path.length/2-1;
        float pos=Math.min(1,Math.max(0,u))*n;
        int segment=Math.min(n-1,(int)pos),i=segment*2+axis;
        return path[i]+(path[i+2]-path[i])*(pos-segment);
    }
    private void sweep(Canvas c,float t,float[] path,float amount,int tint,float width){
        if(t<=0||t>=1)return;
        float power=amount*ease(t/.21f)*ease((1-t)/.24f);
        bloom(c,point(path,t,0),point(path,t,1),width*8,tint,power);
        brush.setColor(0xffffffff);brush.setStrokeWidth(width);
        for(int i=0;i<9;i++){
            float x=t-i*.035f,s=1-i/9f;
            if(x<=0)break;
            brush.setAlpha(alpha(power*s*s));
            c.drawLine(point(path,x,0),point(path,x,1),point(path,x-.04f,0),point(path,x-.04f,1),brush);
        }
    }

    void draw(Canvas c,Bitmap poster,int mood,float time){
        float t=time+time*(1-time)*(pose[3]+(mood==3?.08f*(1-2*time):0));
        int mark=c.save();
        c.rotate(57.296f*pose[2]*pitch(mood,t),pose[0],pose[1]);
        brush.setAlpha(255);
        c.drawBitmap(poster,null,AREA,brush);
        eyes.draw(c,poster,mood,t);
        accents(c,mood,t);
        c.restoreToCount(mark);
    }

    private void signature(Canvas c,float t){
        switch(key){
          case "wagon":
            sweep(c,(t-.11f)/.43f,trace,1,COOL,5);
            sweep(c,(t-.29f)/.5f,trace2,1,COOL,5);
            spark(c,429,229,beat(t,.76f,.13f,.18f),23,COOL);
            break;
          case "flash":
            sweep(c,(t-.08f)/.35f,trace,1,GOLD,6);
            sweep(c,(t-.35f)/.39f,trace2,1,GOLD,6);
            bloom(c,514,90,52,GOLD,beat(t,.68f,.18f,.22f)*.83f);
            spark(c,521,90,beat(t,.68f,.11f,.19f),17,GOLD);
            break;
          case "pearl":
            sweep(c,(t-.13f)/.5f,trace,.85f,COOL,3.4f);
            spark(c,190,286,beat(t,.51f,.14f,.25f),30,COOL);
            spark(c,219,306,beat(t,.66f,.14f,.18f),18,WARM);
            break;
          case "storm":
            sweep(c,(t-.12f)/.63f,trace,1,ICE,5.2f);
            sweep(c,(t-.25f)/.6f,trace2,.91f,ICE,4);
            spark(c,394,232,beat(t,.545f,.11f,.18f),19,ICE);
            break;
          case "king":
            sweep(c,(t-.06f)/.44f,trace,.87f,COOL,3);
            spark(c,294,38,beat(t,.48f,.13f,.18f),19,COOL);
            spark(c,505,318,beat(t,.60f,.12f,.21f),23,WARM);
            spark(c,689,311,beat(t,.73f,.10f,.19f),17,WARM);
            break;
          case "tow":
            lamp(c,near,.45f*beat(t,.23f,.12f,.13f)+beat(t,.56f,.23f,.33f));
            spark(c,183,194,beat(t,.56f,.17f,.24f),27,GOLD);
            spark(c,675,143,beat(t,.78f,.07f,.13f),14,WARM);
            break;
          case "coast":
            lamp(c,far,.7f*beat(t,.37f,.26f,.26f));
            lamp(c,near,.86f*beat(t,.56f,.29f,.33f));
            sweep(c,(t-.28f)/.5f,trace,.87f,ICE,3);
            spark(c,389,257,beat(t,.61f,.14f,.2f),26,ICE);
            break;
        }
    }

    private void accents(Canvas c,int mood,float t){
        switch(mood){
          case 0:
            spark(c,pose[4],pose[5],beat(t,.50f,.15f,.25f),26,key.equals("storm")?ICE:WARM);
            lamp(c,near,.27f*beat(t,.64f,.21f,.24f));
            break;
          case 1:
            if(indicator!=null)lamp(c,indicator,.87f*beat(t,.32f,.13f,.15f)+.7f*beat(t,.62f,.14f,.18f));
            else if(key.equals("king"))spark(c,222,271,beat(t,.45f,.13f,.22f),22,COOL);
            else lamp(c,near,.61f*beat(t,.32f,.12f,.13f)+.38f*beat(t,.59f,.11f,.15f));
            spark(c,pose[6],pose[7],beat(t,.68f,.09f,.17f),17,key.equals("tow")?WARM:COOL);
            break;
          case 2: {
            float lift=.55f*beat(t,.27f,.19f,.21f)+.93f*beat(t,.62f,.24f,.3f);
            lamp(c,near,lift);
            lamp(c,far,lift*.92f);
            if(key.equals("tow"))spark(c,300,296,beat(t,.63f,.13f,.16f),18,WARM);
            if(key.equals("king"))spark(c,202,269,beat(t,.49f,.08f,.15f),17,WARM);
            break;
          }
          case 3:
            lamp(c,far==null?near:far,.87f*beat(t,.27f,.14f,.19f));
            lamp(c,near,.97f*beat(t,.63f,.15f,.20f));
            if(!key.equals("king"))spark(c,near[0],near[1],beat(t,.68f,.10f,.16f),16,(int)near[6]);
            break;
          case 4:signature(c,t);break;
        }
    }

    private float pitch(int mood,float t){
        switch(mood){
          case 0:return .0058f*beat(t,.40f,.31f,.34f)-.0022f*beat(t,.76f,.21f,.20f);
          case 1:return -.0035f*beat(t,.19f,.13f,.15f)+.0068f*beat(t,.48f,.17f,.27f)-.0017f*beat(t,.76f,.13f,.14f);
          case 2:return .004f*beat(t,.12f,.10f,.13f)-.008f*beat(t,.29f,.15f,.19f)+.005f*beat(t,.45f,.14f,.17f)-.009f*beat(t,.63f,.17f,.20f)+.002f*beat(t,.83f,.13f,.12f);
          case 3:return .006f*beat(t,.27f,.18f,.17f)-.006f*beat(t,.61f,.17f,.19f)+.0019f*beat(t,.81f,.13f,.14f);
        }
        switch(key){
          case "wagon":return .004f*beat(t,.35f,.24f,.29f)-.003f*beat(t,.68f,.24f,.23f);
          case "flash":return .005f*beat(t,.24f,.18f,.18f)-.004f*beat(t,.57f,.26f,.28f);
          case "pearl":return -.004f*beat(t,.55f,.36f,.29f);
          case "storm":return .006f*beat(t,.48f,.30f,.34f);
          case "king":return -.006f*beat(t,.37f,.21f,.22f)+.003f*beat(t,.73f,.23f,.21f);
          case "tow":return .007f*beat(t,.20f,.14f,.13f)-.008f*beat(t,.44f,.18f,.21f)+.006f*beat(t,.64f,.16f,.18f)-.002f*beat(t,.81f,.11f,.12f);
          case "coast":return .004f*beat(t,.37f,.23f,.26f)-.005f*beat(t,.63f,.23f,.30f);
        }
        return 0;
    }
}
