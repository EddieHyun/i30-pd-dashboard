package com.veloster.vehicle;

import android.graphics.Canvas;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;

/** HUD (PhonePage.HUD, owner 2026-12-11, v2): read off the windscreen, so pure black around bright ink, the speed big on
 *  every phone shape both ways (its digits over a third of the short side tall), a warning only with a warning (냉각수 hot:
 *  the picture differs from the same moment without it), the speed red over the car's 속도 차임, the turn signal green.
 *  Both pages (PhonePage.HUD 주행, HUD_CRUISE 크루징). -Dsd.out=<dir> keeps the pictures. */
public final class HudPageTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}

    /** scene 0 cruising (left signal on, 2 °C outside), 1 near the shift point with the coolant hot, 2 over the 속도 차임;
     *  hot false: scene 1 without the hot coolant. */
    static BufferedImage draw(int kind,int scene,boolean hot,int w,int h){
        Map<String,Double> v=new HashMap<String,Double>();String[] L=Telemetry.LABELS;
        v.put(L[0],scene==1?5900.0:2300.0);v.put(L[7],scene==2?128.0:scene==1?87.0:62.0);v.put(L[8],scene==1?3.0:5.0);v.put(L[Telemetry.GEAR_SELECTOR],5.0);
        v.put(L[2],scene==1&&hot?112.0:90.0);v.put(L[Telemetry.OIL_ECU],96.0);v.put(L[Telemetry.BAT_VOLTAGE],14.1);v.put(L[Telemetry.FUEL_LEVEL],60.0);
        v.put(L[Telemetry.BOOST],scene==1?1.2:0.1);v.put(L[14],scene==0?2.0:12.0);v.put(L[Telemetry.RANGE],420.0);
        if(scene==0)v.put(L[Telemetry.TURN_LEFT],1.0);
        RemoteState rs=new RemoteState();rs.apply(v,"PETROL","DCT",10000);
        PhonePage.overKmh=scene==2?110:scene==0?110:0;
        BufferedImage img=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        PhonePage.draw(new Canvas(img.createGraphics()),kind,w,h,CarEngine.state.samples,rs.model,CarEngine.state.profile,10400);   // 10400: the blinks (800, 160 ms) on
        return img;
    }

    public static void main(String[] a)throws Exception{
        String out=System.getProperty("sd.out");if(out!=null)new File(out).mkdirs();
        int n=0;
        for(int style=0;style<2;style++){int kind=style==0?PhonePage.HUD:PhonePage.HUD_CRUISE;
        for(int scene=0;scene<3;scene++)
            for(float[] s:PhoneCardsRenderTest.SHAPES)for(int turn=0;turn<2;turn++){
                int w=(int)(turn==0?s[0]:s[1]),h=(int)(turn==0?s[1]:s[0]);   // the whole screen: no status bar in HUD 모드
                BufferedImage img=draw(kind,scene,true,w,h);n++;
                String what="style "+style+" scene "+scene+" "+w+"x"+h;
                check((img.getRGB(2,h/2)&0xffffff)==0&&(img.getRGB(w-3,h/2)&0xffffff)==0,what+": black at the sides");
                int[] box=bright(img,w,h);   // the brightest ink: the speed's digits (and the gear)
                if(scene!=2)check(box[3]-box[1]>Math.min(w,h)/3,what+": big digits, "+(box[3]-box[1])+" px tall");
                if(scene==1)check(differ(img,draw(kind,1,false,w,h)),what+": the warning shows");
                if(scene==2)check(red(img,w,h),what+": the speed red over the chime");
                if(scene==0)check(green(img,w,h),what+": the left signal");
                if(out!=null&&s==PhoneCardsRenderTest.SHAPES[0])ImageIO.write(img,"png",new File(out,"hud_"+"AB".charAt(style)+scene+"_"+(turn==0?"port":"land")+".png"));}}
        PhonePage.overKmh=0;
        System.out.println("PASS HudPageTest: "+n+" pictures");
    }
    /** The bounding box (l, t, r, b) of near-white pixels. */
    static int[] bright(BufferedImage img,int w,int h){
        int l=w,t=h,r=-1,b=-1;
        for(int y=0;y<h;y+=2)for(int x=0;x<w;x+=2){int c=img.getRGB(x,y);if((c>>16&255)>200&&(c>>8&255)>200&&(c&255)>200){l=Math.min(l,x);t=Math.min(t,y);r=Math.max(r,x);b=Math.max(b,y);}}
        return new int[]{l,t,r,b};
    }
    static boolean differ(BufferedImage a,BufferedImage b){
        int n=0;for(int y=0;y<a.getHeight();y+=2)for(int x=0;x<a.getWidth();x+=2)if(a.getRGB(x,y)!=b.getRGB(x,y))n++;
        return n>200;
    }
    static boolean red(BufferedImage img,int w,int h){
        int n=0;for(int y=h/4;y<h*3/4;y+=2)for(int x=0;x<w;x+=2){int c=img.getRGB(x,y);if((c>>16&255)>180&&(c>>8&255)<120&&(c&255)<120)n++;}
        return n>200;
    }
    static boolean green(BufferedImage img,int w,int h){
        int n=0;for(int y=0;y<h;y+=2)for(int x=0;x<w/2;x+=2){int c=img.getRGB(x,y);if((c>>8&255)>150&&(c>>16&255)<120&&(c&255)<160)n++;}
        return n>100;
    }
}
