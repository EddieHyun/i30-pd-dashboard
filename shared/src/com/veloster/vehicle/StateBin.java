package com.veloster.vehicle;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** 바뀐 값만 바이너리 (speed_data 12-20): the state line to a phone that asked for it ({"cmd":"sbin","on":1} on connecting,
 *  CarOutlet.command) as a small binary frame with only what changed since the last one it got. The 12-20 audit: a state line
 *  is ~578 B of JSON with ~4.5 of its 89 values changed; this frame is ~30 B. The same state lines go out at the same moments
 *  (CarOutlet.stream); a link that drops and comes back starts with a full frame (a new Enc each connection). An older phone
 *  never asks and gets JSON; an older car ignores the command, so the phone takes JSON as before. The Pi's reader never asks.
 *
 *  Frame: MARK, u16 body length (big-endian), body. A text line never starts with MARK (they start with '{').
 *  Body: u8 flags (1 = full), seq and at (full: 8 bytes each; else varint seq step, zigzag varint at step), u8 header mask
 *  (1 fuel, 2 trans: u8 length + ASCII; 4 shift: u8; 8 leds: varint; 16 downs: zigzag; 32 ss: float; 64 why: varint), then
 *  u8 count and count x (u8 slot, float big-endian; NaN = null). A full frame carries every slot.
 *  The phone turns a frame back into the very JSON line (Dec.line) so its parsing, drive files and replays stay as they were. */
public final class StateBin {
    private StateBin(){}
    public static final int MARK=0x01;
    private static final int NULL_BITS=0x7fc00000;

    /** The car's side, one per connection (CarOutlet.stream's writer thread). */
    public static final class Enc {
        private int[] v;private long seq,at;private String fuel,trans;private boolean shift;private int leds,downs,why;private float ss;
        private byte[] buf=new byte[1024];private int n;
        /** Full frames and delta frames sent, and their bytes (the outlet's link line). */
        public long frames,bytes;
        /** The frame for s into this encoder's buffer; its length (bytes()). */
        int fill(CarEngine.CarState s){
            int len=s.samples.length;boolean full=v==null||v.length!=len;if(full)v=new int[len];
            n=3;put(full?1:0);
            if(full){long8(s.seq);long8(s.at);}else{varint(s.seq-seq);varint(zig(s.at-at));}
            String fu=String.valueOf(s.profile.fuel),tr=String.valueOf(s.profile.trans);float sc=Telemetry.speedScale;
            int mask=(full||!fu.equals(fuel)?1:0)|(full||!tr.equals(trans)?2:0)|(full||s.cue.shift!=shift?4:0)|(full||s.cue.leds!=leds?8:0)
                |(full||s.downs!=downs?16:0)|(full||Float.floatToIntBits(sc)!=Float.floatToIntBits(ss)?32:0)|(full||s.why!=why?64:0);
            put(mask);
            if((mask&1)!=0)str(fu);if((mask&2)!=0)str(tr);if((mask&4)!=0)put(s.cue.shift?1:0);if((mask&8)!=0)varint(s.cue.leds);
            if((mask&16)!=0)varint(zig(s.downs));if((mask&32)!=0)int4(Float.floatToIntBits(sc));if((mask&64)!=0)varint(s.why);
            seq=s.seq;at=s.at;fuel=fu;trans=tr;shift=s.cue.shift;leds=s.cue.leds;downs=s.downs;ss=sc;why=s.why;
            int countAt=n;put(0);int count=0;
            for(int i=0;i<len;i++){Telemetry.Sample x=s.samples[i];
                int b=x==null||!x.valid||Float.isNaN(x.value)||Float.isInfinite(x.value)?NULL_BITS:Float.floatToIntBits(Telemetry.displayValue(i,x.value));
                if(!full&&b==v[i])continue;v[i]=b;put(i);int4(b);count++;}
            buf[countAt]=(byte)count;
            int body=n-3;buf[0]=(byte)MARK;buf[1]=(byte)(body>>8);buf[2]=(byte)body;
            frames++;bytes+=n;return n;
        }
        byte[] bytes(){return buf;}
        /** The next frame is a full one (the phone switched to binary again after JSON lines). */
        public void reset(){v=null;}
        public void send(OutputStream out,CarEngine.CarState s)throws IOException{int k=fill(s);synchronized(out){out.write(buf,0,k);out.flush();}}
        private void room(int k){if(n+k>buf.length)buf=java.util.Arrays.copyOf(buf,Math.max(buf.length*2,n+k));}
        private void put(int b){room(1);buf[n++]=(byte)b;}
        private void int4(int b){room(4);buf[n++]=(byte)(b>>24);buf[n++]=(byte)(b>>16);buf[n++]=(byte)(b>>8);buf[n++]=(byte)b;}
        private void long8(long b){int4((int)(b>>32));int4((int)b);}
        private void varint(long u){room(10);while((u&~0x7fL)!=0){buf[n++]=(byte)((u&0x7f)|0x80);u>>>=7;}buf[n++]=(byte)u;}
        private void str(String s){int k=Math.min(255,s.length());put(k);for(int i=0;i<k;i++)put(s.charAt(i)&0x7f);}
        private static long zig(long x){return (x<<1)^(x>>63);}
    }

    /** The phone's side, one per connection: frames back to the car's JSON state line. */
    public static final class Dec {
        private float[] v;private long seq,at;private String fuel="",trans="";private boolean shift;private int leds,downs,why;private float ss=1;
        private int p;private byte[] d;
        /** Frames taken; false until a full one came (a delta before it is dropped). */
        public long frames;public boolean ready;
        /** The JSON line for this body, or null (a delta before any full frame, a broken frame). */
        public String line(byte[] body,int len){
            d=body;p=0;
            try{
                boolean full=(u8()&1)!=0;
                if(full){seq=long8();at=long8();}else{if(!ready)return null;seq+=varint();at+=unzig(varint());}
                int mask=u8();
                if((mask&1)!=0)fuel=str();if((mask&2)!=0)trans=str();if((mask&4)!=0)shift=u8()!=0;if((mask&8)!=0)leds=(int)varint();
                if((mask&16)!=0)downs=(int)unzig(varint());if((mask&32)!=0)ss=Float.intBitsToFloat(int4());if((mask&64)!=0)why=(int)varint();
                int count=u8();
                if(full){v=new float[count];java.util.Arrays.fill(v,Float.NaN);}
                for(int k=0;k<count;k++){int i=u8();float f=Float.intBitsToFloat(int4());if(i<v.length)v[i]=f;}
                if(p>len)return null;
                ready=true;frames++;
            }catch(ArrayIndexOutOfBoundsException e){return null;}
            StringBuilder b=new StringBuilder(640);
            b.append("{\"seq\":").append(seq).append(",\"at\":").append(at).append(",\"fuel\":\"").append(fuel).append("\",\"trans\":\"").append(trans)
                .append("\",\"shift\":").append(shift).append(",\"leds\":").append(leds).append(",\"downs\":").append(downs);
            if(ss!=1)b.append(",\"ss\":").append(ss);
            if(why!=0)b.append(",\"why\":").append(why);
            b.append(",\"v\":[");
            for(int i=0;i<v.length;i++){if(i>0)b.append(',');if(Float.isNaN(v[i]))b.append("null");else b.append(v[i]);}
            return b.append("]}").toString();
        }
        private int u8(){return d[p++]&255;}
        private int int4(){return (u8()<<24)|(u8()<<16)|(u8()<<8)|u8();}
        private long long8(){return ((long)int4()<<32)|(int4()&0xffffffffL);}
        private long varint(){long u=0;for(int s=0;s<64;s+=7){int b=u8();u|=(long)(b&0x7f)<<s;if((b&0x80)==0)return u;}return u;}
        private String str(){int k=u8();StringBuilder b=new StringBuilder(k);for(int i=0;i<k;i++)b.append((char)u8());return b.toString();}
        private static long unzig(long u){return (u>>>1)^-(u&1);}
    }

    /** The next line from the car: a text line as Frame.readLine gives it (over max chars: ""), or a binary frame turned into its
     *  JSON line by dec ("" when it gave none). in: buffered. Null at the end of the stream. */
    public static String read(InputStream in,java.io.ByteArrayOutputStream buf,int max,Dec dec)throws IOException{
        int c=in.read();if(c<0)return null;
        if(c==MARK){int hi=in.read(),lo=in.read();if(lo<0)return null;int len=hi<<8|lo;byte[] body=new byte[len];
            for(int g=0,k;g<len;g+=k)if((k=in.read(body,g,len-g))<0)return null;
            String l=dec.line(body,len);return l==null?"":l;}
        buf.reset();boolean over=false;
        for(;c>=0;c=in.read()){if(c=='\n')return over?"":buf.toString("UTF-8");if(c=='\r')continue;if(buf.size()<max)buf.write(c);else over=true;}
        return buf.size()>0&&!over?buf.toString("UTF-8"):null;
    }
    /** What the phone sends on connecting: binary state frames from here on, please. */
    public static final String ASK="{\"cmd\":\"sbin\",\"on\":1}";
}
