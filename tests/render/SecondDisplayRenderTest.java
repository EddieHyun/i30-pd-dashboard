package com.veloster.vehicle;

import android.graphics.Canvas;
import java.awt.image.BufferedImage;

/** 세컨드 디스플레이: the dashboard's renderers draw every screen a phone page can hold from what RemoteState publishes (the
 *  head unit's own JSON line), at a landscape phone's size, a portrait one's and the car's 800 x 480, and every floating
 *  shape; the received rpm is what they read. -Dsd.out=<dir> keeps the pictures. */
public final class SecondDisplayRenderTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args)throws Exception{
        Telemetry car=new Telemetry();long t=5000;
        car.tm(0,4321,true,t);car.tm(7,97,true,t);car.tm(2,92,true,t);car.tm(8,3,true,t);car.tm(Telemetry.GEAR_SELECTOR,3,true,t);car.tm(9,45,true,t);car.tm(Telemetry.BOOST,0.8f,true,t);
        String labels=CarOutlet.labels(),state=CarOutlet.json(CarEngine.tick(car,t,0));
        CarEngine.state=null;
        com.i30pd.seconddisplay.Frame f=new com.i30pd.seconddisplay.Frame();RemoteState r=new RemoteState();
        f.feed(labels);r.labels(f.labels());f.feed(state);
        long now=777000;r.apply(f.values,f.fields.get("fuel"),f.fields.get("trans"),now);
        check(CarEngine.fresh(now)&&CarEngine.state.samples[0].value==4321,"the received rpm is the engine's state");
        String out=System.getProperty("sd.out");
        int[][] sizes={{1920,1152},{1080,648},{800,480}};int drawn=0;
        for(int s:com.i30pd.seconddisplay.Pages.dashScreens())for(int[] z:sizes){
            PitRenderer p=new PitRenderer();boolean sym=s>ClusterPicker.F1;p.setSymmetric(sym);p.setPage(sym?ClusterPicker.page(s):0);
            BufferedImage img=new BufferedImage(z[0],z[1],BufferedImage.TYPE_INT_RGB);
            p.draw(new Canvas(img.createGraphics()),z[0],z[1],s==ClusterPicker.F1,r.model,now);drawn++;
            if(out!=null&&z[0]==1920)javax.imageio.ImageIO.write(img,"png",new java.io.File(out,"dash_"+s+".png"));}
        for(int sh:FloatPanel.FORMS){int n=FloatPanel.fitCount(sh,4);int w=FloatPanel.width(sh,n,1),h=FloatPanel.height(sh,n,1);
            BufferedImage img=new BufferedImage(Math.max(1,w),Math.max(1,h),BufferedImage.TYPE_INT_RGB);
            FloatPanel.draw(new Canvas(img.createGraphics()),sh,n,1,CarEngine.state.samples,CarEngine.state.profile,now);drawn++;}
        System.out.println("PASS SecondDisplayRenderTest ("+drawn+" pictures)");
    }
}
