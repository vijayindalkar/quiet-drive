package in.quietdrive.home;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;

/** Windshield overlays in the poster's 836 x 470 coordinates. The caller draws the car first. */
final class CarEyes {
    private static final float[] STOPS={0,.51f,1};
    private final String key;
    private final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Path glass=new Path(),edge=new Path(),fill=new Path();
    private final RectF frame;
    private Path opening;
    private Eye left,right;
    private Shader lid;
    private int lead,bias,ink;
    private float step,slope,line,ox,oy;

    CarEyes(String key){
        this.key=key;
        brush.setStrokeCap(Paint.Cap.ROUND);
        brush.setStrokeJoin(Paint.Join.ROUND);
        switch(key==null?"":key){
            case "wagon":
                glass.moveTo(236,146);
                glass.cubicTo(253,127,301,132,360,151);
                glass.cubicTo(395,124,444,107,487,116);
                glass.lineTo(466,186);
                glass.quadTo(420,177,357,185);
                glass.quadTo(297,176,215,186);
                glass.close();
                opening=new Path();
                opening.moveTo(235,151);
                opening.cubicTo(260,132,300,140,360,156);
                opening.cubicTo(394,131,445,115,486,123);
                opening.lineTo(466,186);
                opening.quadTo(420,177,357,185);
                opening.quadTo(297,176,215,186);
                opening.close();
                left=new Eye(326,156,29.3f,24.4f,-0.68f,
                    new float[]{234,150,257,130,307,138,360,154},
                    new float[]{213,187,252,183,309,179,357,186},
                    new float[]{222,174,258,151,310,147,358,170},
                    0xffece9ed,0xffebe7ed,0xfff2ecf0);
                right=new Eye(422.5f,151.3f,33.9f,27.8f,-0.68f,
                    new float[]{360,154,397,129,442,111,486,120},
                    new float[]{357,186,396,179,441,180,467,186},
                    new float[]{358,170,395,141,436,140,473,163},
                    0xffefe9eb,0xffeceaed,0xffd9dce5);
                configure(1,-1,8,0,3,0xff142233,0xffdedee6,0xfffaf9fa,0xffa5b0bf);
                break;
            case "flash":
            case "pearl":
                glass.moveTo(313,143);
                glass.quadTo(336,130,376,142);
                glass.lineTo(375,148);
                glass.cubicTo(404,138,462,132,499,150);
                glass.lineTo(492,182);
                glass.quadTo(491,188,483,188);
                glass.lineTo(471,186);
                glass.lineTo(469,179);
                glass.lineTo(462,178);
                glass.lineTo(459,186);
                glass.quadTo(415,176,376,183);
                glass.lineTo(335,189);
                glass.lineTo(273,190);
                glass.close();
                left=new Eye(326.7f,168.8f,24.2f,11.7f,-0.67f,
                    new float[]{310,146,328,136,356,137,374,145},
                    new float[]{273,191,302,190,331,190,353,187},
                    new float[]{289,177,310,160,343,152,362,167},
                    0xffadb3c5,0xffb4bac9,0xffc1c3d0);
                right=new Eye(397.3f,164.5f,25.5f,13.5f,-0.5f,
                    new float[]{373,151,415,138,462,138,501,153},
                    new float[]{353,187,396,180,449,180,491,192},
                    new float[]{362,167,400,154,452,146,497,172},
                    0xffc1c6d3,0xffc4c6d0,0xffc8c9ce);
                if("pearl".equals(key)){
                    ox=18;oy=50;
                    configure(0,-1,7,-0.06f,2,0xff3c4152,0xffb5bac5,0xffd3d6de,0xffafb5bf);
                }else configure(1,1,8.6f,-0.06f,2,0xff531d2c,0xffb52232,0xffdf3031,0xff912135);
                break;
            case "storm":
                glass.moveTo(256,124);
                glass.quadTo(312,119,360,124);
                glass.quadTo(421,120,505,124);
                glass.lineTo(525,143);
                glass.lineTo(346,145);
                glass.cubicTo(322,147,320,130,255,144);
                glass.close();
                opening=new Path();
                opening.moveTo(256,125);
                opening.quadTo(312,121,360,125);
                opening.quadTo(421,122,505,125);
                opening.lineTo(525,143);
                opening.lineTo(346,145);
                opening.cubicTo(322,147,320,130,255,144);
                opening.close();
                left=new Eye(320.5f,131,22.6f,12.6f,0.17f,
                    new float[]{256,124,293,120,332,121,360,124},
                    new float[]{254,145,310,131,311,147,362,145},
                    new float[]{255,137,282,129,329,126,361,136},
                    gradient(0,122,0,140,0xffded6d0,0xfffaf5f2,0xfff9f5f3));
                right=new Eye(398,131,22.3f,12.4f,0.19f,
                    new float[]{360,124,414,121,471,121,505,124},
                    new float[]{362,145,414,145,469,143,525,144},
                    new float[]{361,136,401,127,477,128,517,137},
                    gradient(0,122,0,140,0xffded6d0,0xfffaf5f2,0xfff9f5f3));
                configure(0,1,12,0,1.7f,0xff0d0d14,0xff191921,0xff34333c,0xff24232d);
                break;
            case "king":
                glass.moveTo(292,194);
                glass.quadTo(307,181,369,187);
                glass.lineTo(374,191);
                glass.quadTo(473,182,511,198);
                glass.lineTo(525,217);
                glass.quadTo(464,215,386,219);
                glass.quadTo(338,217,292,221);
                glass.close();
                opening=new Path();
                opening.moveTo(292,198);
                opening.quadTo(306,185,370,192);
                opening.lineTo(374,196);
                opening.quadTo(473,187,513,201);
                opening.lineTo(525,217);
                opening.quadTo(464,215,386,219);
                opening.quadTo(338,217,292,221);
                opening.close();
                left=new Eye(317.5f,203.9f,18.7f,13.4f,0.35f,
                    new float[]{291,198,304,186,337,186,372,192},
                    new float[]{291,221,315,219,344,217,374,220},
                    new float[]{291,207,318,199,347,197,373,208},
                    0xffc2d5e3,0xffcfdef1,0xffdaecf1);
                right=new Eye(404.3f,202.8f,18.4f,14.2f,0.26f,
                    new float[]{372,194,425,190,480,188,514,200},
                    new float[]{374,220,421,217,456,215,527,217},
                    new float[]{373,208,411,198,465,197,523,210},
                    0xffe4f3fb,0xfff4fcff,0xfffcffff);
                configure(1,1,6.2f,0,2,0xff14486a,0xff2ab4e0,0xff58cdf0,0xff148db6);
                break;
            case "tow":
                glass.moveTo(334,77);
                glass.quadTo(341,53,425,68);
                glass.lineTo(426,78);
                glass.quadTo(467,79,485,119);
                glass.lineTo(478,165);
                glass.quadTo(448,155,388,165);
                glass.quadTo(334,143,309,143);
                glass.close();
                left=new Eye(366.6f,145.4f,16.2f,16.4f,0.21f,
                    new float[]{331,84,343,58,392,62,425,70},
                    new float[]{308,143,337,145,361,155,389,165},
                    new float[]{313,136,335,119,377,123,396,141},
                    0xfffffbd9,0xfffffcdc,0xfffffde0);
                right=new Eye(421.5f,149.7f,16.8f,16,0.48f,
                    new float[]{424,80,453,82,472,93,485,124},
                    new float[]{389,165,423,159,454,157,479,166},
                    new float[]{396,141,425,126,456,129,482,146},
                    0xfffffdeb,0xffffffef,0xfffffff8);
                configure(0,-1,9,0.08f,2.4f,0xff543225,0xffb56c45,0xffd08a5a,0xff8f462d);
                break;
            case "coast":
                glass.moveTo(260,102);
                glass.cubicTo(299,61,361,74,416,101);
                glass.cubicTo(472,85,537,105,587,141);
                glass.lineTo(603,179);
                glass.quadTo(549,169,418,162);
                glass.lineTo(256,157);
                glass.close();
                left=new Eye(348.2f,134,30.3f,21,0.26f,
                    new float[]{257,107,299,76,359,83,416,107},
                    new float[]{255,157,314,158,368,160,416,162},
                    new float[]{256,135,298,111,356,113,416,143},
                    0xffe9fcfa,0xffe8fcfd,0xfff3ffff);
                right=new Eye(461.2f,143.7f,30.6f,21,0.23f,
                    new float[]{416,107,472,100,542,107,591,149},
                    new float[]{416,162,471,164,546,169,604,180},
                    new float[]{416,143,470,120,524,124,598,167},
                    0xfffbffff,0xfffdffff,0xffffffff);
                configure(0,-1,11,0.06f,3,0xff293a54,0xff91adcd,0xffb4d4f4,0xff7293be);
                break;
            default:break;
        }
        frame=new RectF(-ox,-oy,836-ox,470-oy);
    }

    private void configure(int lead,int bias,float step,float slope,float line,
                           int ink,int top,int mid,int bottom){
        this.lead=lead;this.bias=bias;this.step=step;
        this.slope=slope;this.line=line;this.ink=ink;
        lid=gradient(0,Math.min(left.upper[3],right.upper[5]),
            0,Math.max(left.lower[7],right.lower[7])+5,top,mid,bottom);
    }

    private static Shader gradient(float x,float y,float endX,float endY,int a,int b,int c){
        return new LinearGradient(x,y,endX,endY,new int[]{a,b,c},STOPS,Shader.TileMode.CLAMP);
    }

    private static final class Eye {
        final Path cover,iris;
        final Shader white;
        final float[] upper,lower,closed,arc=new float[8];

        Eye(float x,float y,float rx,float ry,float angle,float[] upper,float[] lower,
            float[] closed,int a,int b,int c){
            this(x,y,rx,ry,angle,upper,lower,closed,gradient(x-rx,y,x+rx,y,a,b,c));
        }

        Eye(float x,float y,float rx,float ry,float angle,float[] upper,float[] lower,
            float[] closed,Shader white){
            this.upper=upper;this.lower=lower;this.closed=closed;this.white=white;
            cover=ellipse(x,y,rx+3.7f,ry+2.6f,angle);
            iris=ellipse(x,y,rx+.5f,ry+.2f,angle);
        }

        // Cache the rotated ellipses so both the glass gradient and the iris stay in poster space.
        private static Path ellipse(float x,float y,float a,float b,float angle){
            float cos=(float)Math.cos(angle),sin=(float)Math.sin(angle);
            float ux=a*cos,uy=a*sin,vx=-b*sin,vy=b*cos,k=.55228475f;
            Path path=new Path();
            path.moveTo(x+ux,y+uy);
            path.cubicTo(x+ux+k*vx,y+uy+k*vy,x+vx+k*ux,y+vy+k*uy,x+vx,y+vy);
            path.cubicTo(x+vx-k*ux,y+vy-k*uy,x-ux+k*vx,y-uy+k*vy,x-ux,y-uy);
            path.cubicTo(x-ux-k*vx,y-uy-k*vy,x-vx-k*ux,y-vy-k*uy,x-vx,y-vy);
            path.cubicTo(x-vx+k*ux,y-vy+k*uy,x+ux-k*vx,y+uy-k*vy,x+ux,y+uy);
            path.close();
            return path;
        }

        float[] edge(boolean top,float amount){
            float[] start=top?upper:lower;
            for(int i=0;i<8;i++)arc[i]=start[i]+(closed[i]-start[i])*amount;
            return arc;
        }
    }

    private static int alpha(float x){
        return Math.round(255*Math.min(1,x));
    }

    private void iris(Canvas c,Bitmap poster,Eye eye,float dx,float dy){
        float distance=Math.abs(dx)+Math.abs(dy);
        if(distance<.02f)return;
        brush.setStyle(Paint.Style.FILL);
        brush.setShader(eye.white);
        brush.setAlpha(alpha(distance*1.4f));
        c.drawPath(eye.cover,brush);
        brush.setShader(null);
        brush.setAlpha(alpha(distance*3));
        int mark=c.save();
        c.translate(dx,dy);
        c.clipPath(eye.iris);
        c.drawBitmap(poster,null,frame,brush);
        c.restoreToCount(mark);
    }

    private void lids(Canvas c,boolean upper,float l,float r){
        float amount=Math.max(l,r);
        if(amount<.002f)return;
        float[] a=left.edge(upper,l),b=right.edge(upper,r);
        // Both arcs meet at the closing eye. Smooth the other side into the bridge.
        float cx=l>r?a[6]:b[0],cy=l>r?a[7]:b[1];
        float d=.8f*Math.abs(l-r);
        if(l>r)b[2]+=(cx-b[2])*d;
        else a[4]+=(cx-a[4])*d;
        edge.reset();
        edge.moveTo(a[0],a[1]);
        edge.cubicTo(a[2],a[3],a[4],a[5],cx,cy);
        edge.cubicTo(b[2],b[3],b[4],b[5],b[6],b[7]);
        fill.reset();
        fill.addPath(edge);
        float y=upper?0:290;
        fill.lineTo(650,y);fill.lineTo(175,y);fill.close();
        int opacity=alpha(amount*8);
        brush.setStyle(Paint.Style.FILL);
        brush.setShader(lid);
        brush.setAlpha(opacity);
        c.drawPath(fill,brush);
        brush.setShader(null);
        brush.setStyle(Paint.Style.STROKE);
        brush.setColor(ink);
        brush.setAlpha(opacity);
        brush.setStrokeWidth(line*(upper?.91f:.48f)+amount*.55f);
        c.drawPath(edge,brush);
    }

    private static float ease(float x){
        return x<=0?0:x>=1?1:x*x*(3-2*x);
    }

    private static float beat(float t,float a,float b,float d,float e){
        return ease((t-a)/(b-a))*ease((e-t)/(e-d));
    }

    void draw(Canvas c,Bitmap poster,int mood,float t){
        if(left==null||poster==null||!(t>0&&t<1))return;
        float up=0,down=0,otherUp=0,otherDown=0,gaze=0;
        switch(mood){
            case 0:
                gaze=bias*beat(t,.03f,.20f,.52f,.82f)*.75f;
                up=down=beat(t,.28f,.415f,.55f,.755f);
                otherUp=.11f*beat(t,.22f,.40f,.49f,.76f);
                otherDown=("tow".equals(key)?.045f:.16f)*beat(t,.24f,.44f,.50f,.75f);
                break;
            case 1:
                gaze=bias*(beat(t,.04f,.18f,.26f,.40f)*.61f-beat(t,.26f,.40f,.73f,.89f));
                up=.65f*beat(t,.24f,.45f,.63f,.83f);
                otherUp=.28f*beat(t,.25f,.43f,.61f,.80f);
                down=otherDown=.24f*beat(t,.31f,.46f,.54f,.72f);
                break;
            case 2:
                float h=beat(t,.07f,.215f,.29f,.46f)*.92f+beat(t,.43f,.582f,.655f,.85f);
                down=otherDown=h*("tow".equals(key)?.22f:.47f);
                break;
            case 3:
                up=down=beat(t,.10f,.231f,.286f,.435f);
                otherUp=otherDown=beat(t,.477f,.594f,.65f,.816f);
                gaze=bias*(up-otherUp)*.45f;
                break;
            case 4:
                gaze=bias*(beat(t,.065f,.254f,.33f,.50f)-beat(t,.34f,.515f,.67f,.89f));
                if("wagon".equals(key)||"coast".equals(key)){
                    otherUp=otherDown=beat(t,.42f,.56f,.63f,.78f);
                }else if("flash".equals(key)||"king".equals(key)){
                    up=otherUp=down=otherDown=beat(t,.31f,.423f,.46f,.57f);
                }else if("tow".equals(key)){
                    down=otherDown=beat(t,.23f,.43f,.65f,.82f)*.22f;
                }else if("pearl".equals(key)){
                    up=otherUp=.54f*beat(t,.31f,.48f,.60f,.76f);
                }
                break;
            default:return;
        }
        if(gaze==0&&up==0&&down==0&&otherUp==0&&otherDown==0)return;
        int mark=c.save();
        if(ox!=0||oy!=0)c.translate(ox,oy);
        c.clipPath(glass);
        if(gaze!=0){
            int inner=c.save();
            if(opening!=null)c.clipPath(opening);
            float dx=step*gaze,dy=dx*slope;
            iris(c,poster,left,dx,dy);
            iris(c,poster,right,dx,dy);
            c.restoreToCount(inner);
        }
        lids(c,false,lead==0?down:otherDown,lead==0?otherDown:down);
        lids(c,true,lead==0?up:otherUp,lead==0?otherUp:up);
        c.restoreToCount(mark);
    }
}
