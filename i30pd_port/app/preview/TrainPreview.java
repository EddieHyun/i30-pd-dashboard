package com.veloster.vehicle;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * 파워트레인 screen (36, TrainCluster) captures: the whole dashboard frame from a real hscan log with the 7DCT values a 22 01A4
 * reply gives (made up to match the speed and gear), in several themes, English, slipping, a cold engine, no TCU reply;
 * and the phone's placements (Pages.rowsFor: portrait re-stacked, landscape whole) cut from the same frame.
 * Usage: TrainPreview <log> <out dir>
 */
public final class TrainPreview {
    static List<String> raw;static int last;
    static Telemetry base(){
        Telemetry m=new Telemetry();for(int n=0;n<=last;n++)TabsPreview.feed(m,raw.get(n),1_000_000+n*80L);return m;
    }
    /** gear, km/h, rpm, the gear on the other shaft (0: none), pedal %, boost bar, clutch °C odd / even. */
    static Telemetry drive(int gear,float kmh,float rpm,int ready,float pedal,float boost,float tOdd,float tEven,long now){
        Telemetry m=base();float[] pk=GearRpm.fill(VehicleProfile.PETROL_DCT,null,new float[9]);
        boolean odd=gear%2==1;float drive=kmh*pk[gear],idle=ready>0?kmh*pk[ready]:rpm*0.2f;
        float so=odd?rpm-drive:rpm-idle,se=odd?rpm-idle:rpm-drive;
        float[][] v={{0,rpm},{7,kmh},{8,gear},{Telemetry.GEAR_SELECTOR,3},{9,pedal},{Telemetry.BOOST,boost},{Telemetry.SPARK,12.4f},{Telemetry.INTAKE,31},
            {Telemetry.ENGINE_LOAD,64},{Telemetry.THROTTLE_POS,pedal*0.9f},{1,96},{2,90},{Telemetry.CLUTCH_ODD,tOdd},{Telemetry.CLUTCH_EVEN,tEven},
            {Telemetry.DCT_SHAFT_ODD,odd?drive:idle},{Telemetry.DCT_SHAFT_EVEN,odd?idle:drive},{Telemetry.DCT_SLIP_ODD,so},{Telemetry.DCT_SLIP_EVEN,se}};
        for(float[] x:v)m.tm((int)x[0],x[1],true,now);
        return m;
    }
    public static void main(String[] a)throws Exception{
        raw=new ArrayList<>();
        for(String line:Files.readAllLines(new File(a[0]).toPath(),StandardCharsets.UTF_8))if(line.startsWith("RAW "))raw.add(line.substring(4).replace(" ","").trim());
        File out=new File(a[1]);out.mkdirs();last=raw.size()*2/3;long now=1_000_000+last*80L;
        if(a.length>2&&"float".equals(a[2])){floats(out,now);return;}
        if(a.length>2&&"clutch".equals(a[2])){clutch(out,now);return;}
        CarEngine.stats.maxBoost=1.12f;
        Telemetry d3=drive(3,62,3360,4,45,0.82f,94,92,now);
        for(String th:new String[]{"n","wine","mono","amber","bmw"}){Theme.select(th);shot(out,"train_3rd_"+th,d3,now);}
        Theme.select("n");
        shot(out,"train_slip_n",drive(2,28,2590,3,72,0.55f,121,168,now),now);
        shot(out,"train_7th_n",drive(7,104,2200,6,18,-0.35f,88,86,now),now);
        Telemetry cold=drive(5,92,2830,4,40,0.6f,62,60,now);cold.tm(1,30,true,now);cold.tm(2,30,true,now);shot(out,"train_cold_n",cold,now);
        Telemetry none=base();shot(out,"train_no_tcu_n",none,now);   // the log alone: no 01A4 reply
        com.veloster.i18n.UiText.configure("en","en");shot(out,"train_3rd_en",d3,now);com.veloster.i18n.UiText.configure("ko","ko");
        // the phone: portrait 1080 x 2400 and landscape 2400 x 1080 under a 64 dp-ish bar (left out here)
        BufferedImage car=frame(d3,now);
        phone(out,"phone_port_n",car,1080,2200,true,d3,now);phone(out,"phone_land_n",car,2400,920,false,d3,now);
        Theme.select("amber");car=frame(d3,now);phone(out,"phone_port_amber",car,1080,2200,true,d3,now);Theme.select("n");
        // 6MT (owner 12-11): 4th cruising with the pedal row; 3rd with the clutch in and the blip on 2nd's target (맞음);
        // the ECU's hint; a car with no pedal and no hint (no row, no hint, taller boxes); the phone.
        float[] mk=GearRpm.fill(VehicleProfile.PETROL_MT,null,new float[9]);
        Telemetry m4=mt(4,78,78*mk[4],0,4,now);ImageIO.write(mt(m4,now,4500,true,false),"png",new File(out,"mt_4th_n.png"));
        Telemetry m3=mt(3,58,Math.round(58*mk[2]/50f)*50f+40,1,1,now);ImageIO.write(mt(m3,now,4500,true,false),"png",new File(out,"mt_match_n.png"));
        Telemetry mh=mt(3,74,74*mk[3],0,5,now);ImageIO.write(mt(mh,now,0,true,true),"png",new File(out,"mt_hint_n.png"));
        ImageIO.write(mt(m4,now,0,false,false),"png",new File(out,"mt_no_pedal_n.png"));
        Telemetry m6=mt(6,118,118*mk[6],0,0,now);ImageIO.write(mt(m6,now,4500,true,false),"png",new File(out,"mt_6th_n.png"));
        com.veloster.i18n.UiText.configure("en","en");ImageIO.write(mt(m3,now,4500,true,false),"png",new File(out,"mt_match_en.png"));com.veloster.i18n.UiText.configure("ko","ko");
        car=mt(m4,now,4500,true,false);phone(out,"phone_port_mt_n",car,1080,2200,true,m4,now);phone(out,"phone_land_mt_n",car,2400,920,false,m4,now);
        System.out.println("cost per frame (300 frames of the log, a reply's DCT values): draw calls · measureText · PC ms");
        cost("클래식 (8)",ClusterPicker.CLASSIC);cost("레이스 (5)",ClusterPicker.F1+PitRenderer.PAGE_RACE);cost("RPM (25)",ClusterPicker.TACHO);cost("파워트레인 (36)",ClusterPicker.TRAIN);
    }
    /** 플로팅 파워트레인 칸 (12-11): each shape (자기 모양: the plain look; 카드: every 색감) with 대기 단 · 클러치 슬립 · 올림·내림 + 부스트
     *  on a 7DCT in 3rd (4th waiting), and 올림·내림 · 레브 매칭 + RPM · 부스트 on a 6MT in 4th; one sheet each, Korean and English. */
    static void floats(File out,long now)throws Exception{
        FloatPanel.glideOn=false;FloatPanel.skin=0;FloatPanel.dn=DayNight.NIGHT;DayNight.HOLD.night=true;
        Telemetry dct=drive(3,62,3360,4,45,0.82f,94,92,now);
        float[] mk=GearRpm.fill(VehicleProfile.PETROL_MT,null,new float[9]);Telemetry mt=mt(4,78,78*mk[4],0,4,now);
        int[] dc={FloatPanel.READY,FloatPanel.SLIP2,FloatPanel.UPDN,Telemetry.BOOST},mc={FloatPanel.UPDN,FloatPanel.MATCH,0,Telemetry.BOOST};
        for(int lang=0;lang<2;lang++){com.veloster.i18n.UiText.configure(lang==0?"ko":"en",lang==0?"ko":"en");String sfx=lang==0?"":"_en";
            sheet(out,"float_dct"+sfx,dct.snapshot(now),VehicleProfile.PETROL_DCT,dc,now);
            sheet(out,"float_mt"+sfx,mt.snapshot(now),VehicleProfile.PETROL_MT,mc,now);}
        com.veloster.i18n.UiText.configure("ko","ko");
    }
    static void sheet(File out,String name,Telemetry.Sample[] q,VehicleProfile prof,int[] cells,long now)throws Exception{
        java.util.Arrays.fill(FloatPanel.cells,-1);System.arraycopy(cells,0,FloatPanel.cells,0,cells.length);
        java.util.List<int[]> looks=new ArrayList<>();   // {shape, skin}
        for(int sk=0;sk<FloatPanel.skinCount();sk++)looks.add(new int[]{FloatPanel.CARD,sk});
        for(int sh:FloatPanel.FORMS)if(sh!=FloatPanel.CARD&&sh!=FloatPanel.MUSIC&&sh!=FloatPanel.LYRICS)looks.add(new int[]{sh,0});
        int cw=420,chh=300,cols=5,rows=(looks.size()+cols-1)/cols;
        BufferedImage img=new BufferedImage(cols*cw,rows*chh,BufferedImage.TYPE_INT_RGB);java.awt.Graphics2D g=img.createGraphics();
        g.setColor(new java.awt.Color(0x3b4a52));g.fillRect(0,0,img.getWidth(),img.getHeight());
        for(int i=0;i<looks.size();i++){int sh=looks.get(i)[0],sk=looks.get(i)[1],n=FloatPanel.fitCount(sh,4);
            FloatPanel.shape=sh;FloatPanel.count=n;FloatPanel.skinDay=sk;FloatPanel.skinNight=sk;
            int w=FloatPanel.width(sh,n,1),h=FloatPanel.height(sh,n,1);float f=Math.min(1,Math.min((cw-16f)/w,(chh-36f)/h));
            int x=(i%cols)*cw,y=(i/cols)*chh;
            BufferedImage win=new BufferedImage(Math.max(1,w),Math.max(1,h),BufferedImage.TYPE_INT_ARGB);
            FloatPanel.drawStill(new android.graphics.Canvas(win.createGraphics()),sh,n,1,q,prof,now);
            g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(win,x+8,y+28,Math.round(w*f),Math.round(h*f),null);
            g.setColor(java.awt.Color.WHITE);g.setFont(new java.awt.Font(java.awt.Font.SANS_SERIF,java.awt.Font.PLAIN,14));
            g.drawString(FloatPanel.SHAPE_NAMES[sh]+(sh==FloatPanel.CARD?" · "+FloatPanel.SKIN_NAMES[sk]:"")+(f<1?" (축소)":""),x+8,y+18);}
        ImageIO.write(img,"png",new File(out,name+".png"));java.util.Arrays.fill(FloatPanel.cells,-1);
    }
    /** The driving clutch's box selected, the other dimmed (owner 12-11): odd (3rd) in each theme, even (4th), R, N, P, no
     *  TCU reply, half way through a shift's fade, English; the phone placements; the float sheets. */
    static void clutch(File out,long now)throws Exception{
        CarEngine.stats.maxBoost=1.12f;Telemetry d3=drive(3,62,3360,4,45,0.82f,94,92,now),d4=drive(4,78,3005,5,30,0.4f,96,93,now);
        for(String th:new String[]{"n","wine","mono","amber","bmw"}){Theme.select(th);shot(out,"odd_3rd_"+th,d3,now);}
        Theme.select("n");shot(out,"even_4th_n",d4,now);
        Telemetry r=drive(2,6,1200,0,10,0f,60,70,now);r.tm(8,0,true,now);r.tm(Telemetry.GEAR_SELECTOR,1,true,now);shot(out,"reverse_n",r,now);
        Telemetry n=drive(3,40,1500,0,0,0f,60,60,now);n.tm(Telemetry.GEAR_SELECTOR,2,true,now);shot(out,"neutral_n",n,now);
        Telemetry pk=drive(1,0,750,0,0,0f,40,40,now);pk.tm(8,0,true,now);pk.tm(Telemetry.GEAR_SELECTOR,0,true,now);shot(out,"park_n",pk,now);
        shot(out,"no_tcu_n",base(),now);
        PitRenderer pr=new PitRenderer();pr.setSymmetric(true);pr.setPage(ClusterPicker.page(ClusterPicker.TRAIN));   // 3rd to 4th: one renderer, 150 of 300 ms
        BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);
        pr.draw(new android.graphics.Canvas(img.createGraphics()),800,480,false,d3,now,0,false,null);
        Telemetry d4b=drive(4,62,2500,3,45,0.6f,94,92,now+150);pr.draw(new android.graphics.Canvas(img.createGraphics()),800,480,false,d4b,now+150,0,false,null);
        ImageIO.write(img,"png",new File(out,"shift_half_n.png"));
        com.veloster.i18n.UiText.configure("en","en");shot(out,"odd_3rd_en",d3,now);com.veloster.i18n.UiText.configure("ko","ko");
        phone(out,"phone_port_3rd_n",frame(d3,now),1080,2200,true,d3,now);phone(out,"phone_land_4th_n",frame(d4,now),2400,920,false,d4,now);
        floats(out,now);
    }
    static void cost(String name,int screen){
        Telemetry model=base();PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(screen));
        BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);int li=raw.size()/3;long now=2_000_000;
        long o0=0,m0=0,t0=0;int frames=300,warm=30;
        for(int f=0;f<warm+frames;f++){now+=66;if(li<raw.size()-1)TabsPreview.feed(model,raw.get(li++),now);
            if(f%15==0){float k=f%2==0?3312:1543;model.tm(Telemetry.DCT_SHAFT_ODD,k,true,now);model.tm(Telemetry.DCT_SHAFT_EVEN,k*0.72f,true,now);
                model.tm(Telemetry.DCT_SLIP_ODD,f%7,true,now);model.tm(Telemetry.DCT_SLIP_EVEN,900+f%50,true,now);model.tm(Telemetry.CLUTCH_ODD,90,true,now);model.tm(Telemetry.CLUTCH_EVEN,88,true,now);}
            if(f==warm){o0=android.graphics.Canvas.ops;m0=android.graphics.Paint.measures;t0=System.nanoTime();}
            r.draw(new android.graphics.Canvas(img.createGraphics()),800,480,false,model,now,0,false,null);}
        System.out.printf(java.util.Locale.US,"  %-16s %6.1f  %5.2f  %5.2f%n",name,(android.graphics.Canvas.ops-o0)/(float)frames,(android.graphics.Paint.measures-m0)/(float)frames,(System.nanoTime()-t0)/1e6/frames);
    }
    static BufferedImage frame(Telemetry model,long now){
        BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);
        PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(ClusterPicker.TRAIN));
        r.draw(new android.graphics.Canvas(img.createGraphics()),800,480,false,model,now,0,false,null);return img;
    }
    /** A 6MT in gear g: km/h, rpm, clutch pedal (1 in), the pedal % (the log's DCT values stay under it). */
    static Telemetry mt(int g,float kmh,float rpm,int clutch,float pedal,long now){
        Telemetry m=base();
        float[][] v={{0,rpm},{7,kmh},{8,g},{9,pedal},{Telemetry.CLUTCH,clutch},{Telemetry.BOOST,0.31f},{Telemetry.SPARK,18.5f},{Telemetry.INTAKE,29},
            {Telemetry.ENGINE_LOAD,38},{Telemetry.THROTTLE_POS,pedal*0.9f},{1,96},{2,90}};
        for(float[] x:v)m.tm((int)x[0],x[1],true,now);
        return m;
    }
    /** The frame with TrainCluster drawn again as a 6MT (the log's car is a DCT); pedal / hint false: as if the car never sent them. */
    static BufferedImage mt(Telemetry m,long now,int target,boolean pedal,boolean hint){
        BufferedImage img=frame(m,now);Telemetry.Sample[] q=m.snapshot(now).clone();Telemetry.Sample none=new Telemetry.Sample(Float.NaN,false,false,false,false,Long.MAX_VALUE);
        if(!pedal)q[Telemetry.CLUTCH]=none;
        q[Telemetry.SHIFT_HINT]=hint?new Telemetry.Sample(5,true,false,true,false,0):none;
        TrainCluster t=new TrainCluster();t.shiftTarget=target;t.frame(new android.graphics.Canvas(img.createGraphics()),q,m,CarEngine.stats,VehicleProfile.PETROL_MT,now,null);
        return img;
    }
    static void shot(File out,String name,Telemetry model,long now)throws Exception{ImageIO.write(frame(model,now),"png",new File(out,name+".png"));}
    /** As the app places it (Board: Pages.cut with spare tiles at 2.75 px per dp, a 1080 px wide phone), the band left over
     *  filled with value cards (SpareCell) of what the screen does not show. */
    static void phone(File out,String name,BufferedImage car,int w,int h,boolean port,Telemetry m,long now)throws Exception{phone(out,name,car,w,h,port,m,now,ClusterPicker.TRAIN);}
    /** The same for another screen (BoostPreview), the model's latest time. */
    static void phoneOf(File out,String name,BufferedImage car,int w,int h,boolean port,Telemetry m,int screen)throws Exception{phone(out,name,car,w,h,port,m,BoostPreview.lastAt,screen);}
    static void phone(File out,String name,BufferedImage car,int w,int h,boolean port,Telemetry m,long now,int screen)throws Exception{
        BufferedImage img=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);java.awt.Graphics2D g=img.createGraphics();
        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        float dp=2.75f;java.util.List<float[]> ps=com.i30pd.seconddisplay.Pages.cut(com.i30pd.seconddisplay.Pages.rowsFor(screen,port),w,h,com.i30pd.seconddisplay.Pages.SPARE_MIN_DP*dp,com.i30pd.seconddisplay.Pages.tileSize(-1));
        com.i30pd.seconddisplay.Pages.Page pg=new com.i30pd.seconddisplay.Pages.Page();pg.type=com.i30pd.seconddisplay.Pages.DASH;pg.screen=screen;pg.rows=com.i30pd.seconddisplay.Pages.rowsFor(screen,port);
        int sub=PitRenderer.look(screen);boolean own=com.i30pd.seconddisplay.Pages.designed(pg,w,h,sub);   // 세로 전용 배치, as Board places it: no spare cards
        if(own)ps=com.i30pd.seconddisplay.Pages.placeOwn(pg,w,h,sub);
        float ck=car.getWidth()/800f;   // car image px per car px (BoostPreview.hires: drawn at the phone's scale)
        for(float[] o:ps)if(o[0]>=0)
            g.drawImage(car,Math.round(o[4]),Math.round(o[5]),Math.round(o[4]+o[6]),Math.round(o[5]+o[7]),Math.round(o[0]*ck),Math.round(o[1]*ck),Math.round((o[0]+o[2])*ck),Math.round((o[1]+o[3])*ck),null);
        if(own){Telemetry.Sample[] q=m.snapshot(now);SpareCell sc=new SpareCell();sc.rpmBar=screen==ClusterPicker.BOOST;   // its value cards, as Board.card
            for(float[] o:ps){if(o[8]==0||o[0]>=0)continue;
                if(com.i30pd.seconddisplay.Pages.strip(o)){int[] sg=new int[3];int sn=com.i30pd.seconddisplay.Pages.stripSigs(o,sg);float gg=3*o[6]/(3*com.i30pd.seconddisplay.Pages.CARD_PW);   // 세로 그래프: as Board.card
                    new TimeStack().draw(new android.graphics.Canvas(img.createGraphics()),o[4]+gg,o[5]+gg,o[4]+o[6]-gg,o[5]+o[7]-gg,sg,sn,com.i30pd.seconddisplay.Pages.stripWindow(o),m,now,w/392.7f);continue;}
                int s=com.i30pd.seconddisplay.Pages.cardSig(o);float k=o[6]/com.i30pd.seconddisplay.Pages.CARD_PW,gp=(com.i30pd.seconddisplay.Pages.CARD_PW-com.i30pd.seconddisplay.Pages.CARD_W)/2;
                android.graphics.Canvas c=new android.graphics.Canvas(img.createGraphics());c.translate(o[4]+gp*k,o[5]+gp*k);c.scale(k,k);sc.draw(c,s,Tiles.value(s,q,null));}}
        java.util.List<float[]> cells=new ArrayList<>();
        if(!own)for(float[] b:com.i30pd.seconddisplay.Pages.spare(ps,w,com.i30pd.seconddisplay.Pages.SPARE_MIN_DP*dp)){
            g.setColor(new java.awt.Color(Theme.current().map(0xff040506)));g.fillRect(Math.round(b[0]),Math.round(b[1]),Math.round(b[2]),Math.round(b[3]));
            cells.addAll(com.i30pd.seconddisplay.Pages.spareGrid(b,com.i30pd.seconddisplay.Pages.CARD_W,com.i30pd.seconddisplay.Pages.CARD_H,com.i30pd.seconddisplay.Pages.TILE_MIN_DP*dp));}
        Telemetry.Sample[] q=m.snapshot(now);SpareCell sc=new SpareCell();int i=0;
        for(int sig:com.i30pd.seconddisplay.Pages.SPARE){if(i==cells.size())break;if(com.i30pd.seconddisplay.Pages.shown(screen,sig))continue;
            float[] o=cells.get(i++);android.graphics.Canvas c=new android.graphics.Canvas(img.createGraphics());c.translate(o[0],o[1]);c.scale(o[2],o[2]);sc.draw(c,sig,Tiles.value(sig,q,null));}
        ImageIO.write(img,"png",new File(out,name+".png"));
    }
}
