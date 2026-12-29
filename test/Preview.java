package in.quietdrive.home;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;
import static in.quietdrive.home.Dashboard.*;

/** Desktop rendering of the same vector layout, fonts and animation used on Android. */
public final class Preview implements Dashboard.Ink {
    private final Font serif,sans;
    private Graphics2D g;
    private final Palette palette;
    private final BufferedImage scene;
    private BufferedImage eye;
    private Preview(Palette palette) throws Exception {
        this.palette=palette;
        scene=ImageIO.read(new File("build/preview/"+palette.key+".png"));
        serif=Font.createFont(Font.TRUETYPE_FONT,new File("assets/Newsreader.ttf"));
        sans=Font.createFont(Font.TRUETYPE_FONT,new File("assets/Manrope.ttf"));
    }
    private void draw(Shape s,int color,float line){
        g.setColor(new Color(color,true));
        if(line==0)g.fill(s);
        else{
            g.setStroke(new BasicStroke(line,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            g.draw(s);
        }
    }
    public void box(int fill,int edge,float line,float x,float y,float w,float h,float r){
        Shape rect=new RoundRectangle2D.Float(x,y,w,h,r*2,r*2);
        if(fill!=0)draw(rect,fill,0);
        if(edge!=0)draw(rect,edge,line);
    }
    public void path(int color,float line,boolean close,float... xy){
        Path2D.Float path=new Path2D.Float();
        path.moveTo(xy[0],xy[1]);
        for(int i=2;i<xy.length;i+=2)path.lineTo(xy[i],xy[i+1]);
        if(close)path.closePath();
        draw(path,color,line);
    }
    public void strand(int color,float line,float[] xy){
        Path2D.Float path=new Path2D.Float();
        path.moveTo(xy[0],xy[1]);
        for(int i=2;i<xy.length;i+=6)path.curveTo(xy[i],xy[i+1],xy[i+2],xy[i+3],xy[i+4],xy[i+5]);
        draw(path,color,line);
    }
    public void text(String value,boolean display,float x,float y,float size,int color){
        g.setFont((display?serif:sans).deriveFont(size));
        g.setColor(new Color(color,true));
        g.drawString(value,x,y);
    }
    public void fit(String title,float x,float y,float size,float maxWidth,int color) {
        g.setFont(sans.deriveFont(size));
        String str=title;
        while(!str.isEmpty()&&g.getFontMetrics().stringWidth(str)>maxWidth) str=str.substring(0,str.length()-1);
        text(str,false,x,y,size,color);
    }
    public void glow(int rgb,float x,float y,float rx,float ry){
        AffineTransform old=g.getTransform();
        g.translate(x,y);g.scale(rx,ry);
        g.setPaint(new RadialGradientPaint(0,0,1,new float[]{0,1},new Color[]{new Color(rgb,true),new Color(rgb&0xffffff,true)}));
        g.fill(new Ellipse2D.Float(-1,-1,2,2));g.setTransform(old);
    }
    public void title(String value,float x,float y,float size,float max,int color) {
        Shape clip=g.getClip();g.clip(new Rectangle2D.Float(x,y-size*1.25f,max,size*1.75f));
        text(value,false,x,y,size,color);g.setClip(clip);
    }
    public void car(float x,float y,float width,float amount) {
        AffineTransform old=g.getTransform();
        g.translate(x-width*.5f,y-width*(235f/836f));
        g.scale(width/836,width/836);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(scene,0,0,null);
        if(eye!=null)g.drawImage(eye,palette.x,palette.y,null);
        g.setTransform(old);
    }
    private void render(int w,int h,boolean transport,float progress,String name)throws IOException {
        Dashboard screen=new Dashboard(w,h,transport,palette);
        boolean movie=name==null;
        if(movie)name="";
        BufferedImage image=new BufferedImage(w,h,BufferedImage.TYPE_3BYTE_BGR);
        g=image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL,RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(palette.base));g.fillRect(0,0,w,h);
        screen.section=(name.contains("-Bluetooth")||name.contains("/Bluetooth-"))?BLUETOOTH:(name.contains("-Player")||name.contains("/Player-"))?PLAYER:HOME_TAB;
        screen.showCar=!(name.contains("-Ribbon")||name.contains("/Ribbon-"));
        screen.stageOnly=name.contains("/plate-");
        if(name.contains("/demo-")){
            screen.hasSession=true;screen.playing=true;
            screen.song="Night Drive";screen.secondary="Mira Sen";
            screen.elapsed=78500;screen.duration=217000;
        }
        if(name.contains("/speed-")) {
            screen.showSpeed=true;screen.speed=0;
            screen.song="Long title for a clip test";
            screen.secondary="Another artist";screen.elapsed=34100;screen.duration=244000;
        }
        if(screen.section==HOME_TAB) {
            eye=null;
            int ms=Math.round(progress*DURATION);
            if(screen.showCar&&ms>=950&&ms<950+palette.step*20) {
                String nameEye=String.format(java.util.Locale.ROOT,"build/preview/%s-%03d.png",palette.key,palette.frame((ms-950)/palette.step));
                eye=ImageIO.read(new File(nameEye));
            }
            screen.wave(this,progress);
        }
        Color base=new Color(palette.base),dim=new Color(palette.alpha(149),true),clear=new Color(palette.alpha(0),true);
        g.setPaint(new LinearGradientPaint(0,0,w,0,new float[]{0,.055f,.24f,.76f,.945f,1},
            new Color[]{base,dim,clear,clear,dim,base}));
        if(!screen.showCar)g.fillRect(0,0,w,h);
        for(int i=0;i<NAMES.length;i++){
            if(screen.section!=HOME_TAB&&!inHeader(i))continue;
            Dashboard.Box b=screen.boxes[i];
            if(b==null)continue;
            AffineTransform save=g.getTransform();
            g.translate(b.x,b.y);
            g.scale(screen.scale(i),screen.scale(i));
            screen.button(this,i,false,false);
            g.setTransform(save);
        }
        g.dispose();
        if(movie)System.out.write(((DataBufferByte)image.getRaster().getDataBuffer()).getData());
        else ImageIO.write(image,"png",new File(name));
    }
    private static void check(int w,int h,boolean transport){
        Dashboard screen=new Dashboard(w,h,transport,NIGHT);
        assert screen.amp>0;
        for(int i=0;i<NAMES.length;i++){
            Box a=screen.boxes[i];
            if(!transport&&(i==PREV||i==PLAY||i==NEXT)){assert a==null; continue;}
            assert a!=null&&a.w>0&&a.h>0&&a.x>=0&&a.y>=0&&a.x+a.w<=w&&a.y+a.h<=h:NAMES[i]+" "+w+"x"+h;
            for(int j=0;j<i;j++){
                Box b=screen.boxes[j];
                assert b==null||a.x>=b.x+b.w||b.x>=a.x+a.w||a.y>=b.y+b.h||b.y>=a.y+a.h:
                    NAMES[i]+" / "+NAMES[j]+" "+w+"x"+h;
            }
        }
    }
    public static void main(String[] args)throws Exception {
        ImageIO.setUseCache(false);
        if(args.length>0&&args[0].equals("--movie")) {
            Palette theme=DAY;
            for(Palette t:THEMES)if(t.key.equals(args[1]))theme=t;
            Preview p=new Preview(theme);
            for(int frame=0;frame<100;frame++)
                p.render(1280,720,true,40f*frame/DURATION,null);
            System.out.flush();
            return;
        }
        for(int width=320;width<=2400;width+=10)for(int height=240;height<=1440;height+=10){
            check(width,height,true);check(width,height,false);
        }
        assert Shortcuts.score(BLUETOOTH,"Bluetooth")>Shortcuts.score(BLUETOOTH,"BT Music");
        assert Shortcuts.score(EQUALIZER,"EQ")>Shortcuts.score(EQUALIZER,"DSP");
        assert Shortcuts.score(BLUETOOTH,"Bluetooth Settings")==0;
        assert Shortcuts.score(EQUALIZER,"TWCore")==0;
        System.out.println("50,578 layout variants and shortcut checks passed");
        try(java.io.PrintWriter meta=new java.io.PrintWriter("build/preview/themes.json","UTF-8")){
            meta.println("[");
            for(int index=0;index<=THEMES.length;index++){
                Palette t=index==THEMES.length?DAY:THEMES[index];
                String id=t.light?"day":t.key;
                if(index>0)meta.println(",");
                meta.printf("{\"key\":\"%s\",\"id\":\"%s\",\"name\":\"%s\",\"rect\":[%d,%d,%d,%d],\"step\":%d,\"mirror\":%s,",
                    t.key,id,t.name,t.x,t.y,t.pw,t.ph,t.step,t.mirror);
                meta.printf("\"base\":\"#%06x\",\"accent\":\"#%06x\",\"accent2\":\"#%06x\",\"panel\":\"#%06x\",\"line\":\"#%06x\",\"tab\":\"#%06x\",\"edge\":\"#%06x\",\"play\":\"#%06x\"}",
                    t.base&0xffffff,t.accent&0xffffff,t.accent2&0xffffff,t.panel&0xffffff,t.line&0xffffff,t.tab&0xffffff,t.tabLine&0xffffff,t.play&0xffffff);
                Preview p=new Preview(t);
                String suffix="-"+id+".png";
                p.render(1280,720,true,1,"build/preview/plate"+suffix);
                p.render(1280,720,true,1,"build/preview/demo"+suffix);
                p.render(1280,720,true,1,"build/preview/speed"+suffix);
                for(String kind:new String[]{"Bluetooth","Player","Ribbon"})
                    p.render(1280,720,true,1,"build/preview/"+kind+suffix);
                if(t==NIGHT||t==DAY) {
                    String main=t.light?"-Light":"";
                    p.render(1280,720,true,1,"dist/QuietDrive"+main+".png");
                    p.render(800,432,true,1,"build/preview/small"+main+".png");
                    p.render(1024,552,false,1,"build/preview/minimal"+main+".png");
                    p.render(540,960,true,1,"build/preview/tall"+main+".png");
                    for(String kind:new String[]{"Bluetooth","Player","Ribbon"})
                        p.render(1280,720,true,1,"dist/QuietDrive-"+kind+main+".png");
                }
                if(!t.light)for(int i=0;i<20;i++)p.render(1280,720,true,
                    (950f+t.step*(i+.5f))/DURATION,String.format(java.util.Locale.ROOT,"build/preview/demo-%s-%03d.png",id,i));
            }
            meta.println("]");
        }
    }
}
