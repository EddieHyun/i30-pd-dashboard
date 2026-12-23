package com.veloster.vehicle;

import java.awt.image.BufferedImage;

/** 클래식 in NORMAL, or with no mode value yet, wears the chosen theme's accent, N's too (owner 12-24); 모드 색 puts ECO's green and SPORT's
 *  red over it; the redline stays red in every one. */
public final class ClassicThemeTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    private static int count(BufferedImage i,int rgb,int l,int t,int r,int b){int n=0;for(int y=t;y<b;y++)for(int x=l;x<r;x++)if((i.getRGB(x,y)&0xffffff)==(rgb&0xffffff))n++;return n;}
    /** The looks' own colours until 12-24: 기본's yellow and navy, 순정 / 입체's blue, 디지털's cyan. */
    private static final int[] GONE={0xffd21a,0x2a2f6a,0x5fb7ff,0x27d3ff};
    public static void main(String[] a){
        android.content.res.AssetManager was=ClusterKit.ASSETS;ClusterKit.ASSETS=new android.content.res.AssetManager();String themeWas=Theme.chosen().id;int n=0;
        try{for(int look:ClusterRenderer.CLASSIC_IDS)for(String id:Theme.IDS){
            Theme.select(id);int own=Theme.of(id).accent;
            check(Theme.contrast(own,0xff101315)>=3,id+": the accent reads on a tile");
            for(int mode:new int[]{-1,0,3,1}){
                Theme.mode(mode);int want=mode==3?0x6fe39a:mode==1?0xff5a36:own;String at="look "+look+" "+id+" mode "+mode;
                Telemetry m=ClassicDialTest.feed(VehicleProfile.PETROL_DCT,4600);if(mode>=0)m.tm(Telemetry.DRIVE_MODE,mode,true,ClassicDialTest.T);
                BufferedImage i=ClassicDialTest.draw(ClassicDialTest.page(look),m);
                int gear=look==3?count(i,want,366,338,434,386):count(i,want,340,200,460,380);
                check(gear>40,at+": the gear in the accent, "+gear+" px");
                check(count(i,want,141,366,788,376)+count(i,want,12,238,133,250)>150,at+": the tiles' bars in the accent");
                for(int g:GONE)check(count(i,g,0,78,800,392)==0,at+": a fixed "+Integer.toHexString(g)+" left");
                if(look==1)check(count(i,0xe0262c,490,230,520,330)>100,at+": the dial's redline red");n++;}}
        }finally{Theme.mode(-1);Theme.select(themeWas);ClusterKit.ASSETS=was;PitRenderer.look(ClusterPicker.CLASSIC,0);}
        System.out.println("PASS ClassicThemeTest: "+n+" pictures, the accent on show in every look and theme");
    }
}
