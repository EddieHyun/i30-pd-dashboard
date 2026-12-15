package com.veloster.vehicle;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * 부스트 screen (38, BoostCluster) captures: a real hscan log, then a full-throttle pull in 3rd drawn frame by frame (80 ms,
 * as hscan sends) so the trail, the glide and this drive's peak (1.29 bar @ 4,610 rpm, the owner's mapped car) are real.
 * Usage: BoostPreview <log> <out dir> [variant ...]
 */
public final class BoostPreview {
    static List<String> raw;static Telemetry lastModel;static long lastAt;static PitRenderer lastR;
    /** The last frame again at k phone px per car px, as the phone's portrait draws it (a Picture scaled, the still parts drawn). */
    static BufferedImage hires(float k){
        PitRenderer.lookOverlay(true);BufferedImage img=new BufferedImage(Math.round(800*k),Math.round(480*k),BufferedImage.TYPE_INT_RGB);
        android.graphics.Canvas c=new android.graphics.Canvas(img.createGraphics());c.scale(k,k);lastR.draw(c,800,480,false,lastModel,lastAt,0,false,null);
        PitRenderer.lookOverlay(false);return img;
    }
    /** Boost of the owner's mapped car along a pull, bar: spools from 2,000, 1.29 at 4,610, tapers to 1.05 by 6,000. */
    static float boostAt(float rpm){
        if(rpm<2000)return -0.05f+0.05f*(rpm-1500)/500;   // the PD signal: about -0.02 at idle, no vacuum
        if(rpm<3300)return 1.22f*(float)Math.sin(Math.PI/2*(rpm-2000)/1300);
        if(rpm<=4610)return 1.22f+0.07f*(rpm-3300)/1310;
        return Math.max(1.05f,1.29f-0.24f*(rpm-4610)/1390);
    }
    public static void main(String[] a)throws Exception{
        raw=new ArrayList<>();
        for(String line:Files.readAllLines(new File(a[0]).toPath(),StandardCharsets.UTF_8))if(line.startsWith("RAW "))raw.add(line.substring(4).replace(" ","").trim());
        File out=new File(a[1]);out.mkdirs();
        String[] themes={"n","red","emerald","amber"};
        if(a.length>2&&a[2].equals("all")){   // every look: B1, G1, G3-G5 (the gauges, G2 dropped), B2 (the graph); N, red, cruising, the phone both ways
            int[] looks={0,2,6,8,10,1};String[] names={"B1","G1","G3","G4","G5","B2"};
            for(int k=0;k<looks.length;k++){BoostCluster.style=looks[k];String n=(k+1)+"_"+names[k];
                Theme.select("red");ImageIO.write(pull(5050,true),"png",new File(out,n+"_red.png"));
                Theme.select("n");ImageIO.write(pull(1650,false),"png",new File(out,n+"_cruise.png"));
                BufferedImage car=pull(5050,true);ImageIO.write(car,"png",new File(out,n+".png"));
                TrainPreview.phoneOf(out,"phone_port_"+n,hires(2.6f),1080,2200,true,lastModel,ClusterPicker.BOOST);
                TrainPreview.phoneOf(out,"phone_port169_"+n,hires(2.6f),1080,1794,true,lastModel,ClusterPicker.BOOST);
                TrainPreview.phoneOf(out,"phone_land_"+n,car,2400,920,false,lastModel,ClusterPicker.BOOST);}
            BoostCluster.style=0;return;}
        for(int v=0;v<2;v++){BoostCluster.style=v;String n="B"+(v+1);
            for(String th:themes){Theme.select(th);ImageIO.write(pull(5050,true),"png",new File(out,n+(th.equals("n")?"":"_"+th)+".png"));}
            Theme.select("n");ImageIO.write(pull(1650,false),"png",new File(out,n+"_cruise.png"));
            com.veloster.i18n.UiText.configure("en","en");ImageIO.write(pull(5050,true),"png",new File(out,n+"_en.png"));com.veloster.i18n.UiText.configure("ko","ko");
            BufferedImage car=pull(5050,true);
            TrainPreview.phoneOf(out,"phone_port_"+n,car,1080,2200,true,lastModel,ClusterPicker.BOOST);
            TrainPreview.phoneOf(out,"phone_land_"+n,car,2400,920,false,lastModel,ClusterPicker.BOOST);}
        BoostCluster.style=0;
    }
    /** A drive to the frame at rpm `end` (pulling: full throttle in 3rd from 2,000; else gentle cruising), drawn every 80 ms. */
    static BufferedImage pull(float end,boolean pulling){
        Telemetry m=new Telemetry();long t=1_000_000;int last=raw.size()*2/3;
        for(int n=0;n<=last;n++){t=1_000_000+n*80L;TabsPreview.feed(m,raw.get(n),t);}
        DriveStats ds=CarEngine.stats;ds.maxBoost=ds.maxBoostRpm=Float.NaN;java.util.Arrays.fill(ds.boostByRpm,Float.NaN);
        PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(ClusterPicker.BOOST));
        BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);
        // earlier in the drive: the pull that set the peak
        float rpm=2000;
        for(;rpm<6000;rpm+=58){t+=80;put(m,t,rpm,100,boostAt(rpm));}
        for(int i=0;i<40;i++){t+=80;rpm=Math.max(1600,rpm-120);put(m,t,rpm,10,-0.04f);}
        if(pulling)for(rpm=2000;rpm<=end;rpm+=60){t+=80;put(m,t,rpm,100,boostAt(rpm)*0.95f);r.draw(new android.graphics.Canvas(img.createGraphics()),800,480,false,m,t,0,false,null);}
        else for(int i=0;i<40;i++){t+=80;rpm=end+40*(float)Math.sin(i/5f);put(m,t,rpm,18,-0.02f+0.03f*(float)Math.sin(i/3f));r.draw(new android.graphics.Canvas(img.createGraphics()),800,480,false,m,t,0,false,null);}
        r.draw(new android.graphics.Canvas(img.createGraphics()),800,480,false,m,t+40,0,false,null);
        lastModel=m;lastAt=t+40;lastR=r;return img;
    }
    static void put(Telemetry m,long t,float rpm,float pedal,float boost){
        float kmh=rpm/68f;
        float[][] v={{0,rpm},{7,kmh},{8,3},{Telemetry.GEAR_SELECTOR,3},{9,pedal},{Telemetry.BOOST,boost},{Telemetry.THROTTLE_POS,pedal>90?99:pedal*0.9f},
            {Telemetry.ENGINE_LOAD,pedal>90?Math.min(100,62+boost*30):22},{Telemetry.INTAKE,pedal>90?41:33},{Telemetry.AMBIENT,12},{Telemetry.SPARK,pedal>90?4.5f:22}};
        for(float[] x:v)m.tm((int)x[0],x[1],true,t);
        CarEngine.stats.update(t,kmh,t,rpm,boost,0,0.3f,t,90,pedal);
    }
}
