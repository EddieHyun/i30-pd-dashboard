package com.veloster.vehicle;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * 음악 screen (MusicCluster) captures: the whole dashboard frame (header and all) with a track from MediaState, a real hscan
 * log for the drive strip. Art on / off, lyrics on / off, a long title, nothing playing; the theme from PREVIEW_THEME.
 * Usage: MusicPreview <log> <out dir> <cover image> <tag>
 */
public final class MusicPreview {
    static final String LRC="[00:00.50] ♪\n[00:12.10] 비 그친 해안도로 위로\n[00:14.20] Headlights painting the shore\n[00:17.80] 창문을 내리고 노래를 불러\n[00:21.00] One more mile, one more song\n[00:24.30] 우리만 아는 길을 따라\n[00:27.40]\n[00:31.00] Till the morning comes along";
    public static void main(String[] a)throws Exception{
        List<String> raw=new ArrayList<>();
        for(String line:Files.readAllLines(new File(a[0]).toPath(),StandardCharsets.UTF_8))if(line.startsWith("RAW "))raw.add(line.substring(4).replace(" ","").trim());
        File out=new File(a[1]);out.mkdirs();String tag=a[3];
        Theme.select(System.getProperty("preview.theme","n"));
        Telemetry model=new Telemetry();int last=raw.size()*2/3;long now=1_000_000;
        for(int n=0;n<=last;n++){now=1_000_000+n*80L;TabsPreview.feed(model,raw.get(n),now);}
        android.graphics.Bitmap cover=android.graphics.Bitmap.of(ImageIO.read(new File(a[2])));
        shot(out,tag+"_art_lyrics",model,now,cover,"Coastline Drive","Moonbird","Night Signals",LRC,22500);
        shot(out,tag+"_noart_lyrics",model,now,null,"Coastline Drive","Moonbird","",LRC,15000);
        shot(out,tag+"_art_nolyrics",model,now,cover,"Lantern Rain","Blue Wiper","Wet Roads",null,95000);
        shot(out,tag+"_noart_nolyrics",model,now,null,"Gear Four","Redline Club","",null,60000);
        shot(out,tag+"_long_title",model,now,cover,"Midnight Expressway (feat. Everyone From The Rest Area) - Extended Tunnel Remix Version","Redline Club, Blue Wiper, Moonbird","Long Way Home (Deluxe Edition)",null,130000);
        shot(out,tag+"_long_title_lyrics",model,now,cover,"Midnight Expressway (feat. Everyone From The Rest Area) - Extended Tunnel Remix Version","Redline Club, Blue Wiper, Moonbird","Long Way Home (Deluxe Edition)",LRC,18000);
        shot(out,tag+"_nothing",model,now,null,null,null,null,null,0);
    }
    static void shot(File out,String name,Telemetry model,long now,android.graphics.Bitmap art,String title,String artist,String album,String lrc,long pos)throws Exception{
        MediaState ms=new MediaState();
        if(title!=null){ms.mode(0x36);ms.update(1,true,title,true,artist,true,pos,true,200000,false,now);ms.album(1,album);ms.playback(1,1);
            if(lrc!=null)ms.lyrics(ArtCache.key(artist,title),Lrc.parse(lrc));}
        MediaState.Snapshot t=ms.snapshot(now);
        BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);
        PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(ClusterPicker.MUSIC));r.setArtwork(art);
        r.draw(new android.graphics.Canvas(img.createGraphics()),800,480,false,model,now,0,false,t);   // cluster=false: only F1 is the cluster screen (VehicleDash), true lit the F1 tab
        ImageIO.write(img,"png",new File(out,name+".png"));
    }
}
