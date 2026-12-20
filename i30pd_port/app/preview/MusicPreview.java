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
 * Usage: MusicPreview <log> <out dir> <cover image> <tag> [second cover image]
 */
public final class MusicPreview {
    static final String LRC="[00:00.50] ♪\n[00:12.10] 비 그친 해안도로 위로\n[00:14.20] Headlights painting the shore\n[00:17.80] 창문을 내리고 노래를 불러\n[00:21.00] One more mile, one more song\n[00:24.30] 우리만 아는 길을 따라\n[00:27.40]\n[00:31.00] Till the morning comes along";
    static final String LRC_KO="[00:00.50] ♪\n[00:04.00] 비 그친 해안도로 위로\n[00:08.00] 가로등 불빛이 하나둘 켜지면\n[00:12.10] 우리는 창문을 내리고 바람을 맞으며 아무 말 없이 끝없는 길을 따라 달려가\n[00:16.20] 노래를 불러\n[00:20.00] 지도에도 없는 작은 마을을 지나 새벽이 올 때까지 멈추지 않고 이 노래를 다시 또 다시 부르며 너와 함께 끝까지 가고 싶어\n[00:24.30] 우리만 아는 길을 따라\n[00:27.40]\n[00:31.00] 아침이 올 때까지\n[00:35.00] 조금만 더\n[00:39.00] 한 곡만 더";
    static final String LRC_EN="[00:00.50] ♪\n[00:04.00] Rain has stopped on the coastal road\n[00:08.00] Street lights waking one by one\n[00:12.10] Headlights painting the shore\n[00:16.20] We roll the windows down and let the cold sea wind run through our hair as the radio plays\n[00:20.00] One more mile\n[00:24.30] And I would drive this road with you until the morning comes and the whole wide world is waking up again\n[00:28.00] One more song\n[00:31.00] Till the morning comes along\n[00:35.00] Just a little longer\n[00:39.00] Stay";
    static final String LRC_SHORT="[00:03.00] Line number 1\n[00:06.00] Line number 2\n[00:09.00] Line number 3\n[00:12.00] Line number 4\n[00:15.00] Line number 5\n[00:18.00] Line number 6\n[00:21.00] Line number 7\n[00:24.00] Line number 8\n[00:27.00] Line number 9\n[00:30.00] Line number 10\n[00:33.00] Line number 11\n[00:36.00] Line number 12\n[00:39.00] Line number 13\n[00:42.00] Line number 14\n[00:45.00] Line number 15\n[00:48.00] Line number 16\n[00:51.00] Line number 17\n[00:54.00] Line number 18\n[00:57.00] Line number 19\n";
    /** 랩처럼 긴 줄 (owner 12-10): whole verses in one LRC line, smaller rather than cut. */
    static final String LRC_RAP="[00:01.00] 밤새 달려온 이 길 위에서 멈추지 않아 숨이 차도 다시 일어나 한 번 더 크게 소리쳐 아무도 날 막을 수 없어 끝까지 가\n"
        +"[00:05.00] Started from the bottom now we here and we never looking back cause the road keeps calling every single night until the morning light\n"
        +"[00:09.00] 짧은 줄\n"
        +"[00:13.00] 내 차 안에서 we keep it moving 창문 내리고 볼륨을 높여 every block every turn 이 도시는 우리 거야\n"
        +"[00:17.00] Yeah";
    public static void main(String[] a)throws Exception{
        List<String> raw=new ArrayList<>();
        for(String line:Files.readAllLines(new File(a[0]).toPath(),StandardCharsets.UTF_8))if(line.startsWith("RAW "))raw.add(line.substring(4).replace(" ","").trim());
        File out=new File(a[1]);out.mkdirs();String tag=a[3];
        Theme.select(System.getProperty("preview.theme","n"));
        DayNight.oemDim=1;DayNight.HOLD.night=Boolean.getBoolean("preview.night");   // B (Look.sync): the day look unless asked (-Dpreview.night=true)
        Telemetry model=new Telemetry();int last=raw.size()*2/3;long now=1_000_000;
        for(int n=0;n<=last;n++){now=1_000_000+n*80L;TabsPreview.feed(model,raw.get(n),now);}
        android.graphics.Bitmap cover=android.graphics.Bitmap.of(ImageIO.read(new File(a[2])));
        if("notice".equals(System.getProperty("preview.only"))){notices(out,tag,model,now,cover);return;}   // PREVIEW_ONLY=notice: the track-change card alone
        shot(out,tag+"_art_lyrics",model,now,cover,"Coastline Drive","Moonbird","Night Signals",LRC,22500);
        shot(out,tag+"_noart_lyrics",model,now,null,"Coastline Drive","Moonbird","",LRC,15000);
        shot(out,tag+"_art_nolyrics",model,now,cover,"Lantern Rain","Blue Wiper","Wet Roads",null,95000);
        shot(out,tag+"_noart_nolyrics",model,now,null,"Gear Four","Redline Club","",null,60000);
        shot(out,tag+"_long_title",model,now,cover,"Midnight Expressway (feat. Everyone From The Rest Area) - Extended Tunnel Remix Version","Redline Club, Blue Wiper, Moonbird","Long Way Home (Deluxe Edition)",null,130000);
        shot(out,tag+"_long_title_lyrics",model,now,cover,"Midnight Expressway (feat. Everyone From The Rest Area) - Extended Tunnel Remix Version","Redline Club, Blue Wiper, Moonbird","Long Way Home (Deluxe Edition)",LRC,18000);
        shot(out,tag+"_nothing",model,now,null,null,null,null,null,0);
        // 곡 정보 (owner 12-10): the phone's iTunes album · year · genre (MediaState.Info), a made-up track; the stock album first
        for(int pass=0;pass<2;pass++)for(String lang:new String[]{"ko","en"}){com.veloster.i18n.UiText.configure(lang,lang);String f="info_"+lang+"_";   // lyrics last: kept by key
            if(pass==0){info(out,f+"nolyrics",model,now,cover,"Harbor Lights","Tidewalker","","Low Tide Radio","2021","Synthpop",null,60000);
                info(out,f+"year_only",model,now,null,"Paper Moon Exit","Gravel Choir","","","2008","",null,60000);   // a single: no album line
                info(out,f+"stock_album",model,now,cover,"Static Bloom","Neon Orchard","Orchard Tapes (Stock)","Static Bloom - Single","2016","Indie Pop",null,60000);
                info(out,f+"long",model,now,cover,"Endless Tollway (feat. The Whole Rest Area Choir) - Extended Tunnel Remix Version","Redline Club, Blue Wiper, Gravel Choir","",
                    "The Very Long Compilation Of Every Night Drive Song We Ever Made (Deluxe Anniversary Edition)","1999","Electronic Dance Music",null,130000);}
            else{info(out,f+"lyrics",model,now,cover,"Harbor Lights","Tidewalker","","Low Tide Radio","2021","Synthpop",LRC,22500);
                info(out,f+"long_lyrics",model,now,cover,"Endless Tollway (feat. The Whole Rest Area Choir) - Extended Tunnel Remix Version","Redline Club, Blue Wiper, Gravel Choir","",
                    "The Very Long Compilation Of Every Night Drive Song We Ever Made (Deluxe Anniversary Edition)","1999","Electronic Dance Music",LRC,18000);}}
        com.veloster.i18n.UiText.configure("ko","ko");
        // long lines (owner 12-09: broken onto a second line, not cut), Korean and English, the line now long and short
        shot(out,tag+"_long_ko",model,now,cover,"해안도로의 밤","달새","",LRC_KO,20500);
        shot(out,tag+"_long_ko_start",model,now,cover,"해안도로의 밤","달새","",LRC_KO,1000);
        shot(out,tag+"_long_en",model,now,cover,"Coastline Drive","Moonbird","Night Signals",LRC_EN,24800);
        for(int sc:new int[]{80,100,150}){String f="float_"+sc+"_";
            floatShot(out,f+"ko_long",model,now,cover,"해안도로의 밤","달새",LRC_KO,20500,sc,0,false);
            floatShot(out,f+"en_long",model,now,cover,"Coastline Drive","Moonbird",LRC_EN,24800,sc,0,false);}
        floatShot(out,"float_100_ko_short",model,now,cover,"해안도로의 밤","달새",LRC_KO,24500,100,0,false);
        floatShot(out,"float_100_en_short",model,now,cover,"Coastline Drive","Moonbird",LRC_EN,28500,100,0,false);
        floatShot(out,"float_100_nolyrics",model,now,cover,"Midnight Expressway (feat. Everyone From The Rest Area) - Extended Tunnel Remix","Redline Club",null,60000,100,0,false);
        floatShot(out,"float_100_nothing",model,now,null,null,null,null,0,100,0,false);
        // 가사 없음 (owner 12-11): the phone looked, LRCLIB has none; a short dim line, in the screen's theme and type
        for(String lang:new String[]{"ko","en"}){com.veloster.i18n.UiText.configure(lang,lang);String f="nolyr_"+lang+"_";
            shot(out,f+"music",model,now,cover,"항상 엔진을 켜둘께","델리 스파이스","",NONE,95000);
            shot(out,f+"music_noart",model,now,null,"항상 엔진을 켜둘께","델리 스파이스","",NONE,95000);
            info(out,f+"music_info_long",model,now,cover,"Endless Tollway (feat. The Whole Rest Area Choir) - Extended Tunnel Night Remix Version","Redline Club, Blue Wiper, Gravel Choir","",
                "The Very Long Compilation Of Every Night Drive Song We Ever Made (Deluxe Anniversary Edition)","1999","Electronic Dance Music",NONE,130000);
            for(int sk:new int[]{0,1,3,10})floatShot(out,f+"float_skin"+sk,model,now,cover,"항상 엔진을 켜둘께","델리 스파이스",NONE,95000,100,sk,false);
            floatShot(out,f+"float_long_150",model,now,cover,"Midnight Expressway (feat. Everyone From The Rest Area) - Extended Tunnel Remix","Redline Club",NONE,60000,150,0,false);
            floatShot(out,f+"float_long_80",model,now,cover,"Midnight Expressway (feat. Everyone From The Rest Area) - Extended Tunnel Remix","Redline Club",NONE,60000,80,0,false);}
        com.veloster.i18n.UiText.configure("ko","ko");
        {String keep0=Theme.current().id;for(String th:new String[]{"wine","amber","mono"}){Theme.select(th);shot(out,"nolyr_theme_"+th,model,now,cover,"항상 엔진을 켜둘께","델리 스파이스","",NONE,95000);}Theme.select(keep0);}
        floatShot(out,"float_100_camera",model,now,cover,"해안도로의 밤","달새",LRC_KO,20500,100,0,true);
        floatShot(out,"float_100_white_en",model,now,cover,"Coastline Drive","Moonbird",LRC_EN,24800,100,10,false);
        floatShot(out,"float_150_camera_nothing",model,now,null,null,null,null,0,150,0,true);
        // 가사 막대 (12-09): RPM (the default) above; short lines all round (how many lines the bar leaves), boost, pedal, the white look
        floatShot(out,"float_100_many_short",model,now,cover,"Coastline Drive","Moonbird",LRC_SHORT,30500,100,0,false);
        floatShot(out,"float_80_many_short",model,now,cover,"Coastline Drive","Moonbird",LRC_SHORT,30500,80,0,false);
        floatShot(out,"float_150_many_short",model,now,cover,"Coastline Drive","Moonbird",LRC_SHORT,30500,150,0,false);
        FloatPanel.lyricBar=Telemetry.BOOST;floatShot(out,"float_100_bar_boost",model,now,cover,"해안도로의 밤","달새",LRC_KO,20500,100,0,false);
        floatShot(out,"float_100_bar_boost_camera",model,now,cover,"해안도로의 밤","달새",LRC_KO,20500,100,0,true);
        FloatPanel.lyricBar=9;floatShot(out,"float_100_bar_pedal_white",model,now,cover,"Coastline Drive","Moonbird",LRC_EN,24800,100,10,false);
        FloatPanel.lyricBar=Telemetry.CLUTCH_ODD;floatShot(out,"float_100_bar_clutch_retro",model,now,cover,"Coastline Drive","Moonbird",LRC_SHORT,30500,100,3,false);
        FloatPanel.lyricBar=0;
        shot(out,tag+"_many_short",model,now,cover,"Coastline Drive","Moonbird","Night Signals",LRC_SHORT,30500);   // short lines all round: as many as fit (9)
        shot(out,tag+"_long_en_short",model,now,cover,"Coastline Drive","Moonbird","Night Signals",LRC_EN,28500);
        // 가사 글씨 (owner 12-10): 보통 vs 아주 크게 (and 작게 · 크게 once), the line now white (the look's ink on the floating window)
        String keep=Theme.current().id;
        for(String th:new String[]{"n","wine","amber"}){Theme.select(th);
            for(int st=0;st<4;st++){if(st%2==0&&!th.equals("n"))continue;MusicCluster.lyricSize=st;FloatPanel.lyricSize=st;String f="size"+st+"_"+th;
                shot(out,f+"_music_ko",model,now,cover,"해안도로의 밤","달새","",LRC_KO,20500);
                shot(out,f+"_music_en",model,now,cover,"Coastline Drive","Moonbird","Night Signals",LRC_EN,24800);
                floatShot(out,f+"_float_ko",model,now,cover,"해안도로의 밤","달새",LRC_KO,20500,100,0,false);
                floatShot(out,f+"_float_race_en",model,now,cover,"Coastline Drive","Moonbird",LRC_EN,24800,100,1,false);
                if(th.equals("n")){floatShot(out,f+"_float_retro_ko",model,now,cover,"해안도로의 밤","달새",LRC_KO,16500,100,3,false);
                    shot(out,f+"_music_rap_ko",model,now,cover,"Night Verse","MC Moonbird","",LRC_RAP,2500);
                    shot(out,f+"_music_rap_en",model,now,cover,"Night Verse","MC Moonbird","",LRC_RAP,6500);
                    shot(out,f+"_music_rap_mix",model,now,cover,"Night Verse","MC Moonbird","",LRC_RAP,14500);
                    floatShot(out,f+"_float_rap_ko",model,now,cover,"Night Verse","MC Moonbird",LRC_RAP,2500,100,0,false);
                    floatShot(out,f+"_float_rap_en",model,now,cover,"Night Verse","MC Moonbird",LRC_RAP,6500,100,0,false);
                    floatShot(out,f+"_float_rap_en_150",model,now,cover,"Night Verse","MC Moonbird",LRC_RAP,6500,150,0,false);}}}
        Theme.select(keep);MusicCluster.lyricSize=1;FloatPanel.lyricSize=1;
        // 음악 화면 색 = 앨범 아트 (owner 12-10): made-up arts (bright, dark, grey, saturated), a fade's middle frame, the floating 가사;
        // the bar, keys and panel take the colour, the lyrics stay white
        android.graphics.Bitmap[] arts={madeArt(0xffaad7fa,0xffffffff,0xffeef2f6),madeArt(0xff08080e,0xff141218,0xff3c0e0e),madeArt(0xff787878,0xffc8c8c8,0xff282828),madeArt(0xffc81edc,0xffa014be,0xfffadc28)};
        String[] names={"bright","dark","grey","vivid"};
        for(int i=0;i<arts.length;i++)shot(out,"albumcolor_"+names[i],model,now,arts[i],"해안도로의 밤","달새","",LRC_KO,20500);
        AlbumColor.on=false;shot(out,"albumcolor_vivid_theme",model,now,arts[3],"해안도로의 밤","달새","",LRC_KO,20500);AlbumColor.on=true;
        {MediaState ms=new MediaState();ms.mode(0x36);ms.update(1,true,"해안도로의 밤",true,"달새",true,20500,true,200000,false,now);ms.playback(1,1);ms.lyrics(ArtCache.key("달새","해안도로의 밤"),Lrc.parse(LRC_KO));
            MediaState.Snapshot t=ms.snapshot(now);PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(ClusterPicker.MUSIC));
            BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);
            r.setArtwork(arts[3]);r.draw(new android.graphics.Canvas(img.createGraphics()),800,480,false,model,now,0,false,t);   // the last track: magenta
            r.setArtwork(arts[0]);r.draw(new android.graphics.Canvas(img.createGraphics()),800,480,false,model,now+1000,0,false,t);   // a new one: the fade starts
            r.draw(new android.graphics.Canvas(img.createGraphics()),800,480,false,model,now+1000+AlbumColor.MS/2,0,false,t);   // half-way
            ImageIO.write(img,"png",new File(out,"albumcolor_fade_mid.png"));}
        // owner 12-12: blurred art behind, a track change mid-way; 3rd: the bottom cell at the log's hardest pull (boost)
        android.graphics.Bitmap cover2=a.length>4?android.graphics.Bitmap.of(ImageIO.read(new File(a[4]))):cover;
        {Telemetry hot=new Telemetry();long hn=1_000_000,best=0;float top=-1;   // the log's hardest pull
            for(int k=0;k<raw.size();k++){long t=1_000_000+k*80L;TabsPreview.feed(hot,raw.get(k),t);if(k%5==0){Telemetry.Sample[] sm=hot.snapshot(t);float v=sm[0].valid?sm[0].value+(sm[9].valid?sm[9].value*40:0):0;if(v>top){top=v;best=k;}}}
            hot=new Telemetry();for(int k=0;k<=best;k++){hn=1_000_000+k*80L;TabsPreview.feed(hot,raw.get(k),hn);}
            Telemetry.Sample[] sm=hot.snapshot(hn);System.out.println("fx: rpm "+sm[0].value+" pedal "+sm[9].value);
            driveShot(out,"drive_hard",hot,hn,cover2);
            driveShot(out,"drive_idle",model,now,cover2);}
        shot(out,"new_art_lyrics",model,now,cover2,"Coastline Drive","Moonbird","Night Signals",LRC,22500);
        shot(out,"new_art_lyrics_start",model,now,cover2,"Coastline Drive","Moonbird","Night Signals",LRC,21200);
        shot(out,"new_long_ko",model,now,cover2,"해안도로의 밤","달새","",LRC_KO,13000);
        panel=2;shot(out,"settings_lyrics",model,now,cover2,"Coastline Drive","Moonbird","Night Signals",LRC_EN,24800);
        com.veloster.i18n.UiText.configure("en","en");shot(out,"settings_lyrics_en",model,now,cover2,"Coastline Drive","Moonbird","Night Signals",LRC_EN,24800);com.veloster.i18n.UiText.configure("ko","ko");
        panel=1;shot(out,"settings_nolyrics",model,now,cover2,"Lantern Rain","Blue Wiper","Wet Roads",null,95000);panel=0;
        shot(out,"new_art_nolyrics",model,now,cover2,"Lantern Rain","Blue Wiper","Wet Roads",null,95000);
        for(long mid:new long[]{150,350,700})change(out,"change_"+mid,model,now,cover,cover2,mid);
        for(int i=0;i<arts.length;i+=3){FloatMusic.FADE.snap();floatShot(out,"albumcolor_float_"+names[i],model,now,arts[i],"해안도로의 밤","달새",LRC_KO,20500,100,0,false);}
        FloatMusic.FADE.snap();floatShot(out,"albumcolor_float_race_vivid",model,now,arts[3],"Coastline Drive","Moonbird",LRC_EN,24800,100,1,false);
        FloatMusic.FADE.snap();floatShot(out,"albumcolor_float_retro_vivid",model,now,arts[3],"해안도로의 밤","달새",LRC_KO,20500,100,3,false);
    }
    /** The 음악 screen at the log's moment (the bottom cell's values). */
    static void driveShot(File out,String name,Telemetry model,long now,android.graphics.Bitmap art)throws Exception{
        MediaState ms=new MediaState();ms.mode(0x36);ms.update(1,true,"Coastline Drive",true,"Moonbird",true,22500,true,200000,false,now);ms.playback(1,1);ms.lyrics(ArtCache.key("Moonbird","Coastline Drive"),Lrc.parse(LRC));
        BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);
        PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(ClusterPicker.MUSIC));r.setArtwork(art);
        r.draw(new android.graphics.Canvas(img.createGraphics()),800,480,false,model,now,0,false,ms.snapshot(now));
        ImageIO.write(img,"png",new File(out,name+".png"));
    }
    /** A track change mid ms after it: the last track's art and title, then the next's (art b) fading and sliding in. */
    static void change(File out,String name,Telemetry model,long now,android.graphics.Bitmap a,android.graphics.Bitmap b,long mid)throws Exception{
        PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(ClusterPicker.MUSIC));
        BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);
        MediaState ms=new MediaState();ms.mode(0x36);ms.update(1,true,"Lantern Rain",true,"Blue Wiper",true,180000,true,200000,false,now);ms.playback(1,1);
        r.setArtwork(a);r.draw(new android.graphics.Canvas(img.createGraphics()),800,480,false,model,now,0,false,ms.snapshot(now));
        MediaState ms2=new MediaState();ms2.mode(0x36);ms2.update(1,true,"Coastline Drive",true,"Moonbird",true,12000,true,200000,false,now+1000);ms2.playback(1,1);ms2.lyrics(ArtCache.key("Moonbird","Coastline Drive"),Lrc.parse(LRC));
        r.setArtwork(b);r.draw(new android.graphics.Canvas(img.createGraphics()),800,480,false,model,now+1000,0,false,ms2.snapshot(now+1000));
        img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);
        r.draw(new android.graphics.Canvas(img.createGraphics()),800,480,false,model,now+1000+mid,0,false,ms2.snapshot(now+1000+mid));
        ImageIO.write(img,"png",new File(out,name+".png"));
    }
    /** lrc as the car keeps it: NONE = the phone looked and LRCLIB has none (Lrc.NONE, 가사 없음). */
    static final String NONE="-";
    static Lrc lrc(String s){return NONE.equals(s)?Lrc.NONE:Lrc.parse(s);}
    /** A made-up album art (no real cover): base, a round shape in a, a bar in b, a soft light. */
    static android.graphics.Bitmap madeArt(int base,int a,int b){
        BufferedImage i=new BufferedImage(300,300,BufferedImage.TYPE_INT_ARGB);java.awt.Graphics2D g=i.createGraphics();
        g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new java.awt.Color(base,true));g.fillRect(0,0,300,300);g.setColor(new java.awt.Color(a,true));g.fillOval(40,60,140,140);
        g.setColor(new java.awt.Color(b,true));g.fillRect(190,20,70,250);g.setColor(new java.awt.Color(255,255,255,40));g.fillOval(-60,180,220,220);g.dispose();
        return android.graphics.Bitmap.of(i);
    }
    /** The floating 가사 shape (FloatMusic.lyrics) over a grey stand-in for the map: size 보통 at 배율 sc %, skin sk (0 plain,
     *  10 white), the track (null: nothing playing), lyrics or none, a camera warning (단속 표시 칸) or not. */
    static void floatShot(File out,String name,Telemetry model,long now,android.graphics.Bitmap art,String title,String artist,String lrc,long pos,int sc,int sk,boolean camera)throws Exception{
        MediaState ms=new MediaState();MediaState.Snapshot t=null;FloatPanel.glideOn=false;   // a still: the 가사 bar where its value is, not on its way from the last shot
        if(title!=null){ms.mode(0x36);ms.update(1,true,title,true,artist,true,pos,true,200000,false,now);ms.playback(1,1);
            if(lrc!=null)ms.lyrics(ArtCache.key(artist,title),lrc(lrc));t=ms.snapshot(now);}
        FloatPanel.music(t,art);FloatPanel.shape=FloatPanel.LYRICS;FloatPanel.count=1;FloatPanel.size=1;FloatPanel.scale=sc;FloatPanel.skin=0;
        FloatPanel.dn=DayNight.NIGHT;FloatPanel.skinNight=sk;FloatPanel.skinDay=sk;FloatPanel.cells[0]=7;
        SpeedCam.set(camera?SpeedCam.parse("[Camera][1] [pos:0 rd:230 spdLmt:70 chkType:0]"):SpeedCam.NONE,now);
        int w=FloatPanel.width(FloatPanel.LYRICS,1,1),h=FloatPanel.height(FloatPanel.LYRICS,1,1);
        BufferedImage img=new BufferedImage(w+40,h+40,BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g=img.createGraphics();g.setColor(new java.awt.Color(0x8a9399));g.fillRect(0,0,w+40,h+40);g.setColor(new java.awt.Color(0xd9dde0));g.fillRect(0,(h+40)/2-14,w+40,28);
        g.translate(20,20);
        FloatPanel.draw(new android.graphics.Canvas(g),FloatPanel.LYRICS,1,1,model.snapshot(now),VehicleProfile.PETROL_DCT,now);
        ImageIO.write(img,"png",new File(out,name+".png"));
        System.out.println(name+": "+(lrc==null||title==null||NONE.equals(lrc)?0:FloatMusic.LAY.lyricLines())+" lyric lines, bar "+FloatPanel.name(FloatPanel.lyricBar));
        SpeedCam.set(SpeedCam.NONE,0);FloatPanel.scale=100;
    }
    /** shot with the phone's track info (album al, year, genre) for that track, the stock app's album (album, "" none) first. */
    static void info(File out,String name,Telemetry model,long now,android.graphics.Bitmap art,String title,String artist,String album,String al,String year,String genre,String lrc,long pos)throws Exception{
        new MediaState().info(ArtCache.key(artist,title),new MediaState.Info(ArtCache.strip(al).equalsIgnoreCase(ArtCache.strip(title))?"":ArtCache.strip(al),year,genre));   // kept by key, as on the car
        shot(out,name,model,now,art,title,artist,album,lrc,pos);
    }
    static void shot(File out,String name,Telemetry model,long now,android.graphics.Bitmap art,String title,String artist,String album,String lrc,long pos)throws Exception{
        MediaState ms=new MediaState();
        if(title!=null){ms.mode(0x36);ms.update(1,true,title,true,artist,true,pos,true,200000,false,now);ms.album(1,album);ms.playback(1,1);
            if(lrc!=null)ms.lyrics(ArtCache.key(artist,title),lrc(lrc));}
        MediaState.Snapshot t=ms.snapshot(now);
        BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);
        PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(ClusterPicker.MUSIC));r.setArtwork(art);
        r.draw(new android.graphics.Canvas(img.createGraphics()),800,480,false,model,now,0,false,t);   // cluster=false: only F1 is the cluster screen (VehicleDash), true lit the F1 tab
        if(panel>0){r.clusterTap(MusicCluster.GX,MusicCluster.GY);if(panel>1)r.musicStep(1);   // 음악 화면 설정 open (owner 12-12 3rd), 2: this track +0.5 s
            r.draw(new android.graphics.Canvas(img.createGraphics()),800,480,false,model,now,0,false,t);LyricSync.load("");}
        ImageIO.write(img,"png",new File(out,name+".png"));
    }
    static int panel;
    /** 곡 바뀜 카드 (PitRenderer.drawMedia notice) over pages that are not 음악: art / none, a long title, mid-slide. */
    static void notices(File out,String tag,Telemetry model,long now,android.graphics.Bitmap art)throws Exception{
        String lt="한강 따라 달리는 밤의 드라이브 (Night Drive Remix) - Extended Tunnel Version feat. Everyone",la="City Lights Band, Moonbird, Redline Club, Blue Wiper, Gravel Choir";
        notice(out,tag+"_classic_art",model,now,art,"해안도로의 밤","달새",ClusterPicker.CLASSIC,1000);
        notice(out,tag+"_classic_noart",model,now,null,"해안도로의 밤","달새",ClusterPicker.CLASSIC,1000);
        notice(out,tag+"_classic_long",model,now,art,lt,la,ClusterPicker.CLASSIC,1000);
        notice(out,tag+"_tacho_long_noart",model,now,null,lt,la,ClusterPicker.TACHO,1000);
        notice(out,tag+"_classic_slide",model,now,art,"Coastline Drive","Moonbird",ClusterPicker.CLASSIC,130);
    }
    static void notice(File out,String name,Telemetry model,long now,android.graphics.Bitmap art,String title,String artist,int page,long age)throws Exception{
        MediaState ms=new MediaState();ms.mode(0x36);ms.update(1,true,title,true,artist,true,83000,true,214000,false,now);ms.playback(1,1);
        long at=now+600+age;MediaState.Snapshot t=ms.snapshot(at);
        BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);
        PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(page));r.setArtwork(art);
        r.draw(new android.graphics.Canvas(img.createGraphics()),800,480,false,model,at,0,false,t);
        ImageIO.write(img,"png",new File(out,name+".png"));
    }
}
