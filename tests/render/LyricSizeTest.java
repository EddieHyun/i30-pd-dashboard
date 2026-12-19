package com.veloster.vehicle;

import android.graphics.Canvas;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/** 가사 글씨 (owner 12-10): 작게 · 보통 · 크게 · 아주 크게 on the 음악 screen (MusicCluster.lyricSize) and the floating 가사 shape
 *  (FloatPanel.lyricSize). At every step, with long Korean and English lines sung (and a short one), the lyrics stay inside
 *  their room (inside the width, between the rule and the bottom), never over each other, and the line now is the step's size
 *  (보통 = 24 / 15 px and 17k / 12k as before), or smaller for a long one (owner 12-10: never cut; only a rap verse that fills a
 *  small floating window ends in …). The line now is drawn white on the 음악 screen and in the look's own ink on the floating
 *  window (owner 12-10: never the accent or the art's colour). */
public final class LyricSizeTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static final List<Object[]> texts=new ArrayList<Object[]>();
    static final String LRC="[00:01.00] 우리는 창문을 내리고 바람을 맞으며 아무 말 없이 끝없는 길을 따라 달려가 새벽이 올 때까지 멈추지 않고\n[00:05.00] One more mile\n"
        +"[00:09.00] And I would drive this road with you until the morning comes and the whole wide world is waking up again\n[00:13.00] 노래를 불러\n"
        +"[00:17.00] 지도에도 없는 작은 마을을 지나 새벽이 올 때까지\n[00:21.00] Stay\n[00:25.00] 가나다라마바사아자차카타파하가나다라마바사아자차카타파하가나다라마바사";
    /** 랩처럼 긴 줄 (owner 12-10): one LRC line a whole verse, Korean, English, mixed. */
    static final String RAP="[00:01.00] 밤새 달려온 이 길 위에서 멈추지 않아 숨이 차도 다시 일어나 한 번 더 크게 소리쳐 아무도 날 막을 수 없어 끝까지 가\n"
        +"[00:05.00] Started from the bottom now we here and we never looking back cause the road keeps calling every single night until the morning light\n"
        +"[00:09.00] 짧은 줄\n[00:13.00] 내 차 안에서 we keep it moving 창문 내리고 볼륨을 높여 every block every turn 이 도시는 우리 거야\n[00:17.00] Yeah";
    static final long[] AT={2000,6000,10000,14000,18000,26000},AT_RAP={2000,6000,10000,14000,18000};
    static MediaState.Snapshot track(long pos){return track(pos,LRC);}
    static MediaState.Snapshot track(long pos,String lrc){
        MediaState ms=new MediaState();ms.mode(0x36);ms.update(1,true,"해안도로의 밤",true,"Moonbird",true,pos,true,200000,false,1000);ms.playback(1,1);
        ms.lyrics(ArtCache.key("Moonbird","해안도로의 밤"),Lrc.parse(lrc));return ms.snapshot(1000);
    }
    /** The line sung at pos in lrc. */
    static String sung(String lrc,long pos){Lrc l=Lrc.parse(lrc);int i=l.index(pos);return i<0?"":l.line[i];}
    /** The lyric texts drawn (text, {left, right, baseline, size, rgb}) centred in l..r with the baseline in top..cap: inside
     *  l..r, the glyphs' tops under top and baselines over bottom, apart from each other. The line now (drawn in now) is no
     *  larger than sizeNow nor smaller than FLOOR of it (or min) and is the whole line sung, cut with … only when its rows
     *  fill the room. */
    static int lyrics(String where,float l,float r,float top,float bottom,float cap,float sizeNow,float min,int now,String line){
        List<float[]> in=new ArrayList<float[]>();StringBuilder said=new StringBuilder();int rows=0;float sn=0;java.util.Set<String> seen=new java.util.HashSet<String>();
        for(Object[] o:texts){float[] b=(float[])o[1];float cx=(b[0]+b[1])/2;if(!seen.add(o[0]+"@"+b[0]+","+b[2]))continue;   // the line now's sung part: the same text again over its unsung one (owner 12-12)
            if(b[2]>top&&b[2]<Math.min(cap,bottom+b[3])&&cx>=l&&cx<=r){in.add(b);   // centred in the room: not the empty cover's ♪
            if((int)b[4]==(now&0xffffff)){said.append((String)o[0]);rows++;sn=b[3];}}}
        in.sort((x,y)->Float.compare(x[2],y[2]));
        for(int i=0;i<in.size();i++){float[] b=in.get(i);
            check(b[0]>=l-.5f&&b[1]<=r+.5f,where+": a line out of the width "+java.util.Arrays.toString(b));
            check(b[2]-b[3]*.95f>=top-.5f&&b[2]<=bottom+.5f,where+": a line out of the room "+java.util.Arrays.toString(b)+" in "+top+".."+bottom);
            if(i>0)check(b[2]-in.get(i-1)[2]>=Math.min(b[3],in.get(i-1)[3])*1.2f-.5f,where+": lines on top of each other "+java.util.Arrays.toString(in.get(i-1))+java.util.Arrays.toString(b));}
        check(rows>=1,where+": the line now drawn in "+Integer.toHexString(now));
        check(sn<=sizeNow+.01f&&sn>=Math.min(sizeNow,Math.max(sizeNow*LyricLayout.FLOOR,min))-.01f,where+": the line now at "+sn+" of "+sizeNow);
        String a=said.toString().replace(" ",""),want=line.isEmpty()?"♪":line.replace(" ","");
        boolean whole=a.equals(want),full=a.endsWith("…")&&want.startsWith(a.substring(0,a.length()-1))&&(rows+1)*sn*1.22f>bottom-top;
        check(whole||full,where+": the line now kept whole ("+rows+" rows at "+sn+"): "+said+" / "+line);
        if(!whole)cut++;
        return in.size();
    }
    static int cut;
    /** The line now's colour on the floating window for skin sk: the look's ink on every look (owner 12-10: white, not the
     *  accent, on 기본 · 레이스 · 야간 · 카드 too). */
    static int floatNow(int sk){
        if(sk==FloatSkin.PLAIN)return FloatPanel.TXT;
        if(sk==FloatSkin.RACE)return 0xfff2f6f8;
        if(sk==FloatSkin.NIGHT)return 0xffc5ccd0;
        return sk==FloatSkin.RETRO?0xffffb347:sk==FloatSkin.VFD?0xff5ef2d2:sk==FloatSkin.HUD?0xff62ff8a:sk==FloatSkin.WHITE?0xff1c1c1e:sk==FloatSkin.VU?0xff3a3226:0xffffffff;
    }
    /** The texts drawn at size (the line now) in c (rgb), as the hook saw the paint. */
    static int inColour(int c,float size){
        int n=0;for(Object[] o:texts){float[] b=(float[])o[1];if(Math.abs(b[3]-size)<.01f&&(int)b[4]==(c&0xffffff))n++;}
        return n;
    }
    /** 음악 screen's line now: white (owner 12-10), the theme's WHITE, whatever the accent or the art. */
    static int musicNow(){Look.sync(DayNight.HOLD.night);return Look.map(MusicCluster.WHITE);}   // B (Look): the screen's tokens
    static void music(BufferedImage img,MediaState.Snapshot t){
        PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(ClusterPicker.MUSIC));
        r.draw(new Canvas(img.createGraphics()),800,480,false,new Telemetry(),1000,0,false,t);   // the first frame bakes the still (its labels land in the hook at the still's own places)
        texts.clear();r.draw(new Canvas(img.createGraphics()),800,480,false,new Telemetry(),1000,0,false,t);   // a frame's own texts
    }
    public static void main(String[] a){
        check(LyricLayout.SCALE.length==FloatSettings.SIZES.length&&LyricLayout.scale(1)==1f,"4 steps, 보통 = 1");
        check(MusicCluster.SCALE.length==FloatSettings.SIZES.length&&MusicCluster.scale(1)>1f,"음악 screen: 4 steps, 보통 larger than before (owner 12-12)");
        for(int old=1;old<4;old++)check(MusicCluster.scale(MusicCluster.fromOld(old))==LyricLayout.scale(old),"a size picked before stays: "+old);
        check(MusicCluster.fromOld(0)==0,"작게 stays 작게");
        check(FloatSettings.row("float_lyric_size").def==1&&CarOutlet.synced("float_lyric_size")&&CarOutlet.synced("lyric_size"),"보통 by default, both synced to the phone");
        check(FloatPanel.CHOICES.length<=SettingsLayout.LYR_SIZE_SLOT,"the 가사 막대 sheet keeps slots 17-19 free for 가사 글씨");
        float[] b0=SettingsLayout.lyricSizeBox(0),b3=SettingsLayout.lyricSizeBox(3),t=SettingsLayout.tile5(SettingsLayout.LYR_SIZE_SLOT+2);
        check(b3[2]<=t[2]+.5f&&b0[3]-b0[1]>=40&&b0[2]-b0[0]>=80&&SettingsLayout.lyricSizeHit((b3[0]+b3[2])/2,(b3[1]+b3[3])/2)==3,"가사 글씨 buttons tappable, inside the sheet");
        Canvas.textHook=(s,b)->texts.add(new Object[]{s,b});
        int shots=0,maxLines=0;
        try{
            // 음악 screen: every step x the line sung, N theme
            Theme.select("n");Theme.mode(-1);
            for(int rap=0;rap<2;rap++)for(int step=0;step<4;step++)for(long pos:rap==1?AT_RAP:AT){
                MusicCluster.lyricSize=step;float s=MusicCluster.scale(step);String lrc=rap==1?RAP:LRC;
                BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);music(img,track(pos,lrc));
                int n=lyrics("음악 "+(rap==1?"rap ":"")+"step "+step+" at "+pos,MusicCluster.BL+16,MusicCluster.BR-16,MusicCluster.TOP+68,MusicCluster.INFO_B-6,MusicCluster.STRIP_T,24*s,12,musicNow(),sung(lrc,pos));
                if(step==1&&rap==0)maxLines=Math.max(maxLines,n);shots++;}
            check(cut==0,"음악: no line now cut, every step: "+cut);
            check(maxLines>=5,"보통: as many lines as before: "+maxLines);
            // the line now white on every theme, and it reads on the panel
            for(String th:new String[]{"n","wine","night","amber","mono","red"}){
                Theme.select(th);MusicCluster.lyricSize=1;
                int want=musicNow();
                check(Theme.contrast(want,MusicCluster.fill())>=4.5,th+": the line now reads");
                music(new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB),track(14000));
                int px=inColour(want,24*MusicCluster.scale(1));check(px>=1,th+": the line now white "+Integer.toHexString(want)+": "+px+" texts");}
            Theme.select("n");MusicCluster.lyricSize=1;
            // floating 가사: every step x window size x 배율 80 / 150 x the line sung, two looks (plain, white)
            Telemetry.Sample[] q=FloatPanel.example().clone();FloatPanel.skin=0;FloatPanel.glideOn=false;FloatPanel.dn=DayNight.DAY;DayNight.HOLD.night=false;
            FloatPanel.shape=FloatPanel.LYRICS;FloatPanel.count=1;
            int floatCut=0;
            for(int rap=0;rap<2;rap++)for(int step=0;step<4;step++)for(int size=0;size<FloatPanel.SIZES.length;size++)for(int sc:new int[]{80,100,150})for(long pos:rap==1?AT_RAP:AT)for(int sk:new int[]{0,10}){
                String lrc=rap==1?RAP:LRC;FloatPanel.lyricSize=step;FloatPanel.size=size;FloatPanel.scale=sc;FloatPanel.skinDay=sk;FloatPanel.music(track(pos,lrc),null);
                float k=FloatPanel.kOf(size),W=FloatPanel.width(FloatPanel.LYRICS,1,size),H=FloatPanel.height(FloatPanel.LYRICS,1,size);
                BufferedImage img=new BufferedImage((int)W,(int)H,BufferedImage.TYPE_INT_ARGB);texts.clear();
                FloatPanel.drawStill(new Canvas(img.createGraphics()),FloatPanel.LYRICS,1,size,q,VehicleProfile.PETROL_DCT,1000);
                int c0=cut;lyrics("플로팅 "+(rap==1?"rap ":"")+"step "+step+"/size"+size+"/"+sc+"%/"+pos+"/skin "+sk,0,W,62*k,H-8*k,H,17*k*LyricLayout.scale(step),9*k,floatNow(sk),sung(lrc,pos));shots++;
                if(cut>c0){floatCut++;check(rap==1&&step>=2,"플로팅: only a rap verse at 크게 or more fills the room: step "+step+"/size"+size+"/"+pos);}}
            System.out.println("플로팅: "+floatCut+" draws where a rap verse fills the room and ends in …");
            // the line now: the look's ink on every look (not the accent)
            FloatPanel.size=1;FloatPanel.scale=100;FloatPanel.lyricSize=1;FloatPanel.music(track(14000),null);
            for(String th:new String[]{"n","wine","amber"})for(int sk=0;sk<FloatPanel.skinCount();sk++){
                Theme.select(th);FloatPanel.skinDay=sk;float k=FloatPanel.kOf(1);
                BufferedImage img=new BufferedImage(FloatPanel.width(FloatPanel.LYRICS,1,1),FloatPanel.height(FloatPanel.LYRICS,1,1),BufferedImage.TYPE_INT_ARGB);texts.clear();
                FloatPanel.drawStill(new Canvas(img.createGraphics()),FloatPanel.LYRICS,1,1,q,VehicleProfile.PETROL_DCT,1000);
                int want=floatNow(sk);   // after the draw: FloatPanel.TXT follows the theme there
                int px=inColour(want,17*k);check(px>=1,th+"/skin "+sk+": the line now "+Integer.toHexString(want)+": "+px+" texts");}
        }finally{Canvas.textHook=null;Theme.select("n");MusicCluster.lyricSize=1;FloatPanel.lyricSize=1;FloatPanel.size=1;FloatPanel.scale=100;FloatPanel.music(null,null);}
        System.out.println("PASS LyricSizeTest: "+shots+" draws, 4 steps and rap-long lines inside the room on the 음악 screen and the floating 가사, nothing cut on the 음악 screen, the line now white");
    }
}
