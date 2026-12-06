package com.veloster.vehicle;

import android.graphics.Canvas;
import java.awt.image.BufferedImage;

/** 플로팅 다듬기 (2026-12-06): every shape x skin x cell count x size, day and night, keeps its text inside the window, never cuts
 *  a value on the 8-bit font, and shows the four tyre pressures no smaller than FloatLayouts.QMIN (11 px at 보통): a slot too
 *  narrow for four shows the lowest wheel alone ("RL 33"). */
public final class FloatFitTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static String where;static float W,H,K;static int bad;static StringBuilder log=new StringBuilder();static boolean quads;
    static void hook(String s,float[] b){
        boolean out=b[0]<-1||b[1]>W+1||b[2]<1||b[2]>H+1;
        boolean tiny=quads&&s.matches(".*\\d.*")&&b[3]<FloatLayouts.QMIN*Math.min(1,K)-.5f;   // 작게 draws everything at .85
        if((out||tiny)&&bad++<20)log.append(where).append(out?" outside ":" tiny ").append('"').append(s).append("\" ").append(java.util.Arrays.toString(b)).append('\n');
    }
    public static void main(String[] a){
        Telemetry.Sample[] q=FloatPanel.example().clone();
        float[][] v={{0,4200},{8,3},{Telemetry.BOOST,1.1f},{2,90},{Telemetry.TPMS_FL,36},{Telemetry.TPMS_FR,36},{Telemetry.TPMS_RL,33},{Telemetry.TPMS_RR,35},
            {Telemetry.CLUTCH_ODD,98},{Telemetry.CLUTCH_EVEN,91},{Telemetry.INTAKE,31},{Telemetry.RANGE,412}};
        for(float[] e:v)q[(int)e[0]]=new Telemetry.Sample(e[1],true,false,true,false,0);
        for(int w=0;w<4;w++)q[Telemetry.TIRE_TEMP_FL+w]=new Telemetry.Sample(Float.NaN,false,false,false,false,0);   // the pressures alone: their numbers are the cell's
        Canvas.textHook=FloatFitTest::hook;FloatPanel.skin=0;FloatPanel.glideOn=false;
        int n0=0;
        try{for(int pass=0;pass<2;pass++){quads=pass==1;
            for(int i=0;i<FloatPanel.MAX_CELLS;i++)FloatPanel.cells[i]=quads?FloatPanel.QUAD_P:-1;
            for(int sh:FloatPanel.FORMS)for(int sk=0;sk<FloatPanel.skinCount();sk++)for(int n:FloatPanel.counts(sh))for(int size=0;size<FloatPanel.SIZES.length;size++)for(int night=0;night<2;night++){
                if(quads&&sh==FloatPanel.MUSIC)continue;   // 음악 shows plain readings only
                DayNight.HOLD.night=night==1;FloatPanel.dn=night==1?DayNight.NIGHT:DayNight.DAY;FloatPanel.skinDay=sk;FloatPanel.skinNight=sk;FloatPanel.shape=sh;FloatPanel.count=n;
                W=FloatPanel.width(sh,n,size);H=FloatPanel.height(sh,n,size);K=FloatPanel.SIZES[size];
                where="shape "+sh+"/skin "+sk+"/"+n+"/size"+size+(night==1?"/night":"/day");
                {int s0=FloatPanel.size;FloatPanel.size=size;int H=FloatPanel.height(sh,n,size),y=FloatPanel.clampY(FloatPanel.defaultY(sh,n,size),H);FloatPanel.size=s0;   // the app draws at its own size (VCAP·VRPM are screen-high at any size)   // 12-06: the capsule's top sat under the 55 px status bar
                 if((y<FloatPanel.TOP||(H<=480-FloatPanel.TOP||sh==FloatPanel.VCAP||sh==FloatPanel.VRPM)&&y+H>480)&&bad++<20)log.append(where).append(" under the status bar or off screen: y ").append(y).append(" h ").append(H).append('\n');
                 check(FloatPanel.clampY(0,(int)Math.min(H,480-FloatPanel.TOP))==FloatPanel.TOP,"a drag to the top stops below the status bar");}
                BufferedImage img=new BufferedImage(Math.max(1,(int)W),Math.max(1,(int)H),BufferedImage.TYPE_INT_ARGB);
                FloatPanel.drawStill(new Canvas(img.createGraphics()),sh,n,size,q,VehicleProfile.PETROL_DCT,1000);n0++;}}}
        finally{Canvas.textHook=null;}
        check(bad==0,bad+" texts out of place:\n"+log);
        check(FloatLayouts.cuts==0,FloatLayouts.cuts+" values cut on the 8-bit font");
        System.out.println("PASS: FloatFitTest ("+n0+" windows)");
    }
}
