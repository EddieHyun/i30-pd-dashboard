package com.veloster.vehicle;

import android.graphics.Canvas;
import java.awt.image.BufferedImage;

/** 트리플 게이지 (40) and 레트로's ninth, VFD (owner 12-23): the kept colour, every value with a scale drawn and without data, no
 *  track-change card, the figures and warnings live while the needle sweeps in; VFD under 레트로 5번's draw calls. */
public final class TripleGaugeTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static final long T=5_000_000;
    public static void main(String[] args){
        final int G=ClusterPicker.TRIPLE,R=ClusterPicker.RETRO8;
        check(G==40&&"triple_look".equals(PitRenderer.lookKey(G))&&java.util.Arrays.asList(CarOutlet.SYNC).contains("triple_look"),"its colour is kept and goes to the phone");
        for(int k=0;k<TripleCluster.COLOURS;k++){PitRenderer.look(G,k);check(PitRenderer.look(G)==k,"colour "+k);draw(G,true,1);}
        PitRenderer.look(G,9);check(PitRenderer.look(G)==0&&SettingsLayout.TRIPLE_COLORS.length==TripleCluster.COLOURS,"out of range: the theme's");
        check(new TripleCluster().showsMusic(),"no track-change card");
        for(VehicleProfile p:new VehicleProfile[]{VehicleProfile.PETROL_DCT,VehicleProfile.PETROL_MT,VehicleProfile.DIESEL_DCT})for(int s:Tiles.dials(p)){
            Tiles.picked[Tiles.TRIPLE][1]=s;TripleCluster t=new TripleCluster();
            for(boolean data:new boolean[]{true,false})t.frame(new Canvas(new BufferedImage(800,480,1).createGraphics()),feed(data).snapshot(T+40),null,null,p,T+40,null);}
        Tiles.picked[Tiles.TRIPLE][1]=-1;
        // without a value no needle; with one, the needle's ink left of the scale's figures
        PitRenderer.look(G,TripleCluster.WHITE);
        check(count(draw(G,false,1),0xffff4a2a)==0&&count(draw(G,true,1),0xffff4a2a)>300,"the needle only with a value");
        PitRenderer.look(G,0);
        PitRenderer.look(R,4);long rainbow=ops(R);PitRenderer.look(R,8);check(PitRenderer.look(R)==8&&RetroCluster.COUNT==9&&OsdSkin.RETRO.length==9,"VFD is the ninth");
        long vfd=ops(R);check(vfd<rainbow&&vfd<256,"VFD draws less than 레트로 5번: "+vfd+" / "+rainbow);draw(R,false,1);
        long three=ops(G);check(three<60,"three dials in "+three+" draws");
        PitRenderer.look(R,0);
        System.out.println("TripleGaugeTest PASS (draws: triple "+three+", VFD "+vfd+", rainbow "+rainbow+")");
    }
    static Telemetry feed(boolean data){
        Telemetry m=new Telemetry();if(!data)return m;
        float[][] v={{0,4850},{1,98},{2,91},{7,64},{8,3},{Telemetry.GEAR_SELECTOR,3},{9,100},{Telemetry.BOOST,1.18f},{Telemetry.INTAKE,34},{Telemetry.BAT_VOLTAGE,14.2f},{Telemetry.CLUTCH_ODD,118},{Telemetry.CLUTCH_EVEN,104},{Telemetry.CAT_TEMP,640},{Telemetry.ENGINE_LOAD,72},{Telemetry.SPARK,4}};
        for(float[] x:v)m.tm((int)x[0],x[1],true,T);return m;
    }
    static BufferedImage draw(int screen,boolean data,int times){
        PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(screen));Telemetry m=feed(data);
        BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);Canvas c=new Canvas(img.createGraphics());
        for(int i=0;i<times;i++)r.draw(c,800,480,false,m,T+40+i,0,false,null);return img;
    }
    /** Draw calls of a second frame (the still layers made). */
    static long ops(int screen){
        PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(screen));Telemetry m=feed(true);
        Canvas c=new Canvas(new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB).createGraphics());
        r.draw(c,800,480,false,m,T+40,0,false,null);long o=Canvas.ops;r.draw(c,800,480,false,m,T+41,0,false,null);return Canvas.ops-o;
    }
    static int count(BufferedImage i,int rgb){int n=0;for(int y=106;y<370;y++)for(int x=0;x<800;x++)if(i.getRGB(x,y)==rgb)n++;return n;}
}
