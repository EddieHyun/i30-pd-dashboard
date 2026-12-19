package com.veloster.vehicle;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/** 음악 화면 색 = 앨범 아트 (owner 12-10). Made-up arts (bright pastel, dark, grey, saturated): the colour picked or the theme's
 *  for the dark and grey ones; the 음악 screen's accent (the 재생 중 word, like the bar and the keys) is that colour on its
 *  tinted panel, while the line now stays white whatever the art (owner 12-10) and reads on that panel; the same art is
 *  measured once however many frames; a new track fades over AlbumColor.MS (the middle frame between the two); 테마 = as
 *  before; the floating 가사 shape keeps its ink for the lyrics on 기본 and 레트로. */
public final class AlbumColorTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static final List<Object[]> texts=new ArrayList<Object[]>();
    /** A made-up art: a base colour with a few shapes. */
    static Bitmap art(Color base,Color a,Color b){
        BufferedImage i=new BufferedImage(300,300,BufferedImage.TYPE_INT_ARGB);Graphics2D g=i.createGraphics();
        g.setColor(base);g.fillRect(0,0,300,300);g.setColor(a);g.fillOval(40,60,140,140);g.setColor(b);g.fillRect(190,20,70,250);g.dispose();
        return Bitmap.of(i);
    }
    static final Bitmap BRIGHT=art(new Color(170,215,250),Color.WHITE,new Color(235,240,245)),   // pastel sky and white
        DARK=art(new Color(8,8,14),new Color(20,18,24),new Color(60,14,14)),   // night: black with a little dull red
        GREY=art(new Color(120,120,120),new Color(200,200,200),new Color(40,40,40)),
        VIVID=art(new Color(200,30,220),new Color(160,20,190),new Color(250,220,40));   // magenta, a yellow bar
    static MediaState.Snapshot track(){
        MediaState ms=new MediaState();ms.mode(0x36);ms.update(1,true,"바다 쪽 신호",true,"달새",true,14000,true,200000,false,1000);ms.playback(1,1);
        ms.lyrics(ArtCache.key("달새","바다 쪽 신호"),Lrc.parse("[00:01.00] 첫 줄\n[00:05.00] 둘째 줄\n[00:09.00] 셋째 줄\n[00:13.00] 지금 부르는 줄\n[00:17.00] 다음 줄"));return ms.snapshot(1000);
    }
    /** The colour of the texts drawn at size (the line now). */
    static int at(float size){for(Object[] o:texts){float[] b=(float[])o[1];if(Math.abs(b[3]-size)<.01f)return (int)b[4];}return -1;}
    /** The colour of the text s (the accent: 재생 중). */
    static int of(String s){for(Object[] o:texts)if(s.equals(o[0]))return (int)((float[])o[1])[4];return -1;}
    static int hue(int c){float[] h=Color.RGBtoHSB((c>>16)&255,(c>>8)&255,c&255,null);return Math.round(h[0]*360);}
    static void draw(PitRenderer r,Bitmap art,long now){
        r.setArtwork(art);texts.clear();r.draw(new Canvas(new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB).createGraphics()),800,480,false,new Telemetry(),now,0,false,track());
    }
    public static void main(String[] a){
        com.veloster.i18n.UiText.configure("ko","ko");   // finds "재생 중" below: the screen in Korean whatever the PC's language (CI: English)
        Theme.select("n");Theme.mode(-1);AlbumColor.on=true;
        DayNight.HOLD.night=false;Look.sync(false);   // B 낮 (the screen draws in Look's tokens, owner 12-19)
        int theme=Look.map(MusicCluster.BLUE),fill=MusicCluster.fill(),white=Look.map(MusicCluster.WHITE)&0xffffff;
        // the colour picked
        int bright=AlbumColor.of(BRIGHT),vivid=AlbumColor.of(VIVID);
        check(AlbumColor.of(DARK)==0&&AlbumColor.of(GREY)==0,"dark / grey: none (the theme's)");
        check(bright!=0&&Math.abs(hue(bright)-205)<=15,"pastel: its blue "+Integer.toHexString(bright));
        check(vivid!=0&&Math.abs(hue(vivid)-293)<=12,"saturated: its magenta, not the small yellow "+Integer.toHexString(vivid));
        check(AlbumColor.of(null)==0,"no art");
        check(AlbumColor.pick(new int[1024])==0,"transparent / black");
        // the 음악 screen: the accent is the art's colour (or the theme's), the line now white and 4.5 : 1 on the tinted panel
        Canvas.textHook=(s,b)->texts.add(new Object[]{s,b});
        try{
            for(Bitmap art:new Bitmap[]{BRIGHT,DARK,GREY,VIVID,null}){
                PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(ClusterPicker.MUSIC));
                draw(r,art,1000);
                int c=AlbumColor.of(art),acc=(c!=0?c:theme)|0xff000000,bg=c!=0?AlbumColor.mix(fill,c,AlbumColor.TINT):fill;
                check(at(24*MusicCluster.scale(1))==white,"line now white: "+Integer.toHexString(at(24*MusicCluster.scale(1))));
                check(of("재생 중")==(acc&0xffffff),"accent "+Integer.toHexString(of("재생 중"))+" = "+Integer.toHexString(acc));
                check(Theme.contrast(white|0xff000000,bg)>=4.5,"white reads on the panel: "+Theme.contrast(white|0xff000000,bg));
                check(c==0?bg==fill:(Math.max((bg>>16)&255,Math.max((bg>>8)&255,bg&255))<72),"the panel stays dark "+Integer.toHexString(bg));}
            // the same art: measured once, however many frames
            int m0=AlbumColor.measured;
            PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(ClusterPicker.MUSIC));
            for(int i=0;i<5;i++)draw(r,VIVID,1000+i*50);
            check(AlbumColor.measured==m0,"the same art measured again: "+(AlbumColor.measured-m0));
            // a new track: from the last colour to the new one over MS, the middle frame half-way
            draw(r,VIVID,2000);draw(r,BRIGHT,3000);
            check(of("재생 중")==(vivid&0xffffff)&&at(24*MusicCluster.scale(1))==white,"the fade starts at the last colour, the line white");
            check(AlbumColor.fading(3000+AlbumColor.MS/2)&&!AlbumColor.fading(3000+AlbumColor.MS),"fading for MS only");
            draw(r,BRIGHT,3000+AlbumColor.MS/2);
            int mid=AlbumColor.mix(vivid,bright,.5f);
            check(of("재생 중")==(mid&0xffffff)&&at(24*MusicCluster.scale(1))==white,"half-way at MS/2: "+Integer.toHexString(of("재생 중"))+" / "+Integer.toHexString(mid));
            draw(r,BRIGHT,3000+AlbumColor.MS);
            check(of("재생 중")==(bright&0xffffff)&&at(24*MusicCluster.scale(1))==white,"the new colour at MS");
            // 테마: as before (the theme's accent on the plain panel)
            AlbumColor.on=false;draw(r,VIVID,9000);draw(r,VIVID,9000+AlbumColor.MS);
            check(of("재생 중")==(theme&0xffffff)&&at(24*MusicCluster.scale(1))==white,"테마: the theme's accent, the line white");
            AlbumColor.on=true;
            // the floating 가사: the lyrics in the look's ink on 기본 (not the art's colour) and 레트로
            Telemetry.Sample[] q=FloatPanel.example().clone();FloatPanel.skin=0;FloatPanel.glideOn=false;FloatPanel.dn=DayNight.DAY;DayNight.HOLD.night=false;
            FloatPanel.shape=FloatPanel.LYRICS;FloatPanel.count=1;FloatPanel.size=1;FloatPanel.scale=100;FloatPanel.lyricSize=1;FloatPanel.music(track(),VIVID);
            float k=FloatPanel.kOf(1);
            for(int sk:new int[]{0,FloatSkin.RETRO}){FloatPanel.skinDay=sk;texts.clear();
                FloatPanel.drawStill(new Canvas(new BufferedImage(FloatPanel.width(FloatPanel.LYRICS,1,1),FloatPanel.height(FloatPanel.LYRICS,1,1),BufferedImage.TYPE_INT_ARGB).createGraphics()),FloatPanel.LYRICS,1,1,q,VehicleProfile.PETROL_DCT,1000);
                int want=sk==0?FloatPanel.TXT:0xffffb347;
                check(at(17*k)==(want&0xffffff),"floating skin "+sk+": "+Integer.toHexString(at(17*k))+" / "+Integer.toHexString(want));}
        }finally{Canvas.textHook=null;AlbumColor.on=true;FloatPanel.music(null,null);FloatPanel.skinDay=0;}
        System.out.println("PASS AlbumColorTest: pastel "+Integer.toHexString(bright)+", magenta "+Integer.toHexString(vivid)+", dark / grey = theme, lyrics white, measured once, fade "+AlbumColor.MS+" ms");
    }
}
