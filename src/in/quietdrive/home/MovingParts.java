package in.quietdrive.home;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;

/** Draw only the moving surfaces, reusing the already decoded theme bitmap. */
final class MovingParts {
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint image=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final RectF poster=new RectF();
    private final Path body=new Path(), part=new Path(), detail=new Path(), trim=new Path();
    private final Path rim=new Path(), seat=new Path(), glass=new Path();
    private final Matrix hinge=new Matrix();
    private final float[] matrix={1,0,0,0,1,0,0,0,1};
    private Shader shade, reflection;
    private String loaded;

    void draw(Canvas c,Bitmap still,String key,float t) {
        boolean king="king".equals(key);
        if(still==null||(!king&&!"coast".equals(key))||t<=0)return;
        if(!key.equals(loaded)){
            body.rewind(); part.rewind(); detail.rewind(); trim.rewind();
            rim.rewind(); seat.rewind(); glass.rewind();
            if(king)wheelPaths(); else doorPaths();
            loaded=key;
        }
        int save=c.save();
        try {
            if(king)steer(c,still,t); else open(c,still,t);
        } finally {
            c.restoreToCount(save);
        }
    }

    // Invert the poster pose to sample the original coordinates of both
    // surfaces even when the encoded poster has been downsampled.
    private void pose(float scale,float x,float y) {
        poster.set(-x/scale,-y/scale,(836-x)/scale,(470-y)/scale);
    }
    private static Shader light(float x,float y,float endX,float endY,int a,int b,int d,float stop){
        return new LinearGradient(x,y,endX,endY,new int[]{a,b,d},new float[]{0,stop,1},Shader.TileMode.CLAMP);
    }
    private void path(Canvas c,Path p,int color,float width) {
        ink.setColor(color);ink.setStrokeWidth(width);
        ink.setStyle(width>0?Paint.Style.STROKE:Paint.Style.FILL);
        c.drawPath(p,ink);
    }
    private void fill(Canvas c,Shader shader,int alpha,float x,float y,float r,float b){
        ink.setStyle(Paint.Style.FILL);ink.setShader(shader);ink.setAlpha(alpha);
        c.drawRect(x,y,r,b,ink);
        ink.setShader(null);
    }

    private void wheelPaths(){
        pose(.72f,-69,-48);
        // Only the lower contour of the sidewall intersects the wheel arch.
        body.moveTo(410,420);body.lineTo(674,420);body.lineTo(674,644);
        body.quadTo(650,674,614,675);body.lineTo(522,675);
        body.quadTo(491,662,464,611);body.lineTo(410,594);body.close();
        part.moveTo(456,504);part.cubicTo(457,467,474,443,498,443);
        part.cubicTo(533,443,557,469,562,512);part.cubicTo(569,568,574,631,602,637);
        part.lineTo(646,644);part.quadTo(639,662,610,675);part.lineTo(514,675);
        part.cubicTo(466,630,448,593,456,504);part.close();
        detail.moveTo(459,506);detail.quadTo(461,452,499,445);detail.quadTo(545,451,558,510);
        detail.cubicTo(565,560,572,631,599,640);detail.lineTo(640,648);detail.lineTo(611,673);
        detail.lineTo(526,673);detail.cubicTo(471,635,456,591,459,506);detail.close();
        trim.moveTo(479,448);trim.cubicTo(454,511,460,637,537,681);
        trim.moveTo(490,448);trim.cubicTo(460,516,469,632,546,680);
        rim.addOval(-65,-83,65,83,Path.Direction.CW);
        shade=light(451,0,504,0,0xff0f0c14,0xff30252a,0xff160f15,.38f);
        reflection=null;
    }
    private void steer(Canvas c,Bitmap still,float t){
        double yaw=.215*Math.sin(4*Math.PI*t)*Math.sin(Math.PI*t);
        if(Math.abs(yaw)<.009)return;
        float shift=(float)Math.sin(yaw);
        c.translate(-69,-48);c.scale(.72f,.72f);
        c.clipPath(body);c.clipPath(part);
        path(c,part,0xff170f13,0);
        fill(c,shade,255,451,456,521,652);
        path(c,trim,0xff161018,1.8f);
        c.translate(550+28*shift,556);
        c.skew(.09f,0);c.scale((float)Math.cos(yaw)-1.25f*shift,1);
        // The hidden half of the rim is symmetric. Never mirror the lettering.
        int save=c.save();
        c.clipPath(rim);c.scale(-1,1);wheelFace(c,still);
        c.restoreToCount(save);
        wheelFace(c,still);
    }
    private void wheelFace(Canvas c,Bitmap still){
        c.skew(-.09f,0);c.translate(-550,-556);
        c.clipPath(detail);c.drawBitmap(still,null,poster,image);
    }

    private void doorPaths(){
        pose(1.05f,-42,21);
        part.moveTo(168,121);part.quadTo(180,114,192,105);part.quadTo(232,25,269,24);
        part.quadTo(279,24,278,33);part.lineTo(267,129);part.lineTo(243,145);
        part.quadTo(237,151,237,298);part.lineTo(170,281);
        part.quadTo(152,216,148,168);part.quadTo(147,135,168,121);part.close();
        body.moveTo(245,153);body.quadTo(210,155,194,174);body.lineTo(191,182);
        body.quadTo(217,166,244,167);body.close();
        detail.moveTo(244,175);detail.quadTo(219,155,218,176);detail.quadTo(218,199,240,205);
        seat.moveTo(174,271);seat.lineTo(160,175);seat.quadTo(162,159,179,181);
        seat.lineTo(203,249);seat.lineTo(238,261);seat.lineTo(237,292);seat.close();
        trim.moveTo(184,266);trim.lineTo(229,279);
        glass.moveTo(196,99);glass.quadTo(236,28,267,28);glass.quadTo(277,27,275,37);
        glass.lineTo(263,108);glass.quadTo(229,91,196,99);glass.close();
        shade=light(159,27,194,291,0xff24354d,0xff101a29,0xff080c14,.55f);
        reflection=light(148,190,265,190,0xff284585,0xffe6f2ff,0xff6a9cde,.52f);
    }
    private void open(Canvas c,Bitmap still,float t){
        float phase=t*t*(3-2*t), angle=.59f*phase;
        if(angle<.01f)return;
        c.translate(-42,21);c.scale(1.05f,1.05f);
        int cabin=c.save();
        c.clipPath(part);fill(c,shade,255,135,13,295,318);
        path(c,body,0xff243044,0);path(c,detail,0xff121925,4);
        path(c,part,0xff314261,7);path(c,seat,0xff28374d,0);path(c,trim,0xff617796,2);
        c.restoreToCount(cabin);
        // Project the door, its mirror and the glass around the A-pillar.
        float depth=(float)Math.sin(angle),sx=(float)Math.cos(angle)+1.21f*depth;
        matrix[0]=sx;matrix[1]=.06f*(sx-1)+.035f*depth;matrix[2]=-71*depth;
        matrix[3]=-.18f*depth;matrix[4]=1+.035f*depth;matrix[5]=6*depth;
        hinge.setValues(matrix);
        c.translate(252,139);c.concat(hinge);c.translate(-252,-139);
        int edge=c.save();
        c.translate(9*depth,4*depth);path(c,part,0xff192538,0);path(c,part,0xff394865,1.2f);
        c.restoreToCount(edge);
        int panel=c.save();
        c.clipPath(part);c.drawBitmap(still,null,poster,image);
        fill(c,reflection,Math.round(46*phase),144,13,287,308);
        path(c,glass,Math.round(71*phase)<<24|0x1a3150,0);
        c.restoreToCount(panel);
        path(c,part,Math.round(179*phase)<<24|0x16273e,1.3f);
    }
}
