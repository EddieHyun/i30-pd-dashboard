package com.veloster.vehicle;

import android.graphics.Canvas;
import java.awt.image.BufferedImage;

/** 색 페이드 (checked 2026-12-08): Crossfade.look runs before the new frame, so the old look is drawn while every kept
 *  bitmap (page still, header, body, settings backdrop) still holds the old colours: nothing is baked for it (only the
 *  fade's own bitmap canvas, once), and it is exactly the frame shown before the change. The first new frame bakes once.
 *  Prints the change frame's time (capture + first new frame) next to a steady frame. */
public final class FadeBakeTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static BufferedImage img(){return new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);}
    static void draw(PitRenderer p,Telemetry m,long t,BufferedImage into){p.draw(new Canvas(into.createGraphics()),800,480,false,m,t,0,false,null);}
    static int diff(BufferedImage a,BufferedImage b){int n=0;for(int j=0;j<480;j++)for(int i=0;i<800;i++)if(a.getRGB(i,j)!=b.getRGB(i,j))n++;return n;}
    public static void main(String[] a){
        Telemetry m=new Telemetry();final long t=3_000_000;
        StillLayerTest.busy(m,t,true);
        String[] names={"settings theme","race","classic","overview"};
        for(int sc=0;sc<names.length;sc++){
            long[] change=new long[9],steady=new long[9];
            for(int run=0;run<9;run++){
                final PitRenderer p=new PitRenderer();
                if(sc==0){p.setPicker(true,true,0);p.setSettings(SettingsLayout.THEME,"ko",-1,new int[]{-1,-1,-1});}
                else if(sc<3){p.setSymmetric(true);p.setPage(sc==1?PitRenderer.PAGE_RACE:PitRenderer.PAGE_CLASSIC);}
                Theme.select("n");final BufferedImage before=img(),old=img();
                for(int k=0;k<3;k++)draw(p,m,t,before);   // warm: every kept bitmap made in N
                long s0=System.nanoTime();draw(p,m,t,img());steady[run]=System.nanoTime()-s0;
                Crossfade fade=new Crossfade();fade.look(800,480,false,t,null);   // the first call only remembers N
                Theme.select("lambo");
                final int[] baked=new int[1];
                long t0=System.nanoTime();
                boolean started=fade.look(800,480,false,t,new Crossfade.Old(){public void draw(Canvas bc){
                    int c0=Canvas.bitmapCanvases;FadeBakeTest.draw(p,m,t,old);baked[0]=Canvas.bitmapCanvases-c0;}});
                BufferedImage now=img();draw(p,m,t,now);
                change[run]=System.nanoTime()-t0;
                check(started,names[sc]+": no fade");
                check(baked[0]==0,names[sc]+": the old look baked "+baked[0]+" bitmaps");
                int d=diff(before,old);check(d==0,names[sc]+": the old look differs from the frame before in "+d+" px");
                check(diff(old,now)>0,names[sc]+": the new frame is still in the old colours");
            }
            java.util.Arrays.sort(change);java.util.Arrays.sort(steady);
            System.out.println(String.format(java.util.Locale.US,"  %s: change frame %.1f ms (capture + first new frame), steady %.1f ms (medians of 9)",names[sc],change[4]/1e6,steady[4]/1e6));
        }
        Theme.select("n");
        System.out.println("PASS FadeBakeTest: the old look is the frame before and bakes nothing");
    }
}
