package in.quietdrive.home;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/** All geometry is registered to the 836 x 470 design space of the supplied cars. */
final class CarMotion {
    static final boolean ENABLED=true;
    private final Dashboard.Palette theme;
    private final MovingParts parts;
    private final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Path edge=new Path(),lid=new Path(),glass=new Path();
    private final RectF area=new RectF();
    private Shader glow,skin,white;
    private static final int[] LAMPS={730,301,751,299,769,298,1023,282,1044,280,1067,280,1091,279};

    CarMotion(Dashboard.Palette theme){
        this.theme=theme;
        String key=theme.key;
        parts=key.equals("coast")||key.equals("king")?new MovingParts():null;
        if(parts!=null)return;
        if(key.equals("wagon")){
            glass.moveTo(719,300);glass.cubicTo(793,249,889,213,985,225);
            glass.lineTo(941,368);glass.quadTo(832,355,720,370);glass.close();
            skin=new LinearGradient(0,223,0,369,new int[]{0xffd0cfda,0xfff6f4f6,0xff9ba5b1},
                new float[]{0,.56f,1},Shader.TileMode.CLAMP);
            glow=new RadialGradient(0,0,1,new int[]{0xffffffff,0xfffffef0,0x9faeefff,0x00aeefff},
                new float[]{0,.13f,.35f,1},Shader.TileMode.CLAMP);
        }else if(key.equals("pearl")){
            glass.moveTo(781,397);glass.cubicTo(867,377,937,367,1035,400);
            glass.cubicTo(1030,419,1027,456,1017,468);glass.quadTo(1014,476,990,474);
            glass.lineTo(975,471);glass.lineTo(975,457);glass.lineTo(958,454);glass.lineTo(956,475);
            glass.cubicTo(890,458,857,454,796,465);glass.lineTo(724,477);glass.close();
            skin=new LinearGradient(0,375,0,480,new int[]{0xffbdc0c8,0xffc7c9d3,0xffafb2c0},null,Shader.TileMode.CLAMP);
        }else if(key.equals("storm")){
            glass.moveTo(814,516);glass.quadTo(894,503,1006,511);glass.lineTo(1045,514);
            glass.quadTo(1235,506,1366,514);glass.lineTo(1406,554);glass.lineTo(1015,557);
            glass.lineTo(954,545);glass.quadTo(912,531,811,555);glass.close();
            white=new LinearGradient(0,508,0,557,new int[]{0xffbeb4ad,0xffefe7e3,0xfffff6f3},
                new float[]{0,.24f,1},Shader.TileMode.CLAMP);
        }else{
            int gold=key.equals("tow")?0xffffdea3:0xffffa220;
            glow=new RadialGradient(0,0,1,new int[]{0xffffffe0,0xffffe394,gold&0xffffff|0x89000000,gold&0xffffff},
                new float[]{0,.14f,.29f,1},Shader.TileMode.CLAMP);
        }
    }
    private static float ease(float x){
        x=Math.max(0,Math.min(1,x));return x*x*(3-2*x);
    }
    void draw(Canvas c,Bitmap image,float f){
        float t=theme.mirror?1-Math.abs(2*f-1):f;
        int mark=c.save();
        switch(theme.key){
            case "wagon":wagon(c,t);break;
            case "flash":
                for(int i=0;i<LAMPS.length;i+=2){
                    float pos=(t-.22f-(LAMPS[i]-730)/648f)/.16f;
                    light(c,LAMPS[i]*.5f-18,LAMPS[i+1]*.5f-50,29,(float)Math.exp(-pos*pos));
                }
                break;
            case "tow":light(c,185.7f,194.9f,86,ease(t*1.38f));break;
            case "storm":look(c,image,t);break;
            case "pearl":wink(c,ease(t/.30f)*ease((1-t)/.40f));break;
            default:if(parts!=null)parts.draw(c,image,theme.key,t);
        }
        c.restoreToCount(mark);
    }
    private void light(Canvas c,float x,float y,float radius,float amount){
        if(amount<.006f)return;
        int mark=c.save();c.translate(x,y);c.scale(radius,radius);
        brush.setShader(glow);brush.setAlpha((int)(255*amount));c.drawCircle(0,0,1,brush);
        c.restoreToCount(mark);
    }
    private void look(Canvas c,Bitmap image,float t){
        c.translate(-110,-106);c.scale(.45f,.45f);c.clipPath(glass);
        float x=-32*ease(t*5)+68*ease((t-.30f)*4)-36*ease((t-.75f)*4);
        if(Math.abs(x)<.5f)return;
        brush.setShader(white);
        c.drawRect(808,502,1408,561,brush);
        brush.setShader(null);
        c.translate(x,0);
        area.set(110/.45f,106/.45f,946/.45f,576/.45f);
        for(int i=0;i<2;i++){
            int mark=c.save();
            float cx=i==0?956:1129,cy=i==0?526:527;
            c.rotate(10,cx,cy);edge.rewind();
            edge.addOval(cx-50,cy-29,cx+50,cy+29,Path.Direction.CW);
            c.clipPath(edge);c.rotate(-10,cx,cy);
            c.drawBitmap(image,null,area,brush);c.restoreToCount(mark);
        }
    }
    private void wagon(Canvas c,float t){
        c.translate(22,11);c.scale(.47f,.47f);
        float p=ease((t-.05f)/.24f)*ease((.73f-t)/.26f);
        if(p>.005f){
            int mark=c.save();c.clipPath(glass);
            for(int i=0;i<2;i++){
                boolean upper=i==1;edge.rewind();
                if(upper){
                    edge.moveTo(720,304+24*p);
                    edge.cubicTo(793+10*p,253+21*p,889+2*p,217+50*p,985,230+82*p);
                }else{
                    edge.moveTo(720,374-46*p);
                    edge.cubicTo(803,362-88*p,891,362-95*p,985,373-61*p);
                }
                lid.set(edge);lid.lineTo(988,upper?140:375);lid.lineTo(720,upper?140:375);lid.close();
                brush.setStyle(Paint.Style.FILL);brush.setShader(skin);brush.setAlpha((int)(255*Math.min(1,p*6)));
                c.drawPath(lid,brush);
                brush.setShader(null);brush.setStyle(Paint.Style.STROKE);brush.setColor(0xff111e2e);
                brush.setStrokeWidth(6+3*p);brush.setAlpha((int)(255*Math.min(1,p*6)));c.drawPath(edge,brush);
            }
            c.restoreToCount(mark);
        }
        float a=(float)Math.sin(Math.PI*ease((t-.36f)/.63f));a*=a;
        brush.setStyle(Paint.Style.FILL);
        if(a<.001f)return;
        light(c,768,517,109,a);
        c.translate(768,517);c.scale(a,a);
        edge.rewind();edge.moveTo(-88,0);edge.quadTo(-5,-5,0,-59);edge.quadTo(4,-4,88,0);
        edge.quadTo(5,3,0,59);edge.quadTo(-4,4,-88,0);edge.close();
        brush.setShader(null);brush.setColor(0xffffffff);brush.setAlpha((int)(255*a));c.drawPath(edge,brush);
    }
    private void wink(Canvas c,float t){
        if(t<.01f)return;
        c.scale(.5f,.5f);c.clipPath(glass);
        float x=780-29*t,y=403+51*t,right=1034-12*t;
        for(int i=0;i<2;i++){
            boolean top=i==1;edge.rewind();edge.moveTo(x,top?y:486-32*t);
            if(top)edge.cubicTo(844-15*t,385+22*t,943-10*t,362+48*t,right,404+48*t);
            else edge.cubicTo(859-30*t,453-46*t,946-13*t,469-59*t,right,477-25*t);
            lid.set(edge);lid.lineTo(1056,top?341:509);lid.lineTo(top?813:710,top?335:509);
            if(top)lid.lineTo(780,399);
            lid.close();
            brush.setStyle(Paint.Style.FILL);brush.setColor(0xffffffff);brush.setShader(skin);
            brush.setAlpha((int)(255*Math.min(1,t*7)));c.drawPath(lid,brush);
            brush.setStyle(Paint.Style.STROKE);brush.setShader(null);brush.setColor(0xff393949);
            brush.setStrokeWidth(3.5f+t);c.drawPath(edge,brush);
        }
        c.drawLine(781,400,x,y,brush);
    }
}
