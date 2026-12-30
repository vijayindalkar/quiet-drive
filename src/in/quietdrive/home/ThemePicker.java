package in.quietdrive.home;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.Executor;
import static in.quietdrive.home.Dashboard.*;

/** Gallery thumbnails live only while this screen is open. */
final class ThemePicker extends ScrollView {
    interface Pick { void select(Palette theme); }
    ThemePicker(HomeActivity host,int columns,Executor worker,Pick pick){
        super(host);
        setFillViewport(true);
        LinearLayout stack=new LinearLayout(host);
        stack.setOrientation(LinearLayout.VERTICAL);
        addView(stack,-1,-2);
        int gap=host.px(4);
        for(int i=0;i<THEMES.length;i+=columns){
            LinearLayout row=new LinearLayout(host);
            for(int j=i;j<i+columns&&j<THEMES.length;j++){
                Palette theme=THEMES[j].mode(host.palette.light);
                Tile tile=new Tile(host,theme,worker);
                tile.setOnClickListener(v->pick.select(theme));
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);
                lp.setMargins(gap,gap,gap,gap);row.addView(tile,lp);
            }
            // Fit three rows below the header on a landscape stereo. Keep larger
            // scrolling tiles on a portrait display.
            stack.addView(row,new LinearLayout.LayoutParams(-1,host.px(columns==4?116:144),1));
        }
    }

    private static final class Tile extends View {
        private final Palette theme;
        private final Executor worker;
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        private final RectF dst=new RectF();
        private final Path stripe=new Path();
        private Bitmap preview;
        private volatile boolean visible;

        Tile(HomeActivity host,Palette theme,Executor worker){
            super(host);
            this.theme=theme;this.worker=worker;
            setContentDescription(theme.name);setSelected(host.palette.key.equals(theme.key));setFocusable(true);
            paint.setTypeface(host.body);paint.setStrokeCap(Paint.Cap.ROUND);
            StateListDrawable states=new StateListDrawable();
            GradientDrawable focus=background(host,theme.accent2,3);
            states.addState(new int[]{android.R.attr.state_pressed},focus);
            states.addState(new int[]{android.R.attr.state_focused},focus);
            states.addState(new int[]{},background(host,isSelected()?theme.accent:theme.line,isSelected()?2:1));
            setBackground(states);
        }
        @Override public CharSequence getAccessibilityClassName(){return Button.class.getName();}
        private GradientDrawable background(HomeActivity host,int stroke,int width){
            int top=mix(theme.panel,theme.accent,.16f);
            GradientDrawable fill=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{top,theme.base});
            fill.setStroke(Math.max(1,host.px(width)),stroke);
            fill.setCornerRadius(host.px(16));
            return fill;
        }
        @Override protected void onAttachedToWindow(){
            super.onAttachedToWindow();
            visible=true;
            worker.execute(()->{
                if(!visible)return;
                try(InputStream in=getContext().getAssets().open(theme.still())){
                    BitmapFactory.Options options=new BitmapFactory.Options();
                    options.inScaled=false;options.inSampleSize=2;
                    Bitmap small=BitmapFactory.decodeStream(in,null,options);
                    if(small!=null&&visible)post(()->{if(visible){preview=small;invalidate();}});
                }catch(IOException|RuntimeException|OutOfMemoryError ignored){
                    // A theme stays selectable by name and colours without its thumbnail.
                }
            });
        }
        @Override protected void onDetachedFromWindow(){
            visible=false;preview=null;
            super.onDetachedFromWindow();
        }
        @Override protected void onDraw(Canvas c){
            float w=getWidth(),h=getHeight(),u=Math.min(h/140,w/192);
            if(u<=0)return;
            if(preview!=null){
                float scale=Math.min((w-28*u)/preview.getWidth(),(h-38*u)/preview.getHeight());
                float x=preview.getWidth()*scale/2,y=preview.getHeight()*scale/2;
                float middle=(h-29*u)/2;
                dst.set(w/2-x,middle-y,w/2+x,middle+y);
                c.drawBitmap(preview,null,dst,paint);
            }
            paint.setColor(theme.ink);paint.setTextSize(17*u);
            c.drawText(theme.name,46*u,h-14*u,paint);
            for(int i=0;i<2;i++){
                paint.setColor(i==0?theme.accent:theme.accent2);
                float x=(15+10*i)*u,y=h-14*u;
                stripe.rewind();stripe.moveTo(x,y);stripe.rLineTo(7*u,-14*u);
                stripe.rLineTo(7*u,0);stripe.rLineTo(-7*u,14*u);stripe.close();
                c.drawPath(stripe,paint);
            }
            if(isSelected()){
                float x=w-20*u,y=20*u;
                paint.setColor(theme.accent);c.drawCircle(x,y,10*u,paint);
                paint.setColor(theme.play);paint.setStrokeWidth(2.3f*u);
                c.drawLine(x-4*u,y,x-u,y+3*u,paint);
                c.drawLine(x-u,y+3*u,x+4*u,y-3*u,paint);
            }
        }
    }
}
