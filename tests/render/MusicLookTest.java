package com.veloster.vehicle;

import android.graphics.Canvas;
import java.awt.image.BufferedImage;

/** 음악 screen (owner 12-12): the line now's fill (노래방) from the line times, the backdrop's blur, the lyrics laid ahead (one
 *  sung line above, the line now near the top), and the pictures made once a track, not a frame (ENGINE_UI_RULES 3-4). */
public final class MusicLookTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static final String LRC="[00:10.00] one\n[00:14.00] two\n[00:15.00]\n[00:20.00] three\n[00:22.00] four\n[00:24.00] five\n[00:26.00] six\n[00:28.00] seven";
    public static void main(String[] a){
        Lrc l=Lrc.parse(LRC);
        check(Math.abs(MusicCluster.sung(l,0,12000)-.5f)<1e-4,"half-way through 'one'");
        check(MusicCluster.sung(l,0,9000)==0&&MusicCluster.sung(l,0,30000)==1,"held at 0 and 1");
        check(Float.isNaN(MusicCluster.sung(l,2,16000))&&Float.isNaN(MusicCluster.sung(l,-1,1000))&&Float.isNaN(MusicCluster.sung(l,0,-1)),"no fill in a gap, before the first line, without a position");
        check(Math.abs(MusicCluster.sung(l,l.line.length-1,28000+MusicCluster.LAST_MS/2)-.5f)<1e-4,"the last line over LAST_MS");
        check(Float.isNaN(MusicCluster.sung(Lrc.parse(Lrc.plainText("a\nb\nc",60000)),0,1000)),"plain lyrics: no fill");

        int w=20,h=10;int[] px=new int[w*h];java.util.Arrays.fill(px,0xff404040);px[5*w+10]=0xffffffff;
        MusicCluster.blur(px,w,h,2);
        check(px[5*w+10]!=0xffffffff&&(px[5*w+12]&255)>0x40&&(px[0]&255)==0x40,"the blur spreads a bright pixel, a flat area stays");

        LyricLayout lay=new LyricLayout();lay.before=1;
        lay.place(l,4,100,400,400,30,18,12,android.graphics.Typeface.DEFAULT_BOLD,android.graphics.Typeface.DEFAULT);
        int above=0,below=0;float nowY=0;for(int k=0;k<lay.n;k++)if(lay.tier[k]==0)nowY=lay.y[k];
        for(int k=0;k<lay.n;k++){if(lay.tier[k]==0)continue;if(lay.y[k]<nowY)above++;else below++;}
        check(above==1&&below==3&&nowY<200,"ahead: one sung line above, the line now near the top ("+nowY+"), the rest below: "+above+"/"+below);
        int st=lay.stamp;lay.place(l,4,100,400,400,30,18,12,android.graphics.Typeface.DEFAULT_BOLD,android.graphics.Typeface.DEFAULT);
        check(lay.stamp==st,"the same line again: not placed again");

        // the pictures: once a track, not a frame; a new art fades in, back on screen shows at once
        android.graphics.Bitmap art1=art(0xffc81edc),art2=art(0xff2080f0);
        PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(ClusterPicker.MUSIC));
        MusicCluster mc=null;
        try{java.lang.reflect.Field f=PitRenderer.class.getDeclaredField("more");f.setAccessible(true);mc=(MusicCluster)((ClusterKit[])f.get(r))[5];}catch(ReflectiveOperationException e){throw new AssertionError(e);}
        MediaState ms=new MediaState();ms.mode(0x36);ms.update(1,true,"Coastline Drive",true,"Moonbird",true,12000,true,200000,false,1000);ms.playback(1,1);ms.lyrics(ArtCache.key("Moonbird","Coastline Drive"),l);
        int n0=MusicCluster.looks;r.setArtwork(art1);
        for(int i=0;i<10;i++)draw(r,ms.snapshot(1000+i*40),1000+i*40);
        check(MusicCluster.looks-n0==1&&!mc.fading(),"ten frames, one look, no fade on first sight: "+(MusicCluster.looks-n0));
        r.setArtwork(art(0xffc81edc));draw(r,ms.snapshot(1500),1500);
        check(MusicCluster.looks-n0==1&&!mc.fading(),"the same picture again (a new Bitmap): kept, no fade");
        r.setArtwork(art2);draw(r,ms.snapshot(2000),2000);
        check(MusicCluster.looks-n0==2&&mc.fading(),"a new art: a new look, fading in");
        draw(r,ms.snapshot(2000+MusicCluster.FADE_MS+10),2000+MusicCluster.FADE_MS+10);
        check(!mc.fading(),"the fade ends");
        r.trim();draw(r,ms.snapshot(4000),4000);
        check(MusicCluster.looks-n0==3&&!mc.fading(),"back on screen: made again, shown at once");
        System.out.println("MusicLookTest PASS");
    }
    static void draw(PitRenderer r,MediaState.Snapshot t,long now){
        BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);
        r.draw(new Canvas(img.createGraphics()),800,480,false,new Telemetry(),now,0,false,t);
    }
    static android.graphics.Bitmap art(int c){BufferedImage i=new BufferedImage(120,120,BufferedImage.TYPE_INT_ARGB);java.awt.Graphics2D g=i.createGraphics();
        g.setColor(new java.awt.Color(c,true));g.fillRect(0,0,120,120);g.setColor(java.awt.Color.WHITE);g.fillOval(20,20,50,50);g.dispose();return android.graphics.Bitmap.of(i);}
}
