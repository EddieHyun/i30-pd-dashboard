package com.veloster.vehicle;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** 데이터 엔진 5단계: what comes into the engine (VehicleDash's entry points: micom callbacks, hscan, OBD, tm_hscan), written as
 *  it arrives, so a drive can be played back into a Telemetry and CarEngine's tick (host tests, the emulator) and give the same
 *  judging. Off unless /sdcard/i30pd_engine_rec exists when the tick starts (VehicleDash.engine); then
 *  /sdcard/i30pd_engine_in.bin, the one before kept as .1.bin, each up to MAX bytes.
 *  Record: long t (elapsedRealtime), byte kind, int a, int b, byte nf, nf floats, short len, len bytes (big-endian). */
public final class InputLog {
    private InputLog(){}
    public static final int CLEAR=1,RPM=2,OBSERVED=3,TEMPS=4,GFORCE=5,WHEELS=6,REAR=7,UNITS=8,SPEED=9,ADDITIONAL=10,JSN=11,PD=12,OBD=13,TM=14,BEGIN=15,COMPUTED=16;
    public static final long MAX=8L<<20;
    private static volatile DataOutputStream out;private static long size;
    /** Every record goes to o until close (null: off). The caller rotates when full() says so. */
    public static synchronized void open(OutputStream o){close();out=o==null?null:new DataOutputStream(new java.io.BufferedOutputStream(o,1<<16));size=0;}
    public static synchronized void close(){DataOutputStream o=out;out=null;if(o!=null)try{o.close();}catch(IOException e){/* the card went away */}}
    public static boolean on(){return out!=null;}
    public static synchronized boolean full(){return size>=MAX;}
    public static void put(long t,int kind,int a,int b,float[] f,byte[] d){
        if(out==null)return;   // off: one volatile read on the callers' threads
        synchronized(InputLog.class){DataOutputStream o=out;if(o==null)return;
            try{o.writeLong(t);o.writeByte(kind);o.writeInt(a);o.writeInt(b);int nf=f==null?0:f.length;o.writeByte(nf);for(int i=0;i<nf;i++)o.writeFloat(f[i]);
                int n=d==null?-1:d.length;o.writeShort(n);if(n>0)o.write(d);size+=24+nf*4+Math.max(0,n);}
            catch(IOException e){out=null;}}   // stop quietly: the drive goes on without a log
    }
    /** One record read back. */
    public static final class Rec{public long t;public int kind,a,b;public float[] f;public byte[] d;}
    /** The next record, or null at the end (a cut-off last record counts as the end). */
    public static Rec read(DataInputStream in)throws IOException{
        Rec r=new Rec();
        try{r.t=in.readLong();r.kind=in.readByte();r.a=in.readInt();r.b=in.readInt();r.f=new float[in.readByte()];for(int i=0;i<r.f.length;i++)r.f[i]=in.readFloat();
            int n=in.readShort();if(n>=0){r.d=new byte[n];in.readFully(r.d);}}
        catch(EOFException e){return null;}
        return r;
    }
    /** The record into m, as VehicleDash's entry point did with it. */
    public static void apply(Rec r,Telemetry m){
        switch(r.kind){
            case CLEAR:m.clear();break;
            case RPM:m.rpm(r.d,r.t);break;
            case OBSERVED:m.calculateObserved(r.t);break;
            case TEMPS:m.temperatures(r.d,r.t);break;
            case GFORCE:m.gforce(r.d,r.t);break;
            case WHEELS:m.wheels(r.d,r.t);break;
            case REAR:m.rearView(r.a);break;
            case UNITS:m.units(r.d,r.t);break;
            case SPEED:m.speed(r.a,r.t);break;
            case ADDITIONAL:m.additional(r.d,r.t);break;
            case JSN:m.hscanJsn(r.a,r.b,r.d,r.t);break;
            case PD:m.hscanPd(r.a,r.b,r.d,r.t);break;
            case OBD:m.obd(r.a,r.d,r.t);break;
            case TM:m.tm(r.a,r.f[0],r.b!=0,r.t);break;
            case BEGIN:m.beginComputed(r.f[0],r.f[1],r.f[2],r.f[3],r.f[4],r.f[5]);break;
            case COMPUTED:m.computed(r.f[0],r.f[1],r.f[2]);break;
            default:break;   // a newer kind: skipped
        }
    }
    /** Plays a log into m with CarEngine's tick every TICK_MS of its own time (the app's settings: target 0, no downshift sounds). */
    public static int replay(InputStream in,Telemetry m,int screen)throws IOException{
        DataInputStream d=new DataInputStream(new java.io.BufferedInputStream(in));long next=Long.MIN_VALUE;int n=0;int[] downs={-1,-1,-1};
        for(Rec r;(r=read(d))!=null;n++){
            if(next==Long.MIN_VALUE)next=r.t;
            while(r.t>=next){CarEngine.step(m,next,0,0,screen,downs);next+=CarEngine.TICK_MS;}
            apply(r,m);
        }
        return n;
    }
}
