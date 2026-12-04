package com.veloster.vehicle;

import android.graphics.Canvas;
import java.awt.image.BufferedImage;

/** 아케이드: the banner "SHIFT! LV n REACHED" is for a gear change. The first gear read after no data ("—", the screen just
 *  opened or the signal came back) is not one, and neither is losing the signal. */
public final class ArcadeShiftTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    private static Object get(Object o,String name)throws Exception{java.lang.reflect.Field x=o.getClass().getDeclaredField(name);x.setAccessible(true);return x.get(o);}
    public static void main(String[] args)throws Exception{
        for(int view=0;view<2;view++){
            PixelCluster px=new PixelCluster(view==1);Telemetry m=new Telemetry();long t=100000;
            Canvas c=new Canvas(new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB).createGraphics());
            px.frame(c,m.snapshot(t),m,null,VehicleProfile.PETROL_DCT,t,null);
            long never=(Long)get(px,"shiftAt");
            check("—".equals(get(px,"lastGear")),"no data: the gear reads — ("+get(px,"lastGear")+")");
            t+=100;m.tm(Telemetry.GEAR_SELECTOR,0,true,t);px.frame(c,m.snapshot(t),m,null,VehicleProfile.PETROL_DCT,t,null);
            check("P".equals(get(px,"lastGear"))&&(Long)get(px,"shiftAt")==never,"the first gear read (P after —) is not a shift");
            t+=100;m.tm(Telemetry.GEAR_SELECTOR,3,true,t);m.tm(8,1,true,t);px.frame(c,m.snapshot(t),m,null,VehicleProfile.PETROL_DCT,t,null);
            check("1".equals(get(px,"lastGear"))&&(Long)get(px,"shiftAt")==t,"P to 1 is a shift: the banner");
            t+=100;m.tm(Telemetry.GEAR_SELECTOR,0,false,t);m.tm(8,0,false,t);px.frame(c,m.snapshot(t),m,null,VehicleProfile.PETROL_DCT,t,null);
            check("—".equals(get(px,"lastGear"))&&(Long)get(px,"shiftAt")==t-100,"losing the gear signal is not a shift (no \"LV — REACHED\")");
        }
        System.out.println("PASS ArcadeShiftTest");
    }
}
