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
        int places=clear(android.graphics.Typeface.DEFAULT_BOLD)+clear(chakra())+clear(android.graphics.Typeface.createFromFile("fontpack/fonts/NanumSquareNeo-cBd.ttf"));   // the car's figures, a phone's, the widest of the font pack
        // without a value no needle; with one, the needle's ink left of the scale's figures
        PitRenderer.look(G,TripleCluster.WHITE);
        check(count(draw(G,false,1),0xffff4a2a)==0&&count(draw(G,true,1),0xffff4a2a)>300,"the needle only with a value");
        PitRenderer.look(G,0);
        PitRenderer.look(R,4);long rainbow=ops(R);PitRenderer.look(R,8);check(PitRenderer.look(R)==8&&RetroCluster.COUNT==9&&OsdSkin.RETRO.length==9,"VFD is the ninth");
        long vfd=ops(R);check(vfd<rainbow&&vfd<256,"VFD draws less than 레트로 5번: "+vfd+" / "+rainbow);draw(R,false,1);
        long three=ops(G);check(three<60,"three dials in "+three+" draws");
        PitRenderer.look(R,0);
        System.out.println("TripleGaugeTest PASS (draws: triple "+three+", VFD "+vfd+", rainbow "+rainbow+"; the needle clear of the figures at "+places+" values)");
    }
    private static android.graphics.Typeface chakra(){return android.graphics.Typeface.createFromFile("apps/dashboard/res/raw/chakra_petch_bold.ttf");}
    /** The needle, the peak mark and the warning lamp on every figure of every value's scale, and at 60 places between (owner 12-23, 12-24):
     *  the digits and 3 px round them stay as without them; the figures clear of each other and of the scale's marks. Upright phones scale the same dial. */
    static int clear(android.graphics.Typeface face){
        android.graphics.Typeface was=LambdaCluster.FACE_BOLD;LambdaCluster.FACE_BOLD=face;int n=0;final int CL=Telemetry.CLUTCH_ODD;
        for(VehicleProfile p:new VehicleProfile[]{VehicleProfile.PETROL_DCT,VehicleProfile.DIESEL_DCT})for(int s:Tiles.dials(p)){
            Tiles.picked[Tiles.TRIPLE][1]=s;TripleCluster t=new TripleCluster();Peaks.clear();BufferedImage none=one(t,p,new Telemetry());
            float[][] box=t.box[1];check(box.length>1,"figures on "+s);java.util.BitSet near=new java.util.BitSet();
            for(int k=0;k<box.length;k++){float[] b=box[k];
                for(int i=0;i<4;i++)check(Math.hypot(b[i%2*2],b[i/2*2+1])<85,"signal "+s+": figure "+k+" inside the marks");
                for(int j=0;j<k;j++){float[] o=box[j];check(b[0]>o[2]||o[0]>b[2]||b[1]>o[3]||o[1]>b[3],"signal "+s+": figures "+k+" and "+j+" apart");}
                int ink=0;for(int y=(int)(TripleCluster.Y+b[1]);y<=TripleCluster.Y+b[3];y++)for(int x=(int)(TripleCluster.X[1]+b[0]);x<=TripleCluster.X[1]+b[2];x++)if((none.getRGB(x,y)>>16&255)>150){
                    ink++;for(int yy=-3;yy<=3;yy++)for(int xx=-3;xx<=3;xx++)if(xx*xx+yy*yy<=9)near.set((y+yy)*800+x+xx);}
                check(ink>12,"signal "+s+": digits to look for in figure "+k);}
            float lo=t.lowest(s),hi=t.highest(s),step=(hi-lo)/60,mj=TripleCluster.major(s);int a=(int)Math.ceil(lo/mj-1e-3);
            for(int i=0;i<=60+box.length;i++){float v=i<=60?lo+i*step:(a+i-61)*mj;
                Telemetry m=new Telemetry();m.tm(s==Tiles.CLUTCH?CL:s,s==0?v*1000:v,true,T);Peaks.clear();Peaks.feed(m.snapshot(T+10),T+10);
                BufferedImage img=one(t,p,m);check(i!=30||differs(none,img,new float[]{-109,-109,109,109}),"signal "+s+": a needle to look for");
                for(int q=near.nextSetBit(0);q>=0;q=near.nextSetBit(q+1))check(same(img.getRGB(q%800,q/800),none.getRGB(q%800,q/800)),"signal "+s+" at "+v+": a figure is touched at "+q%800+","+q/800+" "+Integer.toHexString(none.getRGB(q%800,q/800))+" "+Integer.toHexString(img.getRGB(q%800,q/800)));n++;}}
        Peaks.clear();Tiles.picked[Tiles.TRIPLE][1]=-1;LambdaCluster.FACE_BOLD=was;return n;
    }
    /** Drawn twice, a smoothed edge may differ by a hair. */
    private static boolean same(int a,int b){for(int i=0;i<24;i+=8)if(Math.abs((a>>i&255)-(b>>i&255))>20)return false;return true;}
    private static BufferedImage one(TripleCluster t,VehicleProfile p,Telemetry m){
        BufferedImage i=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);t.frame(new Canvas(i.createGraphics()),m.snapshot(T+40),null,null,p,T+40,null);return i;}
    /** b: px from the middle dial's centre. */
    private static boolean differs(BufferedImage a,BufferedImage o,float[] b){
        for(int y=(int)Math.floor(TripleCluster.Y+b[1]);y<=TripleCluster.Y+b[3];y++)for(int x=(int)Math.floor(TripleCluster.X[1]+b[0]);x<=TripleCluster.X[1]+b[2];x++)if(a.getRGB(x,y)!=o.getRGB(x,y))return true;
        return false;}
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
