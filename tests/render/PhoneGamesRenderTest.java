package com.veloster.vehicle;

import com.i30pd.seconddisplay.Games;
import com.i30pd.seconddisplay.LapGame;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

/** 폰 게임 pages drawn off screen as the phone shows them (the top bar, then the page under it) at several phone shapes,
 *  portrait and landscape: 매끄러움 콤보 while driving, stopped, after the drive and before any; 서킷 한 바퀴 ready, playing,
 *  a new record, over; the moved notice. Checks: nothing throws, the page reaches every edge (no empty band), the tap
 *  areas sit inside the page, and the scene's HUD is off (PixelCluster.hud). -Dgames.out=<dir> keeps the pictures. */
public final class PhoneGamesRenderTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static final int[][] SIZES={{1080,1920},{1920,1080},{1080,2400},{2400,1080},{720,1280},{1600,2560}};
    static final float DP=2.625f;
    public static void main(String[] a)throws Exception{
        com.veloster.i18n.UiText.configure("ko","ko");
        String out=System.getProperty("games.out");if(out!=null)new java.io.File(out).mkdirs();
        Telemetry car=new Telemetry();long t=900000;
        car.tm(0,2150,true,t);car.tm(7,64,true,t);car.tm(8,4,true,t);car.tm(Telemetry.GEAR_SELECTOR,3,true,t);car.tm(9,18,true,t);car.tm(11,.08f,true,t);car.tm(12,-.05f,true,t);
        Telemetry.Sample[] q=car.snapshot(t);VehicleProfile prof=VehicleProfile.PETROL_DCT;
        java.io.File dir=java.nio.file.Files.createTempDirectory("games").toFile();
        Map<String,Games> states=new java.util.LinkedHashMap<String,Games>();
        // 매끄러움: driving (a few km, one brake stab), stopped, ended with seven drives behind it, none yet
        Games drive=new Games(dir);long now=0;
        for(int d=0;d<6;d++){Games h=new Games(dir);long n=0;for(int i=0;i<1200;i++){n+=100;h.feed(line(55,3,4,0,1900,i%(200+d*90)==150?35:0,.05),false,n,1000L*d);}h.tick(n+61000,1000L*d);}
        for(int i=0;i<2200;i++){now+=100;drive.feed(line(62,3,4,0,2100,i==1500?40:0,i>=2150?.09:.05),false,now,0);}
        states.put("smooth_drive",drive);long driveAt=now;
        Games stop=new Games(dir);long sn=0;for(int i=0;i<1800;i++){sn+=100;stop.feed(line(i<1700?50:0,3,i<1700?4:0,0,1800,i==900?40:0,i%300==10?.3:.04),false,sn,0);}
        states.put("smooth_stop",stop);
        Games ended=new Games(dir);long en=0;for(int i=0;i<4000;i++){en+=100;Map<String,Double> m=line(i<100?0:48,3,4,0,1700,0,.06);m.put("유온 (ECU 후보)",40+i*.015);m.put("엔진 부하",i>3000?20.0:45.0);m.put("DCT 홀수단 클러치 온도",120.0);ended.feed(m,false,en,0);}for(int i=0;i<620;i++){en+=100;Map<String,Double> m=line(0,0,0,0,0,0,0);m.put("엔진 부하",0.0);ended.feed(m,false,en,0);}
        states.put("smooth_result",ended);
        states.put("smooth_empty",new Games(java.nio.file.Files.createTempDirectory("none").toFile()));
        // 서킷: ready (태백), playing 20 s in with a ghost, a new record, over
        Games ready=parked(dir,3);states.put("lap_ready",ready);
        Games play=parked(dir,3);play.lap.ghost=lapOnce(play.lap);play.lap.start();bot(play.lap,20*60);states.put("lap_play",play);
        Games done=parked(dir,0);done.lap.start();bot(done.lap,200*60);done.lapFrame(1000,0);states.put("lap_done",done);
        Games over=parked(dir,1);over.lap.start();for(int i=0;i<60*60&&over.lap.state!=LapGame.OVER;i++){over.lap.steer=1;over.lap.advance(1/60.0);}states.put("lap_over",over);
        // 콘 피하기: ready, a run 6 s in (tapped start, steering right), and after a run (a new best)
        states.put("cones_ready",parked(dir,0));
        Games cp=parked(dir,0);cp.coneWant=true;states.put("cones_play",cp);
        Games co=parked(dir,0);co.conesOver(1.234);states.put("cones_over",co);
        // 핏스톱: ready (one tyre low), mid stop, done (a best, FR low), over
        Games pr=parked(dir,0);pr.psi[0]=35;pr.psi[1]=27;pr.psi[2]=34;pr.psi[3]=35;states.put("pit_ready",pr);
        Games pp=parked(dir,0);System.arraycopy(pr.psi,0,pp.psi,0,4);pp.pit.start(pp.psi);for(int k=0;k<2;k++){while(Math.abs(pp.pit.needle-35)>.4)pp.pit.advance(1/60.0);pp.pit.tap();}for(int i=0;i<40;i++)pp.pit.advance(1/60.0);states.put("pit_play",pp);
        Games pd=parked(dir,0);System.arraycopy(pr.psi,0,pd.psi,0,4);pd.pit.start(pd.psi);for(int k=0;k<4;k++){while(Math.abs(pd.pit.needle-35)>.4)pd.pit.advance(1/60.0);pd.touch(Games.PIT,Games.DOWN,10,10,100,1000);}states.put("pit_done",pd);
        Games po=parked(dir,0);po.pit.start(po.psi);for(int i=0;i<40*60;i++)po.pit.advance(1/60.0);states.put("pit_over",po);
        // 주차 맞추기 (내 차's mesh from the dashboard's asset): ready, backing in with the wheel turned and a drag, done, a crash
        GameView.syncBake=true;com.veloster.car3d.CarModel mesh=com.veloster.car3d.CarModel.read(new java.io.FileInputStream("apps/dashboard/assets/car3d/i30n.bin"));
        Games kr=parked(dir,0);kr.model=mesh;states.put("park_ready",kr);
        Games kp=parked(dir,0);kp.model=mesh;kp.parking.start();kp.parking.x=1.2;kp.parking.y=5.4;kp.parking.hd=Math.toRadians(125);kp.parking.steer=-.8;kp.parking.pedal=-.4;kp.dragX=500;kp.dragY=600;kp.dragNowX=420;kp.dragNowY=660;kp.values.put("좌 방향지시등",1.0);states.put("park_play",kp);
        Games kd=parked(dir,0);kd.model=mesh;kd.parking.start();kd.parking.x=.06;kd.parking.y=2.6;kd.parking.hd=Math.toRadians(91.5);for(int i=0;i<90;i++)kd.frame(Games.PARK,1000,1/60.0);states.put("park_done",kd);
        Games ko=parked(dir,0);ko.model=mesh;ko.parking.start();ko.parking.pedal=1;for(int i=0;i<60*20&&ko.parking.state==com.i30pd.seconddisplay.ParkGame.PLAY;i++)ko.parking.advance(1/60.0);states.put("park_over",ko);
        check(kd.parking.state==com.i30pd.seconddisplay.ParkGame.DONE&&kd.parkBest,"park done, a best");
        check(done.lap.state==LapGame.DONE&&done.place==0,"the bot's lap is the new record: "+done.place);
        check(over.lap.state==LapGame.OVER,"over");
        int shots=0;
        for(int[] z:SIZES){int w=z[0],h=z[1];boolean port=h>w;
            for(Map.Entry<String,Games> e:states.entrySet()){
                Games g=e.getValue();boolean lap=e.getKey().startsWith("lap"),cone=e.getKey().startsWith("cones"),pit=e.getKey().startsWith("pit"),park=e.getKey().startsWith("park");long at=lap||cone||pit||park?1000:e.getKey().equals("smooth_drive")?driveAt:e.getKey().equals("smooth_stop")?sn:e.getKey().equals("smooth_result")?en:0;
                BufferedImage img=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);java.awt.Graphics2D gr=img.createGraphics();
                gr.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,java.awt.RenderingHints.VALUE_ANTIALIAS_ON);gr.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING,java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                android.graphics.Canvas c=new android.graphics.Canvas(gr);
                float bar=PhoneBar.px(w,h,DP,0);
                c.save();c.translate(0,bar);GameView v=new GameView();int game=park?Games.PARK:pit?Games.PIT:cone?Games.CONES:lap?Games.LAP:Games.SMOOTH;
                if(e.getKey().equals("cones_play")){g.coneWant=true;g.coneSteer=0;for(long f=1000;f<7000;f+=50){g.feed(line(0,0,0,0,800,0,0),false,f,0);if(f>5500)g.coneSteer=1;
                    v.draw(new android.graphics.Canvas(new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB).createGraphics()),g,game,w,Math.round(h-bar),q,car,prof,f);}
                    at=7000;check(g.conesPlaying,"cones: a run under way after the countdown");}
                v.draw(c,g,game,w,Math.round(h-bar),q,car,prof,at);c.restore();
                PhoneBar.Info in=new PhoneBar.Info();in.link=0;in.method="블루투스";in.quality=4;in.hz=10;in.ms=30;in.speed=lap?0:e.getKey().equals("smooth_drive")?62:0;in.gear=lap?"P":"D4";in.clock="23:58";in.page=Games.NAMES[game];in.logo=true;
                PhoneBar.draw(c,w,h,DP,0,0,0,in,1000);
                edges(img,Math.round(bar),e.getKey()+" "+w+"x"+h);
                if((lap&&!g.playing())||(cone&&!g.conesPlaying)||(pit&&g.pit.state!=com.i30pd.seconddisplay.PitGame.PLAY)||(park&&g.parking.state!=com.i30pd.seconddisplay.ParkGame.PLAY))for(float[] b:g.btn)if(b!=null)check(b[0]>=0&&b[1]>=0&&b[2]<=w&&b[3]<=h-bar+1,e.getKey()+": tap area inside the page");
                if(out!=null)javax.imageio.ImageIO.write(img,"png",new java.io.File(out,(port?"port_":"land_")+e.getKey()+"_"+w+"x"+h+".png"));
                shots++;}
        }
        hudOff();
        System.out.println("PASS PhoneGamesRenderTest ("+shots+" pictures)");
    }
    static Map<String,Double> line(double kmh,double sel,double gear,double park,double rpm,double brake,double lat){
        Map<String,Double> m=new HashMap<String,Double>();m.put("차량 속도",kmh);m.put("변속 레버",sel);m.put("EMS 기어",gear);m.put("주차 브레이크",park);m.put("엔진 회전수",rpm);
        m.put("횡가속",lat);m.put("종가속",0.02);m.put("브레이크 압력",brake);m.put("가속 페달",15.0);return m;
    }
    static Games parked(java.io.File dir,int track)throws Exception{
        Games g=new Games(java.nio.file.Files.createTempDirectory("lap").toFile());g.feed(line(0,0,0,0,800,0,0),false,1000,0);g.lap.select(track);return g;
    }
    static float[] lapOnce(LapGame L){L.start();bot(L,200*60);float[] r=L.run();L.reset();return r;}
    static void bot(LapGame g,int steps){
        for(int i=0;i<steps&&(g.state==LapGame.PLAY||g.state==LapGame.COUNT);i++){
            double[] q=g.near(g.x,g.y),a=g.point(q[0]+45);double d=Math.atan2(a[1]-g.y,a[0]-g.x)-g.hd;
            while(d>Math.PI)d-=2*Math.PI;while(d<-Math.PI)d+=2*Math.PI;g.steer=d>.06?-1:d<-.06?1:0;g.advance(1/60.0);}
    }
    /** Every edge band of the page (under the bar) has something drawn in it: no empty strip down a side. */
    static void edges(BufferedImage img,int top,String at){
        int w=img.getWidth(),h=img.getHeight(),band=Math.max(4,Math.min(w,h)/40);
        int[][] boxes={{0,top,band,h},{w-band,top,w,h},{0,top,w,top+band},{0,h-band,w,h}};String[] names={"left","right","top","bottom"};
        for(int k=0;k<4;k++){int[] b=boxes[k];int lit=0,all=0;
            for(int y=b[1];y<b[3];y+=2)for(int x=b[0];x<b[2];x+=2){all++;if((img.getRGB(x,y)&0xffffff)!=0)lit++;}
            check(lit>all/50,at+": "+names[k]+" edge empty ("+lit+"/"+all+")");}
    }
    /** The scene with the HUD off draws no SCORE / LV text: the top-left HUD corner of the Arcade view is the sky. */
    static void hudOff(){
        Telemetry car=new Telemetry();long t=5000;car.tm(0,3000,true,t);car.tm(7,80,true,t);car.tm(8,4,true,t);car.tm(Telemetry.GEAR_SELECTOR,3,true,t);
        PixelCluster on=new PixelCluster(true),off=new PixelCluster(true);off.hud=false;
        BufferedImage a=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB),b=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);
        on.frame(new android.graphics.Canvas(a.createGraphics()),car.snapshot(t),car,null,VehicleProfile.PETROL_DCT,t,null);
        off.frame(new android.graphics.Canvas(b.createGraphics()),car.snapshot(t),car,null,VehicleProfile.PETROL_DCT,t,null);
        int diff=0;for(int y=60;y<160;y++)for(int x=10;x<300;x++)if(a.getRGB(x,y)!=b.getRGB(x,y))diff++;
        check(diff>500,"the HUD (LV / EXP / HP) is gone with hud off: "+diff+" px differ");
        int same=0,n=0;for(int y=220;y<400;y+=3)for(int x=300;x<500;x+=3){n++;if(a.getRGB(x,y)==b.getRGB(x,y))same++;}
        check(same>n*9/10,"the road and the car are the same: "+same+"/"+n);
    }
}
