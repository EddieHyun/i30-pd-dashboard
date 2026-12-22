package com.veloster.vehicle;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;

/** VideoPreview's dashboard pages. */
final class VideoPit implements VideoPreview.Page {
    private final PitRenderer r=new PitRenderer();private final Field at,text;private int warm;
    VideoPit(String page) throws Exception {
        DayNight.oemDim=1;DayNight.HOLD.night=false;r.setSymmetric(true);
        r.setOrder(ClusterPicker.validOrder(new int[]{ClusterPicker.OVERVIEW,ClusterPicker.CLASSIC,ClusterPicker.ANALOG,ClusterPicker.F1+2,ClusterPicker.ECO}),0);r.setFav(5);
        // 연료 and 클러치 are not in a hscan log: two cells changed (칸 바꾸기) to values that are
        Tiles.picked[Tiles.CLASSIC][6]=10;Tiles.picked[Tiles.CLASSIC][7]=Telemetry.STEERING;
        r.setPage(page.equals("race")?PitRenderer.PAGE_RACE:PitRenderer.PAGE_CLASSIC);
        at=PitRenderer.class.getDeclaredField("clockMinute");text=PitRenderer.class.getDeclaredField("clockText");at.setAccessible(true);text.setAccessible(true);
    }
    public void block(Telemetry m,long t){r.stats().update(m.snapshot(t),t);}
    public void frame(BufferedImage img,Telemetry m,long t,boolean before) throws Exception {
        if(before&&warm++%5!=0)return;   // the needles settle in a few frames
        at.setLong(r,System.currentTimeMillis()/60000);text.set(r,"12:00");
        Graphics2D g=img.createGraphics();r.draw(new android.graphics.Canvas(g),img.getWidth(),img.getHeight(),false,m,t,0,false,null);g.dispose();
    }
}
