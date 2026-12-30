package in.quietdrive.home;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.LinearGradient;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;
import android.graphics.RectF;

/** One change of the car layer. The selected theme and media controls are already live. */
final class ThemePass {
    static final int EXIT=760, ARRIVE=1240, WIPE=480;
    private static final RectF POSTER=new RectF(0,0,836,470);
    private final Side from,to;
    final int exitMs,duration;
    private final Path cut=new Path(),checks=new Path();
    private final Paint stripe=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint feather=new Paint();

    private static final class Side {
        final Dashboard.Palette palette;
        final Bitmap poster;
        final int direction;
        final KaChow.Entry wheels;
        Side(Dashboard.Palette palette,Bitmap poster){
            this.palette=palette;
            this.poster=poster;
            direction=KaChow.Entry.direction(palette.key);
            wheels=KaChow.Entry.forPoster(palette.key,poster);
        }
    }

    static ThemePass create(Dashboard.Palette before,Bitmap prior,Dashboard.Palette chosen,Bitmap poster){
        if(poster==null)return null;
        boolean change=before!=null&&prior!=null&&!before.key.equals(chosen.key);
        if(!change&&KaChow.Entry.direction(chosen.key)==0)return null;
        try{
            Side from=change?new Side(before,prior):null;
            Side to=new Side(chosen,poster);
            if(!change&&to.wheels==null)return null;
            return new ThemePass(from,to);
        }catch(OutOfMemoryError | RuntimeException unavailable){
            // The already-decoded destination is still a valid Home screen.
            return null;
        }
    }

    private ThemePass(Side from,Side to){
        this.from=from;this.to=to;
        feather.setShader(new LinearGradient(0,0,1,0,new int[]{0,0x22000000,0xdb000000,0xff000000},
            new float[]{0,.24f,.76f,1},Shader.TileMode.CLAMP));
        feather.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        exitMs=from==null?0:from.wheels!=null?EXIT:WIPE;
        duration=exitMs+(from==null?KaChow.Entry.MS:to.wheels!=null?ARRIVE:WIPE);
        if(to.wheels==null||(from!=null&&from.wheels==null)){
            for(int i=0;i<3;i++)for(int j=0;j<22;j++)
                if(((i+j)&1)==0)checks.addRect(i*18,j*18,(i+1)*18,(j+1)*18,Path.Direction.CW);
        }
    }

    // Draw only inside the car's lane. The left boundary on landscape displays
    // keeps the song title, progress bar and speed readout visible throughout.
    void draw(Canvas c,Paint vehicle,Dashboard layout,long elapsed){
        if(layout.stageW<=0)return;
        boolean leaving=elapsed<exitMs;
        Side side=leaving?from:to;
        float t=leaving?elapsed/(float)exitMs:(elapsed-exitMs)/(float)(duration-exitMs);
        t=Math.max(0,Math.min(t,1));
        float width=layout.stageW;
        float x=layout.carX(side.palette),y=layout.carY(side.palette);
        float left=layout.portrait?0:layout.w*.3515625f;
        float right=layout.w;
        int save=c.save();
        try{
            c.clipRect(left,0,right,layout.h);
            // Only composite while crossing the title-side edge. Limit the
            // temporary surface to the visible portion of the moving car.
            boolean useRight=leaving?side.direction>0:side.direction<0;
            float softness=leaving?t/.32f:(.84f-t)/.38f;
            boolean fade=side.wheels!=null&&!useRight&&!layout.portrait&&softness>0;
            float top=y-width*.30f,bottom=y+width*.30f;
            if(fade)c.saveLayer(left,top,Math.min(right,x+width*.52f),bottom,null);
            int poster=c.save();
            c.translate(x-width*.5f,y-width*235/836);
            c.scale(width/836,width/836);
            vehicle.setAlpha(255);
            if(side.wheels==null){
                c.clipRect(0,0,836,470);
                wipe(c,vehicle,side,t,leaving);
            }else{
                float distance=((useRight?right-x:x-left)+width*.5f+4)*836/width;
                if(leaving)side.wheels.exit(c,vehicle,distance,t);
                else side.wheels.draw(c,vehicle,distance,t);
            }
            c.restoreToCount(poster);
            if(fade){
                c.translate(left,0);
                c.scale(Math.max(1,width*.18f*Math.min(1,softness)),1);
                c.drawRect(0,top,1,bottom,feather);
            }
        }finally{c.restoreToCount(save);}
    }

    // Stationary portraits are revealed by a moving diagonal finish line.
    private void wipe(Canvas c,Paint vehicle,Side side,float phase,boolean leaving){
        float t=phase*phase*(3-2*phase);
        float edge=1000-1110*t, bottom=edge-110;
        int mark=c.save();
        cut.reset();
        float end=leaving?0:836;
        cut.moveTo(end,0);cut.lineTo(edge,0);cut.lineTo(bottom,470);cut.lineTo(end,470);cut.close();
        c.clipPath(cut);
        c.drawBitmap(side.poster,null,POSTER,vehicle);
        c.restoreToCount(mark);
        mark=c.save();
        c.translate(edge-36,37);c.skew(-110f/470,0);
        stripe.setColor(side.palette.accent);
        c.drawRect(-6,0,60,396,stripe);
        stripe.setColor(0xff22242d);
        c.drawRect(0,0,54,396,stripe);
        stripe.setColor(0xfffdfaf0);
        c.drawPath(checks,stripe);
        c.restoreToCount(mark);
    }
}
