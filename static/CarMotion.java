package in.quietdrive.home;

import android.graphics.Bitmap;
import android.graphics.Canvas;

/** Build-time substitute for the animated painter in the still edition. */
final class CarMotion {
    static final boolean ENABLED=false;
    CarMotion(Dashboard.Palette theme){}
    void draw(Canvas canvas,Bitmap image,int mood,float phase){}
}
