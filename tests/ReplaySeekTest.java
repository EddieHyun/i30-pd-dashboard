import com.i30pd.seconddisplay.Frame;
import com.i30pd.seconddisplay.Recorder;
import com.i30pd.seconddisplay.ReplaySeek;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.file.Files;

/** 재생 바 (ReplaySeek): a point a second; a seek lands at or just before the moment, its labels line the one in force;
 *  the start, the end and past both; an hour and a half's file indexed and sought fast; the bar's times. */
public final class ReplaySeekTest {
    static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static String s(char[] b,int n){return new String(b,0,n);}
    public static void main(String[] x)throws Exception{
        File f=Files.createTempFile("drive_",".jsonl").toFile();f.deleteOnExit();
        long t0=1_800_000_000_000L,t=t0,switchAt=t0+2_700_000,switchT=0;int lines=0;   // 1.5 h at the car's ~12 lines a second, the key list changing at 45 min
        StringBuilder vals=new StringBuilder();for(int i=0;i<80;i++)vals.append(",").append(i*1.5);
        try(Writer w=new OutputStreamWriter(new FileOutputStream(f),"UTF-8")){
            w.write(t+" {\"hello\":5,\"torque\":0}\n");w.write(t+" {\"labels\":[\"차량 속도\",\"엔진 회전수\"]}\n");
            boolean switched=false;
            for(;t<t0+5_400_000;t+=81){
                if(!switched&&t>=switchAt){w.write(t+" {\"labels\":[\"엔진 회전수\",\"차량 속도\"]}\n");switched=true;switchT=t;}
                w.write(t+" {\"seq\":"+lines+",\"shift\":false,\"v\":["+(t-t0)/1000+vals+"]}\n");lines++;
                if(lines%1000==0)w.write("garbage without a time\n");}}
        long a0=System.nanoTime();ReplaySeek ix=ReplaySeek.of(f);long ms=(System.nanoTime()-a0)/1_000_000;
        System.out.println("ReplaySeekTest: "+f.length()/1024/1024+" MB, "+lines+" lines → "+ix.n+" points in "+ms+" ms");
        check(ix.first==t0&&ix.last==t-81,"first / last: "+ix.first+" "+ix.last);
        check(ix.n>=5100&&ix.n<=5402,"a point a second (81 ms lines: every 1.053 s): "+ix.n);
        check(ix.find(t0-60_000)==0&&ix.time(ix.find(t0))==t0,"before the start: the first point; the start: a point at it");
        check(ix.find(Long.MAX_VALUE)==ix.n-1&&ix.find(ix.last)==ix.n-1,"past the end: the last point");
        check(ix.at(0)==ix.first&&ix.at(1)==ix.last&&ix.at(-1)==ix.first&&ix.at(2)==ix.last,"fraction ends");
        check(Math.abs(ix.fraction(ix.at(0.5f))-0.5f)<1e-4&&ix.fraction(ix.first-1)==0&&ix.fraction(ix.last+1)==1,"fraction both ways");
        // seeks: each lands within a second before the moment, the next state line's values under the labels in force
        long b0=System.nanoTime();int seeks=0;
        for(long want:new long[]{t0+1,t0+1_234_567,switchAt-500,switchAt+10,t0+5_000_000,ix.last}){
            int i=ix.find(want);check(ix.time(i)<=want&&want-ix.time(i)<ReplaySeek.STEP_MS+100,"lands just before "+want+": "+ix.time(i));
            Frame fr=new Frame();check(ix.labels(i)>=0,"labels known");
            try(BufferedReader q=ReplaySeek.open(f,ix.labels(i))){fr.feed(q.readLine());}
            check(fr.labels()!=null,"a labels line at the labels offset");
            check(fr.labels()[0].equals(ix.time(i)>=switchT?"엔진 회전수":"차량 속도"),"the key list in force at "+(want-t0));
            try(BufferedReader r=ReplaySeek.open(f,ix.offset(i))){String l=r.readLine();check(Recorder.time(l)==ix.time(i),"the line at the offset is the point's");
                while(l!=null&&!fr.feed(l))l=r.readLine();check(l!=null&&fr.values!=null&&!fr.values.isEmpty(),"a state line follows");}
            seeks++;}
        for(int k=0;k<200;k++){int i=ix.find(ix.at(k/200f));try(BufferedReader r=ReplaySeek.open(f,ix.offset(i))){r.readLine();}seeks++;}   // a drag across the whole file
        System.out.println("ReplaySeekTest: "+seeks+" seeks in "+(System.nanoTime()-b0)/1_000_000+" ms");
        // the bar's text
        char[] b=new char[40];
        check(s(b,ReplaySeek.dur(b,0,0)).equals("0:00"),"0:00");
        check(s(b,ReplaySeek.dur(b,0,59_999)).equals("0:59"),"0:59");
        check(s(b,ReplaySeek.dur(b,0,754_000)).equals("12:34"),"12:34");
        check(s(b,ReplaySeek.dur(b,0,3_600_000)).equals("1:00:00"),"1:00:00");
        check(s(b,ReplaySeek.dur(b,0,3_725_000)).equals("1:02:05"),"1:02:05");
        check(s(b,ReplaySeek.dur(b,0,-5)).equals("0:00"),"never negative");
        check(s(b,ReplaySeek.pos(b,0,754_000,3_920_000)).equals("12:34 / 1:05:20"),"pos: "+s(b,ReplaySeek.pos(b,0,754_000,3_920_000)));
        long day=1_800_000_000_000L/86_400_000L*86_400_000L,at=day+15*3600_000L+12*60_000L+5_000L;   // 15:12:05 UTC
        check(s(b,ReplaySeek.clock(b,0,at,0,true,true)).equals("오후 3:12:05"),"ko 12h: "+s(b,ReplaySeek.clock(b,0,at,0,true,true)));
        check(s(b,ReplaySeek.clock(b,0,at,0,true,false)).equals("3:12:05 PM"),"en 12h");
        check(s(b,ReplaySeek.clock(b,0,at,0,false,true)).equals("15:12:05"),"24h");
        check(s(b,ReplaySeek.clock(b,0,at,9*3600_000,false,false)).equals("00:12:05"),"the zone's offset");
        check(s(b,ReplaySeek.clock(b,0,day+5*60_000L,0,true,true)).equals("오전 12:05:00"),"midnight");
        check(s(b,ReplaySeek.clock(b,0,day+12*3600_000L,0,true,false)).equals("12:00:00 PM"),"noon");
        check(s(b,ReplaySeek.clock(b,0,day+9*3600_000L+7_000,0,true,true)).equals("오전 9:00:07"),"morning");
        System.out.println("ReplaySeekTest OK");
    }
}
