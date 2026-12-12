package com.veloster.vehicle;

import android.graphics.Canvas;
import java.awt.image.BufferedImage;

/** 음악 screen (owner 12-12): the backdrop's blur, the lyrics laid ahead (one sung line above, the line now near the top), the
 *  still made once a track, not a frame (ENGINE_UI_RULES 3-4), and the page moving only in a crossfade or a sliding title
 *  (2nd 12-12, "너무 끊기네": no 노래방 fill, no drifting blobs). */
public final class MusicLookTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static final String LRC="[00:10.00] one\n[00:14.00] two\n[00:15.00]\n[00:20.00] three\n[00:22.00] four\n[00:24.00] five\n[00:26.00] six\n[00:28.00] seven";
    public static void main(String[] a){
        Lrc l=Lrc.parse(LRC);

        int w=20,h=10;int[] px=new int[w*h];java.util.Arrays.fill(px,0xff404040);px[5*w+10]=0xffffffff;
        MusicCluster.blur(px,w,h,2);
        check(px[5*w+10]!=0xffffffff&&(px[5*w+12]&255)>0x40&&(px[0]&255)==0x40,"the blur spreads a bright pixel, a flat area stays");

        LyricLayout lay=new LyricLayout();lay.before=1;
        lay.place(l,4,100,400,400,30,18,12,android.graphics.Typeface.DEFAULT_BOLD,android.graphics.Typeface.DEFAULT);
        int above=0,below=0;float nowY=0;for(int k=0;k<lay.n;k++)if(lay.tier[k]==0)nowY=lay.y[k];
        for(int k=0;k<lay.n;k++){if(lay.tier[k]==0)continue;if(lay.y[k]<nowY)above++;else below++;}
        check(above==1&&below==3&&nowY<200,"ahead: one sung line above, the line now near the top ("+nowY+"), the rest below: "+above+"/"+below);

        // the pictures: once a track, not a frame; a new art fades in, back on screen shows at once
        android.graphics.Bitmap art1=art(0xffc81edc),art2=art(0xff2080f0);
        PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(ClusterPicker.MUSIC));
        MusicCluster mc=null;
        try{java.lang.reflect.Field f=PitRenderer.class.getDeclaredField("more");f.setAccessible(true);mc=(MusicCluster)((ClusterKit[])f.get(r))[5];}catch(ReflectiveOperationException e){throw new AssertionError(e);}
        MediaState ms=new MediaState();ms.mode(0x36);ms.update(1,true,"Coastline Drive",true,"Moonbird",true,12000,true,200000,false,1000);ms.playback(1,1);ms.lyrics(ArtCache.key("Moonbird","Coastline Drive"),l);
        int n0=MusicCluster.looks;r.setArtwork(art1);
        for(int i=0;i<10;i++)draw(r,ms.snapshot(1000+i*40),1000+i*40);
        check(MusicCluster.looks-n0==1&&!mc.fading()&&!r.musicMoving(),"ten frames, one look, no fade on first sight, still between values: "+(MusicCluster.looks-n0));
        r.setArtwork(art(0xffc81edc));draw(r,ms.snapshot(1500),1500);
        check(MusicCluster.looks-n0==1&&!mc.fading(),"the same picture again (a new Bitmap): kept, no fade");
        r.setArtwork(art2);draw(r,ms.snapshot(2000),2000);
        check(MusicCluster.looks-n0==2&&mc.fading()&&r.musicMoving(),"a new art: a new look, fading in, the page drawing faster");
        draw(r,ms.snapshot(2000+MusicCluster.FADE_MS+10),2000+MusicCluster.FADE_MS+10);
        check(!mc.fading()&&!r.musicMoving(),"the fade ends, the page still again");
        r.trim();draw(r,ms.snapshot(4000),4000);
        check(MusicCluster.looks-n0==3&&!mc.fading(),"back on screen: made again, shown at once");
        // 음악 화면 설정 (owner 12-12 3rd): the gear opens it, 빠르게 / 느리게 move this track's lyrics, 가사 글씨 picks a size, outside closes
        LyricSync.load("");MusicCluster.consumeEdited();int size0=MusicCluster.lyricSize;
        MediaState.Snapshot at12=ms.snapshot(4000);
        check(at12.lyricMs()==at12.nowMs()&&!mc.panel,"no offset, closed");
        check(r.clusterTap(MusicCluster.GX,MusicCluster.GY)&&mc.panel,"the gear opens the settings");
        draw(r,at12,4100);
        check(r.musicHoldDir((MusicCluster.FA_L+MusicCluster.FA_R)/2,(MusicCluster.SB_T+MusicCluster.SB_B)/2)==1&&r.musicHoldDir((MusicCluster.SL_L+MusicCluster.SL_R)/2,(MusicCluster.SB_T+MusicCluster.SB_B)/2)==-1,"빠르게 / 느리게 under the finger");
        check(r.clusterTap((MusicCluster.FA_L+MusicCluster.FA_R)/2,(MusicCluster.SB_T+MusicCluster.SB_B)/2)&&MusicCluster.consumeEdited(),"a tap on 빠르게: changed");
        r.musicStep(1);
        String k=LyricSync.key(at12);
        check(LyricSync.get(k)==1000&&at12.lyricMs()==at12.nowMs()+1000,"two steps: the lyrics a second earlier: "+LyricSync.get(k));
        String saved=LyricSync.save();LyricSync.load("");check(LyricSync.get(k)==0,"cleared");LyricSync.load(saved);check(LyricSync.get(k)==1000&&LyricSync.ok(saved),"saved and read back: "+saved);
        check(LyricSync.text(1000).startsWith("+1.0")&&LyricSync.text(-500).startsWith("-0.5")&&LyricSync.text(0).startsWith("0.0"),"the value shown");
        r.clusterTap((MusicCluster.RS_L+MusicCluster.RS_R)/2,(MusicCluster.SB_T+MusicCluster.SB_B)/2);check(LyricSync.get(k)==0&&LyricSync.save().isEmpty(),"초기화: back to 0, nothing kept");
        r.clusterTap(MusicCluster.SL_L+MusicCluster.SZ_W*3.5f,(MusicCluster.SZ_T+MusicCluster.SZ_B)/2);check(MusicCluster.lyricSize==3&&MusicCluster.consumeEdited(),"가사 글씨: the fourth size");
        r.clusterTap(MusicCluster.SL_L+MusicCluster.SZ_W*.5f,(MusicCluster.SZ_T+MusicCluster.SZ_B)/2);check(MusicCluster.lyricSize==0,"가사 글씨: the first size");
        check(r.clusterTap(100,100)&&!mc.panel,"a tap outside closes it");
        for(int i=0;i<LyricSync.MAX+5;i++)LyricSync.set("k"+i,500);check(LyricSync.save().split(";").length==LyricSync.MAX&&LyricSync.get("k0")==0&&LyricSync.get("k"+(LyricSync.MAX+4))==500,"the newest MAX kept");
        LyricSync.set("x",99999);check(LyricSync.get("x")==LyricSync.LIMIT,"at most 30 s");
        check(!LyricSync.ok("a=b")&&!LyricSync.ok("nokey")&&LyricSync.ok("")&&LyricSync.ok("a|b|200=500;c=-1000"),"what the phone may send");
        Lrc plain=Lrc.parse(Lrc.plainText("one\ntwo",100000));MediaState pm=new MediaState();pm.mode(0x36);pm.update(1,true,"P",true,"Q",true,5000,true,100000,false,1000);pm.playback(1,1);pm.lyrics(ArtCache.key("Q","P"),plain);
        MediaState.Snapshot ps=pm.snapshot(1000);LyricSync.set(LyricSync.key(ps),2000);check(ps.lyricMs()==ps.nowMs(),"plain lyrics: no offset");
        LyricSync.load("");MusicCluster.lyricSize=size0;
        System.out.println("MusicLookTest PASS");
    }
    static void draw(PitRenderer r,MediaState.Snapshot t,long now){
        BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);
        r.draw(new Canvas(img.createGraphics()),800,480,false,new Telemetry(),now,0,false,t);
    }
    static android.graphics.Bitmap art(int c){BufferedImage i=new BufferedImage(120,120,BufferedImage.TYPE_INT_ARGB);java.awt.Graphics2D g=i.createGraphics();
        g.setColor(new java.awt.Color(c,true));g.fillRect(0,0,120,120);g.setColor(java.awt.Color.WHITE);g.fillOval(20,20,50,50);g.dispose();return android.graphics.Bitmap.of(i);}
}
