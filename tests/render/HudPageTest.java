package com.veloster.vehicle;

import android.graphics.Canvas;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;

/** HUD (PhonePage.HUD, owner 2026-12-11): read off the windscreen, so pure black around bright ink, the speed big on
 *  every phone shape both ways (its digits over a third of the short side tall), a warning band only with a warning
 *  (냉각수 hot), the speed red over the car's 속도 차임. -Dsd.out=<dir> keeps the pictures. */
public final class HudPageTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}

    public static void main(String[] a)throws Exception{
        String out=System.getProperty("sd.out");if(out!=null)new File(out).mkdirs();
        int n=0;
        for(int scene=0;scene<3;scene++){   // 0 cruising, 1 near the shift point with the coolant hot, 2 over the 속도 차임
            Map<String,Double> v=new HashMap<String,Double>();String[] L=Telemetry.LABELS;
            v.put(L[0],scene==1?5900.0:2300.0);v.put(L[7],scene==2?128.0:scene==1?87.0:62.0);v.put(L[8],scene==1?3.0:5.0);v.put(L[Telemetry.GEAR_SELECTOR],5.0);
            v.put(L[2],scene==1?112.0:90.0);v.put(L[Telemetry.BAT_VOLTAGE],14.1);v.put(L[Telemetry.FUEL_LEVEL],60.0);
            RemoteState rs=new RemoteState();rs.apply(v,"PETROL","DCT",10000);
            PhonePage.overKmh=scene==2?110:0;
            for(float[] s:PhoneCardsRenderTest.SHAPES)for(int turn=0;turn<2;turn++){
                int w=(int)(turn==0?s[0]:s[1]),h=(int)(turn==0?s[1]:s[0]);   // the whole screen: no status bar in HUD 모드
                BufferedImage img=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
                PhonePage.draw(new Canvas(img.createGraphics()),PhonePage.HUD,w,h,CarEngine.state.samples,rs.model,CarEngine.state.profile,10040);n++;
                String what="scene "+scene+" "+w+"x"+h;
                check((img.getRGB(2,h/2)&0xffffff)==0&&(img.getRGB(w-3,h/2)&0xffffff)==0,what+": black at the sides");
                int[] box=bright(img,w,h);   // the brightest ink: the speed's digits (and the gear)
                if(scene!=2)check(box[3]-box[1]>Math.min(w,h)/3,what+": big digits, "+(box[3]-box[1])+" px tall");
                float k=Math.min(w,h)/480f;boolean band=lit(img,Math.round(h-k*(8+480*0.17f)+2),h,w);   // the band's room (PhonePage.hud)
                check(band==(scene==1),what+": the warning band only with a warning");
                if(scene==2)check(red(img,w,h),what+": the speed red over the chime");
                if(out!=null&&s==PhoneCardsRenderTest.SHAPES[0])ImageIO.write(img,"png",new File(out,"hud_"+scene+"_"+(turn==0?"port":"land")+".png"));}}
        PhonePage.overKmh=0;
        System.out.println("PASS HudPageTest: "+n+" pictures");
    }
    /** The bounding box (l, t, r, b) of near-white pixels. */
    static int[] bright(BufferedImage img,int w,int h){
        int l=w,t=h,r=-1,b=-1;
        for(int y=0;y<h;y+=2)for(int x=0;x<w;x+=2){int c=img.getRGB(x,y);if((c>>16&255)>200&&(c>>8&255)>200&&(c&255)>200){l=Math.min(l,x);t=Math.min(t,y);r=Math.max(r,x);b=Math.max(b,y);}}
        return new int[]{l,t,r,b};
    }
    /** Anything not black in rows y0 .. y1. */
    static boolean lit(BufferedImage img,int y0,int y1,int w){for(int y=y0;y<y1;y++)for(int x=0;x<w;x++)if((img.getRGB(x,y)&0xffffff)!=0)return true;return false;}
    static boolean red(BufferedImage img,int w,int h){
        int n=0;for(int y=h/4;y<h*3/4;y+=2)for(int x=0;x<w;x+=2){int c=img.getRGB(x,y);if((c>>16&255)>180&&(c>>8&255)<120&&(c&255)<120)n++;}
        return n>200;
    }
}
