package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import java.awt.image.BufferedImage;

/** The screen list (header ▦: the 6×6 tiles) over the 전체 조망 page: the page, the cover and the tiles are one still picture
 *  made when the list opens, so a frame with the list up draws the header only, and looks the same. */
public final class ScreenListTest {
    static int texts,bitmaps;
    static BufferedImage frame(PitRenderer p,Telemetry m,long now){
        BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);
        p.draw(new Canvas(img.createGraphics()){
            @Override public void drawText(String s,float x,float y,Paint q){texts++;super.drawText(s,x,y,q);}
        },800,480,false,m,now,0,false,null);
        return img;
    }
    static boolean same(BufferedImage a,BufferedImage b){
        for(int y=0;y<480;y++)for(int x=0;x<800;x++)if(a.getRGB(x,y)!=b.getRGB(x,y))return false;
        return true;
    }
    public static void main(String[] a)throws Exception{
        PitRenderer p=new PitRenderer();Telemetry m=new Telemetry();
        p.setPicker(true,false,0);p.setFav(7);
        BufferedImage first=frame(p,m,1_000_000);   // the list opens: page, cover and tiles made once
        texts=0;int frames=20;BufferedImage last=null;long t0=System.nanoTime();
        for(int i=1;i<=frames;i++)last=frame(p,m,1_000_000+i*100);
        float perFrame=texts/(float)frames,ms=(System.nanoTime()-t0)/1e6f/frames;
        String out=System.getProperty("vn.out");if(out!=null){javax.imageio.ImageIO.write(last,"png",new java.io.File(out));}
        System.out.println("ScreenListTest: "+perFrame+" texts a frame, "+String.format(java.util.Locale.US,"%.1f",ms)+" ms a frame (Java2D)");
        if(!same(first,last))throw new AssertionError("a later frame of the list looks different from the first");
        if(perFrame>30)throw new AssertionError("a frame with the list up drew "+perFrame+" texts (the tiles and the page under them again?)");
        // nothing moves under the list: VehicleDash redraws it once a second (a touch at once), not 10 times
        if(p.previewsPending())throw new AssertionError("the list wants frames");
        // Settings → 화면 makes one preview a frame: frames at 10 a second until every row has one, then once a second
        p.setPicker(true,true,0);p.setSettings(SettingsLayout.SCREENS,"ko",-1,new int[]{-1,-1,-1});
        if(!p.previewsPending())throw new AssertionError("previews to make");
        int n=0;while(p.previewsPending()&&n<200){frame(p,m,2_000_000+n);n++;}
        if(p.previewsPending())throw new AssertionError("previews never all made");
        System.out.println("PASS ScreenListTest ("+n+" frames to make the previews)");
    }
}
