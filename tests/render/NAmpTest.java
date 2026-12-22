package com.veloster.vehicle;

import android.graphics.Canvas;
import java.awt.image.BufferedImage;

/** N앰프 (39, from upstream e06f4977): draws with and without music, a spectrum fed by hand (no sound: the Visualizer
 *  is not run here), the PD's values on the sliders (ECU oil, computed power and torque); the transport keys give
 *  VehicleDash a command; trim() lets go of the face and the queue. -Damp.dump=DIR writes the pictures. */
public final class NAmpTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args)throws Exception{
        final int A=ClusterPicker.NAMP;
        check(A==39&&ClusterPicker.has(A)&&!ClusterPicker.own(A)&&ClusterPicker.NAMES[A].equals("N앰프"),"N앰프: 39, a dashboard");
        PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(A));
        check(r.ampShown(),"shown on its page");
        Telemetry m=new Telemetry();long t=5_000;
        float[][] v={{0,4200},{7,96},{9,62},{10,4},{Telemetry.BOOST,.8f},{Telemetry.OIL_ECU,104},{2,91},{Telemetry.INTAKE,33},
            {Telemetry.TPMS_FL,34},{Telemetry.TPMS_FR,34},{Telemetry.TPMS_RL,33},{Telemetry.TPMS_RR,33},{Telemetry.TCS,0},{Telemetry.ESC,0},{Telemetry.ABS,0}};
        for(float[] x:v)m.tm((int)x[0],x[1],true,t);
        BufferedImage empty=draw(r,m,t,null);
        MediaState ms=new MediaState();ms.mode(0x36);ms.update(1,true,"해안도로의 밤",true,"Moonbird",true,64000,true,200000,false,t-500);ms.playback(1,1);
        MediaState.Snapshot song=ms.snapshot(t);
        check("Bluetooth".equals(song.source),"a Bluetooth track");
        draw(r,m,t,song);
        check(r.amp.session()==13,"playing over Bluetooth: its session ("+r.amp.session()+")");
        AmpSpectrum s=new AmpSpectrum(13);byte[] fft=new byte[1024],wave=new byte[1024];
        for(int k=2;k<fft.length;k+=2){int bin=k/2;fft[k]=(byte)Math.max(0,Math.min(127,120-bin/3));fft[k+1]=(byte)(bin%7*9);}
        for(int k=0;k<wave.length;k++)wave[k]=(byte)(128+90*Math.sin(k/9.0));
        s.accept(fft,wave,44100,t);r.amp.spectrum=s;r.amp.next=new String[]{"Moonbird - 터널 끝","Moonbird - 휴게소 새벽","Moonbird - 마지막 출구"};
        BufferedImage full=draw(r,m,t+40,song);
        check(r.amp.rate==44100,"the spectrum reaches the face");
        check(differ(empty,full)>5000,"music, spectrum and the queue show");
        check(r.clusterTap(205,228)&&NAmpCluster.consume()==1,"the next key: a next-track command");
        check(r.clusterTap(40,228)&&NAmpCluster.consume()==-1&&NAmpCluster.consume()==NAmpCluster.NONE,"previous, then nothing left");
        check(r.clusterTap(400,165),"EQ key");BufferedImage spectrum=draw(r,m,t+80,song);
        check(r.clusterTap(400,165),"EQ again");
        check(r.clusterTap(690,445)&&r.clusterTap(690,445),"the TPMS key, then its temperatures");draw(r,m,t+120,song);
        String dump=System.getProperty("amp.dump");
        if(dump!=null){write(empty,dump,"namp_empty.png");write(full,dump,"namp_playing.png");write(spectrum,dump,"namp_spectrum.png");}
        r.trim();check(r.amp.spectrum==null&&r.amp.next==null,"trim drops the spectrum and the queue");
        draw(r,m,t+200,song);
        System.out.println("NAmpTest PASS");
    }
    static BufferedImage draw(PitRenderer r,Telemetry m,long now,MediaState.Snapshot song){
        BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);
        r.draw(new Canvas(img.createGraphics()),800,480,false,m,now,0,false,song);
        return img;
    }
    static int differ(BufferedImage a,BufferedImage b){int n=0;for(int y=0;y<480;y++)for(int x=0;x<800;x++)if(a.getRGB(x,y)!=b.getRGB(x,y))n++;return n;}
    static void write(BufferedImage i,String dir,String name)throws java.io.IOException{javax.imageio.ImageIO.write(i,"png",new java.io.File(dir,name));}
}
