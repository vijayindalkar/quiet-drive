package in.quietdrive.home;

import android.animation.ValueAnimator;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.InputStream;
import java.io.IOException;
import android.text.TextUtils;
import android.text.TextPaint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.Build;
import android.os.SystemClock;
import android.graphics.RadialGradient;
import android.provider.Settings;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.widget.Button;

final class DashboardView extends ViewGroup {
    interface Action { void click(int id,boolean held); }
    private final boolean motion,transport;
    private final Action listener;
    private final int section;
    private final View panel;
    private final Runnable after;
    private boolean automatic=true;
    private int frame=-1;
    private Playback.Snapshot music;
    private boolean suspended,hasSpeed;
    private int kmh=-1;
    private String speedLabel="";
    private long musicAt,scrollAt;
    private final Runnable refresh=this::invalidate;
    private final int expressionInterval;
    private final View carTarget;
    private final Runnable repeat=()->playExpression(false);
    private void showMotion(){playExpression(true);}
    private boolean canExpress(){
        return motion&&sceneAvailable&&frames.theme.hasGesture()&&!presenting()
            &&isAttachedToWindow()&&isShown()&&animatable();
    }
    private void playExpression(boolean entrance){
        removeCallbacks(repeat);
        if(!canExpress())return;
        if(entrance)frames.start();
        else frames.startNow();
        // The first gesture waits for the dashboard. Taps and repeats start now.
        postDelayed(repeat,expressionInterval+(entrance?DriveFrames.DELAY_MS:0));
    }
    private final class CarTarget extends View {
        CarTarget(Context context){
            super(context);
            setContentDescription("Next expression for "+palette.name);
            setFocusable(true);
            setOnClickListener(v->{
                if(!canExpress()||!hasWindowFocus()||getWindowVisibility()!=VISIBLE)return;
                cancelAutomatic();
                playExpression(false);
            });
        }
        @Override public CharSequence getAccessibilityClassName(){return Button.class.getName();}
        @Override public boolean onTouchEvent(MotionEvent event){
            if(event.getActionMasked()==MotionEvent.ACTION_DOWN){
                if(!canExpress()||layout==null||layout.stageW<=0)return false;
                // Look up just the touched pixel in the already decoded poster.
                float u=(getLeft()+event.getX()-layout.stageX)/layout.stageW+.5f;
                float v=(getTop()+event.getY()-layout.stageY)/(layout.stageW*470/836)+.5f;
                Bitmap poster=frames.still;
                if(u<0||v<0||u>=1||v>=1||
                        (poster.getPixel((int)(u*poster.getWidth()),(int)(v*poster.getHeight()))>>>24)<48)
                    return false;
            }
            return super.onTouchEvent(event);
        }
    }
    private boolean animatable(){
        return !suspended&&(!hasSpeed||kmh==0)&&allowAnimation();
    }
    void speed(boolean enabled,int value,String status){
        if(enabled==hasSpeed&&value==kmh&&status.equals(speedLabel))return;
        boolean blocked=hasSpeed&&kmh!=0;
        hasSpeed=enabled;kmh=value;speedLabel=status;
        if(hasSpeed&&kmh!=0){
            clearRace();clearEntry();
            removeCallbacks(repeat);
            if(frames!=null)frames.stop();
            if(intro!=null){intro.removeAllListeners();intro.cancel();intro=null;progress=1;}
        }else if(blocked&&shown&&!suspended){
            scrollAt=SystemClock.uptimeMillis();showMotion();
        }
        sync();invalidate();
    }
    void resume(){
        if(!suspended)return;
        suspended=false;scrollAt=SystemClock.uptimeMillis();
        if(shown)showMotion();
        invalidate();
    }
    private final Runnable switchTab=this::finishOpening;
    private void finishOpening(){
        if(automatic&&after!=null&&isAttachedToWindow())after.run();
    }
    void cancelAutomatic(){automatic=false;removeCallbacks(switchTab);}
    void track(Playback.Snapshot current) {
        musicAt=SystemClock.uptimeMillis();
        if(music==null||!music.title.equals(current.title))scrollAt=musicAt;
        music=current;sync();
        if(keys[Dashboard.PLAY]!=null)keys[Dashboard.PLAY].invalidate();
        invalidate();
    }
    private void sync(){
        if(layout==null)return;
        layout.showSpeed=hasSpeed;layout.speed=kmh;layout.speedStatus=speedLabel;
        if(music==null)return;
        layout.hasSession=music.active&&(!music.linked||music.known);
        layout.playing=music.playing;
        layout.song=music.title;
        layout.secondary=music.artist.isEmpty()?music.album:music.artist;
        if(music.factory&&layout.secondary.isEmpty())layout.secondary="Factory controls";
        layout.duration=music.duration;layout.elapsed=music.position;
    }
    private final Drawing drawing;
    private final Dashboard.Palette palette;
    private final DriveFrames frames;
    private final boolean sceneAvailable;
    private final Paint edge=new Paint();
    private Dashboard layout;
    private float progress=1;
    private ValueAnimator intro;
    private boolean shown;
    private final View[] keys=new View[Dashboard.NAMES.length];

    DashboardView(Context c,Dashboard.Palette palette,boolean motion,boolean transport,Action listener,
                  int section,View panel,boolean car,Runnable after) {
        super(c);
        this.section=section;this.panel=panel;this.after=CarMotion.ENABLED?after:null;
        this.transport=transport;
        this.motion=CarMotion.ENABLED&&motion;
        this.listener=listener;
        this.palette=palette;
        frames=car&&section==Dashboard.HOME_TAB?new DriveFrames(c,palette,this::invalidate):null;
        sceneAvailable=frames!=null&&frames.still!=null;
        expressionInterval=c.getSharedPreferences("quiet",Context.MODE_PRIVATE).getBoolean("quickExpressions",false)
                ?Dashboard.QUICK_INTERVAL:Dashboard.INTERVAL;
        carTarget=this.motion&&sceneAvailable&&palette.hasGesture()?new CarTarget(c):null;
        if(carTarget!=null)addView(carTarget,new LayoutParams(1,1));
        drawing=new Drawing(c,frames);
        if(section==Dashboard.HOME_TAB)drawing.loadScenery(c,palette);
        setWillNotDraw(false);
        setBackgroundColor(palette.base);
        for(int i=0;i<keys.length;i++){
            if(panel!=null&&!Dashboard.inHeader(i))continue;
            if(i==Dashboard.WIFI&&!c.getSharedPreferences("quiet",Context.MODE_PRIVATE).getBoolean("wifiShortcut",true))continue;
            if(!transport && (i==Dashboard.PREV||i==Dashboard.NEXT||i==Dashboard.PLAY))continue;
            keys[i]=new Key(c,i);
            if(i==section)keys[i].setSelected(true);
            addView(keys[i],new LayoutParams(1,1));
        }
        if(panel!=null)addView(panel,new LayoutParams(-1,-1));
    }
    @Override protected void onMeasure(int width,int height) {
        int w=MeasureSpec.getSize(width),h=MeasureSpec.getSize(height);
        setMeasuredDimension(w,h);
        if(w<1||h<1)return;
        if(layout==null||w!=layout.w||h!=layout.h) {
            layout=new Dashboard(w,h,transport,palette);
            layout.section=section;layout.showCar=sceneAvailable;
            sync();
            if(!sceneAvailable&&panel==null)edge.setShader(new LinearGradient(0,0,w,0,
                new int[]{palette.base,palette.alpha(149),palette.alpha(0),palette.alpha(0),palette.alpha(149),palette.base},
                new float[]{0,.055f,.24f,.76f,.945f,1},Shader.TileMode.CLAMP));
        }
        for(int i=0;i<keys.length;i++) if(keys[i]!=null) {
            Dashboard.Box b=layout.boxes[i];
            keys[i].measure(MeasureSpec.makeMeasureSpec(b.w,MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(b.h,MeasureSpec.EXACTLY));
        }
        if(carTarget!=null){
            int left=Math.round(Math.max(layout.stageX-layout.stageW/2,layout.portrait?0:w*.3515625f));
            int top=Math.round(Math.max(layout.stageY-layout.stageW*235/836,
                    layout.headerHeight+(layout.portrait?128*layout.u:0)));
            int right=Math.round(layout.stageX+layout.stageW/2);
            int bottom=Math.min(Math.round(layout.stageY+layout.stageW*235/836),
                    layout.boxes[transport?Dashboard.PLAY:Dashboard.APPS].y);
            carTarget.measure(MeasureSpec.makeMeasureSpec(Math.max(0,right-left),MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(Math.max(0,bottom-top),MeasureSpec.EXACTLY));
            carLeft=left;carTop=top;
        }
        if(panel!=null)panel.measure(MeasureSpec.makeMeasureSpec(w,MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(Math.max(0,h-layout.headerHeight),MeasureSpec.EXACTLY));
    }
    private int carLeft,carTop;
    @Override protected void onLayout(boolean change,int l,int t,int r,int b) {
        if(layout==null)return;
        for(int i=0;i<keys.length;i++) if(keys[i]!=null) {
            Dashboard.Box k=layout.boxes[i];
            keys[i].layout(k.x,k.y,k.x+k.w,k.y+k.h);
        }
        if(carTarget!=null)carTarget.layout(carLeft,carTop,carLeft+carTarget.getMeasuredWidth(),
                carTop+carTarget.getMeasuredHeight());
        if(panel!=null)panel.layout(0,layout.headerHeight,r-l,b-t);
        if(CarMotion.ENABLED&&!shown) {
            shown=true;
            if(automatic&&after!=null&&allowAnimation())postDelayed(switchTab,Dashboard.DURATION);
            if(panel==null&&motion&&animatable())begin();
        }
    }
    private boolean allowAnimation() {
        if(Build.VERSION.SDK_INT>=26)return ValueAnimator.areAnimatorsEnabled();
        return Settings.Global.getFloat(getContext().getContentResolver(),
            Settings.Global.ANIMATOR_DURATION_SCALE,1f)>0;
    }
    private void begin() {
        if(!CarMotion.ENABLED)return;
        if(sceneAvailable){showMotion();return;}
        progress=0;
        intro=ValueAnimator.ofFloat(0f,1f);
        intro.setDuration(Dashboard.DURATION);
        intro.setInterpolator(new LinearInterpolator());
        intro.addUpdateListener(v->{
            float f=v.getAnimatedFraction();
            int slot=(int)(24*Dashboard.DURATION*f/1000);
            if(slot!=frame||f==1){
                progress=f;frame=slot;
                invalidate();
                keys[Dashboard.PLAYER].invalidate();
            }
        });
        intro.addListener(new AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(Animator a){
                progress=1;intro=null;invalidate();

            }
        });
        intro.start();
    }
    // Clock starts on first draw, after the new view has a measured car lane.
    private long entryStart=-1;
    boolean presenting(){return race!=null||drawing.entry!=null;}
    void rollFrom(Dashboard.Palette before,Bitmap prior){
        if(!sceneAvailable||!motion||!animatable()||presenting())return;
        drawing.entry=ThemePass.create(before,prior,frames.theme,frames.still);
        if(drawing.entry==null)return;
        removeCallbacks(repeat);
        frames.stop();
        entryStart=-1;
        invalidate();
    }
    private void clearEntry(){
        drawing.entry=null;
        entryStart=-1;
    }
    boolean stopEntry(){
        if(drawing.entry==null)return false;
        clearEntry();
        showMotion();
        invalidate();
        return true;
    }
    // A single tap owns one short local overlay. No audio focus or media keys.
    private KaChow race;
    private SoundPool raceSound;
    private int loadedCue;
    private long raceStarted;
    private boolean raceMoves;
    private static final int RACE_MS=KaChow.DURATION_MS, STILL_MS=1800;
    private final Runnable advanceRace=()->{
        if(race==null)return;
        long elapsed=SystemClock.uptimeMillis()-raceStarted;
        int duration=raceMoves?RACE_MS:STILL_MS;
        if(elapsed>=duration||(raceMoves&&!animatable())){stopRace();return;}
        invalidate();
        scheduleRaceFrame(duration-elapsed);
    };
    private void scheduleRaceFrame(long left){
        postDelayed(advanceRace,raceMoves?Math.min(left,33):left);
    }
    boolean toggleRace(){
        if(stopRace())return true;
        if(hasSpeed&&kmh!=0)return false;
        if(suspended||section!=Dashboard.HOME_TAB||!isAttachedToWindow()||getWindowVisibility()!=VISIBLE)return true;
        cancelAutomatic();
        if(intro!=null){intro.cancel();intro=null;progress=1;}
        removeCallbacks(repeat);
        if(frames!=null)frames.stop();
        clearEntry();
        race=new KaChow(getContext());
        raceMoves=motion&&animatable();
        raceStarted=SystemClock.uptimeMillis();
        prepareRaceSound();
        scheduleRaceFrame(raceMoves?RACE_MS:STILL_MS);
        invalidate();
        return true;
    }
    // Only the lightning button reaches here. Never take focus, change inputs or send media keys.
    private boolean cueInTime(){
        return SystemClock.uptimeMillis()-raceStarted <=
                (raceMoves?KaChow.BADGE_MS+140:STILL_MS-RaceClip.MAX_MS);
    }
    private void prepareRaceSound(){
        Context c=getContext();
        if(!c.getSharedPreferences("quiet",Context.MODE_PRIVATE).getBoolean("raceSound",true))return;
        try{
            java.io.File clip=RaceClip.file(c);
            AudioManager audio=c.getSystemService(AudioManager.class);
            if(audio==null||audio.getMode()!=AudioManager.MODE_NORMAL)return;
            AudioAttributes attributes=new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
            raceSound=new SoundPool.Builder().setMaxStreams(1).setAudioAttributes(attributes).build();
            raceSound.setOnLoadCompleteListener((pool,id,status)->{
                if(pool!=raceSound)return;
                try{
                    if(status==0&&cueInTime()&&audio.getMode()==AudioManager.MODE_NORMAL){
                        loadedCue=id;
                        invalidate();
                        return;
                    }
                }catch(RuntimeException ignored){}
                releaseRaceSound();
            });
            int sample=clip.isFile()?raceSound.load(clip.getAbsolutePath(),1):raceSound.load(c,R.raw.ka_chow,1);
            if(sample==0)releaseRaceSound();
        }catch(RuntimeException ignored){releaseRaceSound();}
    }
    // Consume once on a rendered badge frame. A slow load must never play over a later screen.
    private void playBadgeCue(){
        int id=loadedCue;
        if(id==0)return;
        loadedCue=0;
        try{
            AudioManager audio=getContext().getSystemService(AudioManager.class);
            if(cueInTime()&&getWindowVisibility()==VISIBLE&&audio!=null
                    &&audio.getMode()==AudioManager.MODE_NORMAL
                    &&raceSound.play(id,.7f,.7f,1,0,1f)!=0)return;
        }catch(RuntimeException ignored){}
        releaseRaceSound();
    }
    private void releaseRaceSound(){
        loadedCue=0;
        SoundPool pool=raceSound;
        raceSound=null;
        if(pool!=null)pool.release();
    }
    private void clearRace(){
        if(race==null)return;
        removeCallbacks(advanceRace);
        releaseRaceSound();
        race=null;
        invalidate();
    }
    boolean stopRace(){
        if(race==null)return false;
        clearRace();
        if(sceneAvailable&&motion&&animatable()&&frames.theme.hasGesture())
            postDelayed(repeat,expressionInterval);
        return true;
    }
    void settle() {
        clearRace();clearEntry();
        suspended=true;
        removeCallbacks(repeat);
        removeCallbacks(refresh);
        cancelAutomatic();
        if(frames!=null){frames.stop();invalidate();}
        if(intro!=null) {
            intro.cancel();intro=null;
            progress=1;invalidate();
        }
    }
    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if(visibility!=VISIBLE){clearRace();clearEntry();}
        if(!shown||suspended)return;
        if(visibility!=VISIBLE) {
            removeCallbacks(repeat);removeCallbacks(refresh);
            if(frames!=null)frames.stop();
        }else showMotion();
    }
    @Override protected void onDetachedFromWindow() {
        settle();
        super.onDetachedFromWindow();
    }
    @Override protected void onDraw(Canvas c) {
        if(layout==null)return;
        if(panel!=null)return;
        removeCallbacks(refresh);
        long now=SystemClock.uptimeMillis();
        boolean ticking=!suspended&&sceneAvailable&&music!=null&&music.playing&&music.position>=0&&music.duration>0;
        if(ticking)layout.elapsed=Math.min(music.duration,music.position+now-musicAt);
        drawing.c=c;
        drawing.scroll=motion&&animatable()?now-scrollAt:-1;
        drawing.next=Long.MAX_VALUE;
        if(drawing.entry!=null){
            if(entryStart<0)entryStart=now;
            long elapsed=now-entryStart;
            if(elapsed>=drawing.entry.duration||!animatable())stopEntry();
            else{
                drawing.entryElapsed=elapsed;
                drawing.lane=layout;
            }
        }
        drawing.glows=0;
        layout.stageOnly=race!=null;
        layout.wave(drawing,progress);
        // A long song title may have scheduled a later marquee refresh.
        if(drawing.entry!=null)drawing.next=Math.min(drawing.next,Math.min(33,drawing.entry.duration-drawing.entryElapsed));
        if(!suspended&&getWindowVisibility()==VISIBLE){
            long delay=Math.min(ticking&&layout.elapsed<music.duration?1000L:Long.MAX_VALUE,drawing.next);
            if(delay<Long.MAX_VALUE)postDelayed(refresh,delay);
        }
        if(!layout.showCar&&layout.song.isEmpty()&&!hasSpeed)c.drawRect(0,0,getWidth(),getHeight(),edge);
        if(race!=null){
            int top=layout.headerHeight;
            int bottom=layout.boxes[transport?Dashboard.PLAY:Dashboard.APPS].y;
            if(bottom>top){
                int save=c.save();
                c.clipRect(0,top,getWidth(),bottom);
                c.translate(0,top);
                float phase=raceMoves?Math.min(1,(now-raceStarted)/(float)RACE_MS):.5f;
                if(race.draw(c,getWidth(),bottom-top,phase))playBadgeCue();
                c.restoreToCount(save);
            }
        }
        layout.dock(drawing);
        drawing.c=null;
    }
    private final class Key extends View {
        final int id;
        Key(Context c,int id){
            super(c);
            this.id=id;
            if(id==Dashboard.KA_CHOW)setSoundEffectsEnabled(false);
            setContentDescription(Dashboard.NAMES[id]);
            setFocusable(true);
            setOnClickListener(v->listener.click(id,false));
            if(id==Dashboard.BLUETOOTH||id==Dashboard.EQUALIZER||id==Dashboard.APPS) {
                setOnLongClickListener(v->{listener.click(id,true);return true;});
            }
        }
        @Override public CharSequence getAccessibilityClassName(){return Button.class.getName();}
        @Override protected void drawableStateChanged(){super.drawableStateChanged();invalidate();}
        @Override protected void onDraw(Canvas c) {
            if(layout==null)return;
            int mark=c.save();
            c.scale(layout.scale(id),layout.scale(id));
            drawing.c=c;
            layout.button(drawing,id,isPressed(),isFocused());
            drawing.c=null;
            c.restoreToCount(mark);
        }
    }
    static final class Drawing implements Dashboard.Ink {
        Canvas c;
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
        final RectF rect=new RectF();
        // Use exactly the same transform for the eye as for the 836 x 470 still.
        final CarMotion carMotion;
        ThemePass entry;
        Dashboard lane;
        long entryElapsed;
        int glows;
        long scroll=-1,next;
        final RadialGradient[] lights=new RadialGradient[4];
        final Path path=new Path();
        final Typeface serif,sans;
        final DriveFrames frames;
        final Paint vehicle=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        final TextPaint words=new TextPaint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
        Drawing(Context ctx,DriveFrames frames) {
            this.frames=frames;
            carMotion=CarMotion.ENABLED&&frames!=null&&frames.theme.hasGesture()?new CarMotion(frames.theme):null;
            serif=Typeface.SERIF;
            sans=font(ctx,"Manrope",Typeface.DEFAULT_BOLD);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
        }
        // A single small landscape belongs to this Home view. No per-theme cache.
        private Bitmap scenery;
        void loadScenery(Context ctx,Dashboard.Palette palette){
            try(InputStream in=ctx.getAssets().open("scenery/"+palette.scenery()+".webp")){
                BitmapFactory.Options opts=new BitmapFactory.Options();
                opts.inScaled=false;
                opts.inPreferredConfig=Bitmap.Config.RGB_565;
                scenery=BitmapFactory.decodeStream(in,null,opts);
            }catch(IOException|RuntimeException|OutOfMemoryError unavailable){
                // Keep the solid theme color if the optional scenery cannot decode.
            }
        }
        public void scenery(int alpha,float left,float top,float width,float height){
            if(scenery==null)return;
            rect.set(left,top,left+width,top+height);
            vehicle.setAlpha(alpha);
            c.drawBitmap(scenery,null,rect,vehicle);
        }
        public void glow(int color,float x,float y,float rx,float ry){
            int i=glows++;
            if(lights[i]==null)lights[i]=new RadialGradient(0,0,1,color,color&0xffffff,Shader.TileMode.CLAMP);
            int save=c.save();c.translate(x,y);c.scale(rx,ry);
            p.setStyle(Paint.Style.FILL);p.setColor(0xffffffff);p.setShader(lights[i]);
            c.drawCircle(0,0,1,p);p.setShader(null);c.restoreToCount(save);
        }
        public void title(String value,float x,float y,float size,float max,int color){
            words.setColor(color);words.setTextSize(size);words.setTypeface(sans);
            float overflow=words.measureText(value)-max;
            if(overflow<=0){c.drawText(value,x,y,words);return;}
            if(!CarMotion.ENABLED||scroll<0){fit(value,x,y,size,max,color);return;}
            long travel=Math.max(1500,(long)(1100*overflow/size));
            long period=travel*2+3300;
            long time=scroll%period;
            float q;
            if(time<1800){q=0;next=1800-time;}
            else if(time<1800+travel){q=(time-1800)/(float)travel;next=50;}
            else if(time<3300+travel){q=1;next=3300+travel-time;}
            else{q=(period-time)/(float)travel;next=50;}
            int mark=c.save();c.clipRect(x,y-1.25f*size,x+max,y+.45f*size);
            c.drawText(value,x-overflow*q,y,words);c.restoreToCount(mark);
        }
        public void fit(String label,float x,float y,float size,float width,int color){
            words.setColor(color);words.setTextSize(size);words.setTypeface(sans);
            c.drawText(TextUtils.ellipsize(label,words,width,TextUtils.TruncateAt.END).toString(),x,y,words);
        }
        public void car(float x,float y,float width,float amount){
            if(frames==null||frames.still==null)return;
            if(entry!=null){
                entry.draw(c,vehicle,lane,entryElapsed);
                return;
            }
            int mark=c.save();
            c.translate(x-width*.5f,y-width*(235f/836f));
            c.scale(width/836,width/836);
            rect.set(0,0,836,470);
            vehicle.setAlpha(255);
            float t=CarMotion.ENABLED&&carMotion!=null?frames.phase():-1;
            if(t>0)carMotion.draw(c,frames.still,frames.mood(),t);
            else c.drawBitmap(frames.still,null,rect,vehicle);
            c.restoreToCount(mark);
        }
        static Typeface font(Context c,String name,Typeface fallback) {
            try{return Typeface.createFromAsset(c.getAssets(),name+".ttf");}
            catch(RuntimeException e){return fallback;}
        }
        void paint(int color,float width){
            p.setStyle(width>0?Paint.Style.STROKE:Paint.Style.FILL);
            p.setColor(color);p.setStrokeWidth(width);
        }
        @Override public void box(int fill,int border,float line,float x,float y,float w,float h,float r){
            rect.set(x,y,x+w,y+h);
            if(fill!=0){paint(fill,0);c.drawRoundRect(rect,r,r,p);}
            if(border!=0){paint(border,line);c.drawRoundRect(rect,r,r,p);}
        }
        @Override public void text(String value,boolean display,float x,float y,float size,int color){
            paint(color,0);p.setTypeface(display?serif:sans);p.setTextSize(size);
            c.drawText(value,x,y,p);
        }
        @Override public void path(int color,float line,boolean close,float... xy){
            path.rewind();path.moveTo(xy[0],xy[1]);
            for(int i=2;i<xy.length;i+=2)path.lineTo(xy[i],xy[i+1]);
            if(close)path.close();
            paint(color,line);c.drawPath(path,p);
        }
        @Override public void strand(int color,float line,float[] xy){
            path.rewind();path.moveTo(xy[0],xy[1]);
            for(int i=2;i<xy.length;i+=6)path.cubicTo(xy[i],xy[i+1],xy[i+2],xy[i+3],xy[i+4],xy[i+5]);
            paint(color,line);c.drawPath(path,p);
        }
    }
}
