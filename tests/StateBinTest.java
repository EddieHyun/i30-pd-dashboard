package com.veloster.vehicle;

/** 바뀐 값만 바이너리 (speed_data 12-20): the phone's line from a frame (StateBin.Dec) is the car's JSON line (CarOutlet.json),
 *  byte for byte, over a run of random states (negative, tiny, huge, NaN, infinite, not valid, both units, speed scale, why);
 *  the first frame and the one after a reset are full; frames and text lines mix on one stream (StateBin.read); the command
 *  turns it on only for the client that asked; the frames are a fraction of the lines. */
public final class StateBinTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args)throws Exception{
        check(Telemetry.LABELS.length<=255,"slot numbers fit a byte ("+Telemetry.LABELS.length+")");
        java.util.Random r=new java.util.Random(1220);
        float[] odd={0f,-0f,Float.NaN,Float.POSITIVE_INFINITY,Float.NEGATIVE_INFINITY,1e-5f,-1e-7f,3.4e38f,1e7f,-123456.78f,0.1f,88.5f};
        StateBin.Enc enc=new StateBin.Enc();StateBin.Dec dec=new StateBin.Dec();
        java.io.ByteArrayOutputStream wire=new java.io.ByteArrayOutputStream();java.util.List<String> want=new java.util.ArrayList<String>();
        Telemetry m=new Telemetry();long t=1000,json=0,bin=0;int states=0;
        for(int round=0;round<600;round++){
            if(round%150==0){m=new Telemetry();Telemetry.speedScale=round%300==0?1:1.03f;Telemetry.setTorqueUnit(round/150%2);}
            int changes=round%50==0?Telemetry.LABELS.length:r.nextInt(8);   // a drive: a few values move each state
            for(int c=0;c<changes;c++){int i=r.nextInt(Telemetry.LABELS.length),k=r.nextInt(4);
                float v=k==1?odd[r.nextInt(odd.length)]:(r.nextFloat()-0.5f)*(float)Math.pow(10,r.nextInt(8));
                m.tm(i,v,r.nextInt(5)>0,t);}
            CarEngine.CarState s=CarEngine.tick(m,t+=r.nextInt(120),r.nextInt(3));
            if(round==300)enc.reset();
            String j=CarOutlet.json(s);int n=enc.fill(s);byte[] f=java.util.Arrays.copyOf(enc.bytes(),n);
            check(f[0]==StateBin.MARK&&((f[1]&255)<<8|(f[2]&255))==n-3,"frame head");
            String got=dec.line(java.util.Arrays.copyOfRange(f,3,n),n-3);
            check(j.equals(got),"round "+round+": the same line\n car   "+j+"\n phone "+got);
            if(round==0||round==300)check((f[3]&1)==1,"full frame first and after a reset");else check((f[3]&1)==0,"delta "+round);
            json+=j.length()+1;bin+=n;states++;
            wire.write(f);if(round%40==0){String hb="{\"hb\":"+t+"}";wire.write((hb+"\n").getBytes("UTF-8"));want.add(j);want.add(hb);}else want.add(j);
        }
        Telemetry.speedScale=1;Telemetry.setTorqueUnit(0);
        System.out.println("  "+states+" states: JSON "+json/states+" B a line, binary "+bin/states+" B a frame ("+String.format(java.util.Locale.US,"%.1f",(double)json/bin)+"x)");
        check(bin*5<json,"a frame is a fraction of a line");
        // one stream: frames and text lines in turn, read back in order (a fresh decoder: the first frame is full, round 0)
        java.io.InputStream in=new java.io.ByteArrayInputStream(wire.toByteArray());StateBin.Dec d2=new StateBin.Dec();
        java.io.ByteArrayOutputStream lb=new java.io.ByteArrayOutputStream();int k=0;String l;
        while((l=StateBin.read(in,lb,1<<20,d2))!=null){check(l.equals(want.get(k)),"stream line "+k+": "+l);k++;}
        check(k==want.size(),"every line read ("+k+"/"+want.size()+")");
        check(new StateBin.Dec().line(new byte[]{0,0,0,0},4)==null,"a delta before any full frame: nothing");
        check(new StateBin.Dec().line(new byte[]{1,0},2)==null,"a cut frame: nothing");
        // the command: only for the client that asked; an older phone never asks (JSON as before)
        CarOutlet.Client a=new CarOutlet.Client(),b=new CarOutlet.Client();
        check(CarOutlet.command(StateBin.ASK,a)==null&&a.bin&&!b.bin,"sbin on for that client only");
        CarOutlet.command("{\"cmd\":\"sbin\",\"on\":0}",a);check(!a.bin,"and off");
        System.out.println("PASS: StateBinTest ("+states+" states)");
    }
}
