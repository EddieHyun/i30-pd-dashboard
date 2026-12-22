package com.veloster.vehicle;

import android.graphics.Canvas;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.FileInputStream;
import java.util.zip.GZIPInputStream;

/** 그리기 비용: 움직이는 호 (from upstream 760eed8f tests/test_frame_cost.py, 2026-12-22). Android 4.2 bakes every drawArc
 *  with a new size, start or sweep into a texture on the UI thread and keeps about 1 MB of them (least recently used out
 *  first). An arc whose end follows a reading was a new texture almost every frame. This plays our car's real full-throttle
 *  pull (tests/drive/pull_1202) through CarEngine and draws every PitRenderer screen at each tick, each screen with its own
 *  1 MB cache stand-in, and counts the area of arcs baked a frame. Values moving, as on the road; the canvas clipped to
 *  nothing (the counts do not depend on pixels). Fails when a screen bakes more than MAX_KPX a frame.
 *    -Dcost.print=true prints every screen (and look). */
public final class FrameCostTest {
    /** Thousand pixels of arcs baked a frame, at most, on any screen (after 760eed8f the moving arcs are lines; what is
     *  left is fixed arcs baked once and 냉간·redline arcs that move with the profile). */
    static final float MAX_KPX=20;
    static final long CACHE=1<<20;

    static final class Lru extends java.util.LinkedHashMap<String,Long>{
        long held;Lru(){super(64,.75f,true);}
        boolean hit(String k,long size){
            if(get(k)!=null)return true;
            put(k,size);held+=size;
            for(java.util.Iterator<Long> i=values().iterator();held>CACHE&&i.hasNext();){held-=i.next();i.remove();}
            return false;
        }
    }
    static Lru lru;static long baked;static int bakes;

    public static void main(String[] a)throws Exception{
        java.util.List<long[]> times=new java.util.ArrayList<long[]>();java.util.List<byte[][]> blocks=new java.util.ArrayList<byte[][]>();
        DataInputStream in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(new FileInputStream("tests/drive/pull_1202.hscb.gz"))));
        try{byte[] h=new byte[6];in.readFully(h);
            while(true){long t;try{t=in.readInt()&0xffffffffL;}catch(EOFException e){break;}
                int n=in.readUnsignedByte();byte[][] b=new byte[n][];
                for(int k=0;k<n;k++){int f=in.readUnsignedByte(),s=in.readUnsignedByte();b[k]=new byte[s+1];b[k][0]=(byte)f;in.readFully(b[k],1,s);}
                times.add(new long[]{t});blocks.add(b);}}
        finally{in.close();}
        // the screens: every PitRenderer page, RPM and 부스트 in each look
        java.util.List<int[]> shots=new java.util.ArrayList<int[]>();
        for(int s=0;s<ClusterPicker.COUNT;s++){
            if(!ClusterPicker.has(s)||s==ClusterPicker.CAR3D||s==ClusterPicker.NEON_DRIVE||s==ClusterPicker.OVERVIEW||s==ClusterPicker.GRAPHS||s==ClusterPicker.F1)continue;
            if(s==ClusterPicker.TACHO)for(int l=0;l<TachoCluster.COUNT;l++)shots.add(new int[]{s,l});
            else if(s==ClusterPicker.BOOST){for(int l=0;l<12;l+=2)if(l!=4)shots.add(new int[]{s,l});}
            else shots.add(new int[]{s,-1});
        }
        PitRenderer[] r=new PitRenderer[shots.size()];Lru[] caches=new Lru[r.length];long[] area=new long[r.length];int[] count=new int[r.length];
        for(int i=0;i<r.length;i++){int s=shots.get(i)[0];r[i]=new PitRenderer();caches[i]=new Lru();
            if(s==ClusterPicker.GAUGES)r[i].setGaugeLayout(new GaugeLayout());else{r[i].setSymmetric(true);r[i].setPage(ClusterPicker.page(s));}}
        Graphics2D g=new BufferedImage(8,8,BufferedImage.TYPE_INT_RGB).createGraphics();g.setClip(0,0,0,0);
        Canvas c=new Canvas(g);
        Canvas.arcHook=q->{long size=(long)((q[0]+q[4]+2)*(q[1]+q[4]+2));
            if(!lru.hit(q[0]+","+q[1]+","+q[2]+","+q[3]+","+q[4],size)){baked+=size;bakes++;}};
        Telemetry m=new Telemetry();long last=Long.MIN_VALUE/2;int frames=0;boolean print=Boolean.getBoolean("cost.print");
        for(int b=0;b<blocks.size();b++){long t=times.get(b)[0];
            for(byte[] f:blocks.get(b))m.hscanPd(0xc7,f[0]&255,java.util.Arrays.copyOfRange(f,1,f.length),t);
            if(t-last<CarEngine.Pace.MIN_GAP_MS)continue;last=t;
            CarEngine.step(m,t,0,0,ClusterPicker.TACHO,new int[]{1,1,1});
            boolean warm=frames++<20;   // the first frames bake the fixed arcs once
            for(int i=0;i<r.length;i++){
                int[] sh=shots.get(i);if(sh[1]>=0){if(sh[0]==ClusterPicker.TACHO)TachoCluster.style=sh[1];else PitRenderer.look(sh[0],sh[1]);}
                lru=caches[i];baked=0;bakes=0;
                r[i].draw(c,800,480,false,m,t,0,false,null);
                if(!warm){area[i]+=baked;count[i]+=bakes;}
            }
        }
        Canvas.arcHook=null;TachoCluster.style=0;PitRenderer.look(ClusterPicker.BOOST,0);
        int n=frames-20;StringBuilder bad=new StringBuilder();
        for(int i=0;i<r.length;i++){
            int[] sh=shots.get(i);float kpx=area[i]/1000f/n;String what=ClusterPicker.NAMES[sh[0]]+(sh[1]>=0?" look "+sh[1]:"");
            if(print||kpx>MAX_KPX)System.out.printf(java.util.Locale.US,"%-16s arcs baked %.2f a frame, %.1f kpx a frame%n",what,count[i]/(float)n,kpx);
            if(kpx>MAX_KPX)bad.append(" ").append(what);
        }
        if(bad.length()>0)throw new AssertionError("arcs baked over "+MAX_KPX+" kpx a frame:"+bad);
        System.out.println("FrameCostTest PASS ("+r.length+" screens x "+n+" frames of a real pull)");
    }
}
