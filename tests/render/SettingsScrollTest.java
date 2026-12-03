package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import java.awt.image.BufferedImage;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/** Settings → 화면 scrolled over the 전체 조망 page: a scroll frame draws the visible rows, not the page under them again,
 *  and a row that moves draws the shapes it drew before (Android 4.2 rasterises every new Path object). */
public final class SettingsScrollTest {
    static int texts;static final Set<Path> paths=Collections.newSetFromMap(new IdentityHashMap<Path,Boolean>());static int newPaths;
    static void frame(PitRenderer p,Telemetry m,int[] order,float sc){
        p.setOrder(order,sc);
        BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);
        p.draw(new Canvas(img.createGraphics()){
            @Override public void drawText(String s,float x,float y,Paint q){texts++;super.drawText(s,x,y,q);}
            @Override public void drawPath(Path path,Paint q){if(paths.add(path))newPaths++;super.drawPath(path,q);}
        },800,480,false,m,1_000_000,0,false,null);
    }
    public static void main(String[] a){
        PitRenderer p=new PitRenderer();Telemetry m=new Telemetry();int[] order=ClusterPicker.defaultOrder();
        p.setPicker(true,true,0);p.setFav(7);p.setSettings(SettingsLayout.SCREENS,"ko",-1,new int[]{-1,-1,-1});
        float max=SettingsLayout.maxScreenScroll();
        for(float sc=0;sc<=max;sc+=8)frame(p,m,order,sc);   // every preview made (one a frame) and every shape seen once
        texts=0;newPaths=0;int frames=0;
        for(float sc=3.37f;sc<=max;sc+=8.3f){frame(p,m,order,sc);frames++;}   // a finger's fractional offsets
        float perFrame=texts/(float)frames;
        if(newPaths!=0)throw new AssertionError("scrolling drew "+newPaths+" new paths");
        if(perFrame>40)throw new AssertionError("scroll frame drew "+perFrame+" texts (the page under the settings drawn again?)");
        System.out.println("PASS SettingsScrollTest: "+perFrame+" texts a frame, no new paths");
    }
}
