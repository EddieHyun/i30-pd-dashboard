package com.veloster.vehicle;

import android.graphics.Canvas;
import com.i30pd.seconddisplay.Frame;
import com.i30pd.seconddisplay.Pages;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;

/** 텔레메트리 (PhonePage.TELEMETRY, owner 2026-12-10): Trail keeps the car's seconds (a paused replay's line again is
 *  skipped, a seek back clears, no pressure: the switch); the page draws a made-up drive's launch, braking and corner on
 *  every audit phone shape, both ways, Korean and English, edge to edge (the right and bottom panels reach the gutter).
 *  -Dsd.out=<dir> keeps the pictures; -Dsd.rec=<drive_*.jsonl> also draws a real recording's hardest launch, braking and
 *  corner (found in the file, not picked by hand). */
public final class TelemetryPageTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static final String[] LABELS=Telemetry.LABELS;

    public static void main(String[] a)throws Exception{
        trail();
        String out=System.getProperty("sd.out");if(out!=null)new File(out).mkdirs();
        // a made-up drive, 12 lines a second: 0-6 s launch, 6-9 s braking, 9-16 s a right-hand corner
        List<Map<String,Double>> drive=new ArrayList<Map<String,Double>>();List<Long> at=new ArrayList<Long>();
        for(int i=0;i<=16*12;i++){double s=i/12.0;Map<String,Double> v=new HashMap<String,Double>();
            double pedal=s<6?Math.min(100,s*40):s<9?0:s<11?10:35,bar=s<6||s>=9?0:Math.min(62,(s-6)*90)*(s<8.5?1:(9-s)*2);
            double kmh=s<6?s*17:s<9?102-(s-6)*20:42+(s-9)*1.5,steer=s<9?Math.sin(s)*4:Math.min(170,(s-9)*120)*(s<14?1:Math.max(0,(16-s)/2));
            v.put(LABELS[0],s<6?2200+s*700:s<9?3200-(s-6)*500:2400.0);v.put(LABELS[7],kmh);v.put(LABELS[8],s<6?1+Math.floor(s/2):3.0);v.put(LABELS[Telemetry.GEAR_SELECTOR],5.0);
            v.put(LABELS[9],pedal);v.put(LABELS[10],bar);v.put(LABELS[Telemetry.BRAKE_SWITCH],bar>3?1.0:0.0);
            v.put(LABELS[11],steer*0.0035*(kmh/50));v.put(LABELS[12],s<6?0.42-s*0.04:s<9?-0.85*Math.min(1,(s-6)*2):0.08);
            v.put(LABELS[Telemetry.STEERING],steer);v.put(LABELS[Telemetry.STEERING_SPEED],s>=9&&s<11?240.0:8.0);v.put(LABELS[Telemetry.STEER_TORQUE],steer/60);
            v.put(LABELS[Telemetry.YAW],steer*0.09);v.put(LABELS[Telemetry.BOOST],s<6?Math.min(1.15,s*0.3):-0.4);
            v.put(LABELS[Telemetry.TCS],0.0);v.put(LABELS[Telemetry.ESC],s>12?1.0:0.0);v.put(LABELS[Telemetry.ABS],0.0);
            drive.add(v);at.add(500000+Math.round(s*1000));}
        String[] scene={"launch","brake","corner"};long[] when={500000+5500,500000+7600,500000+12800};
        int shots=0;
        for(int k=0;k<scene.length;k++)shots+=draw(drive,at,when[k],"fake_"+scene[k],out,k==2);
        String rec=System.getProperty("sd.rec");
        if(rec!=null){List<Map<String,Double>> rd=new ArrayList<Map<String,Double>>();List<Long> ra=new ArrayList<Long>();read(new File(rec),rd,ra);
            long[] best=new long[3];double[] top=new double[3];
            for(int i=0;i<rd.size();i++){Map<String,Double> v=rd.get(i);double kmh=num(v,LABELS[7]);
                double[] m={num(v,LABELS[9]),kmh>10?-num(v,LABELS[12]):0,kmh>15?Math.abs(num(v,LABELS[11])):0};   // the pedal, the deceleration on the move, the lateral G on the move
                for(int j=0;j<3;j++)if(m[j]>top[j]){top[j]=m[j];best[j]=ra.get(i);}}
            for(int k=0;k<3;k++)shots+=draw(rd,ra,best[k]+600,"real_"+scene[k],out,true);   // a moment after the peak: the graph shows it
            System.out.println("real recording "+new File(rec).getName()+": "+rd.size()+" lines, pedal "+top[0]+" %, deceleration "+top[1]+" G, lateral "+top[2]+" G");}
        com.veloster.i18n.UiText.configure("ko","ko");
        System.out.println("PASS TelemetryPageTest: Trail, "+shots+" pictures");
    }
    /** Trail's rules. */
    static void trail(){
        Trail tr=new Trail();Trail.Copy c=new Trail.Copy();
        tr.add(1000,50,40,Float.NaN,1,10,0.1f,0);tr.add(1080,130,50,Float.NaN,0,12,0.1f,0);
        tr.copy(c);check(c.n==2&&c.brk[0]==100&&c.brk[1]==0,"no pressure: the switch as 100 / 0 %");
        tr.add(1080,600,99,99,1,99,0,0);tr.copy(c);check(c.n==2&&c.acc[1]==50,"a paused replay's line again (same at): skipped");
        check(c.end(130)==1080&&c.end(170)==1120&&c.end(5000)==1160,"the edge runs on one step at most: "+c.end(170)+" "+c.end(5000));
        tr.add(1160,700,0,40,1,0,0,0);tr.copy(c);check(c.brk[2]==50,"pressure over the switch: 40 of 80 bar = 50 %");
        tr.add(900,800,0,0,0,0,0,0);tr.copy(c);check(c.n==1&&c.t[0]==900,"back in time (a seek, the loop, another car): cleared");
        for(int i=0;i<Trail.N+50;i++)tr.add(2000+i*50,0,i,0,0,0,0,0);tr.copy(c);check(c.n==Trail.N&&c.t[0]==2000+50*50&&c.t[c.n-1]==2000+(Trail.N+49)*50,"a ring: the newest N, oldest first");
    }
    static double num(Map<String,Double> v,String k){Double d=v.get(k);return d==null?0:d;}
    /** A recording's state lines (Recorder: "<ms> <line>") as values and the car's at. */
    static void read(File f,List<Map<String,Double>> vals,List<Long> at)throws Exception{
        BufferedReader r=new BufferedReader(new InputStreamReader(new FileInputStream(f),"UTF-8"));Frame fr=new Frame();
        try{for(String l;(l=r.readLine())!=null;)if(fr.feed(l)){vals.add(fr.values);at.add(Long.parseLong(fr.fields.get("at")));}}finally{r.close();}
    }
    /** The drive fed as MainActivity does up to the moment `upTo` (the car's ms), then the page on every shape; pictures
     *  of the 1080 x 1920 phone both ways (and English for one scene). */
    static int draw(List<Map<String,Double>> drive,List<Long> at,long upTo,String name,String out,boolean english)throws Exception{
        RemoteState rs=new RemoteState();Trail tr=new Trail();long t0=at.get(0),now=0;
        for(int i=0;i<drive.size()&&at.get(i)<=upTo;i++){Map<String,Double> v=drive.get(i);now=10000+at.get(i)-t0;
            rs.apply(v,"PETROL","DCT",now);
            tr.add(at.get(i),now,f(v,9),f(v,10),f(v,Telemetry.BRAKE_SWITCH),f(v,Telemetry.STEERING),f(v,11),f(v,12));}
        Trail.Copy c=new Trail.Copy();tr.copy(c);PhonePage.trail=c;
        check(c.n>12,name+": the graph has points: "+c.n);
        int n=0;
        for(String lang:english?new String[]{"ko","en"}:new String[]{"ko"}){com.veloster.i18n.UiText.configure(lang,lang);
            for(float[] s:PhoneCardsRenderTest.SHAPES)for(int turn=0;turn<2;turn++){
                float d=s[2];int w=(int)(turn==0?s[0]:s[1]),full=(int)(turn==0?s[1]:s[0]);int h=full-Math.round(Pages.barDp(Math.min(w,full)/d)*d);
                BufferedImage img=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
                PhonePage.draw(new Canvas(img.createGraphics()),PhonePage.TELEMETRY,w,h,CarEngine.state.samples,rs.model,CarEngine.state.profile,now+40);n++;
                edges(img,w,h,name+" "+w+"x"+h+" "+lang);
                if(out!=null&&(s==PhoneCardsRenderTest.SHAPES[0]||Boolean.getBoolean("sd.all")))ImageIO.write(img,"png",new File(out,"telemetry_"+name+"_"+(turn==0?"port":"land")+"_"+lang+(s==PhoneCardsRenderTest.SHAPES[0]?"":"_"+w+"x"+h)+".png"));}}
        return n;
    }
    static float f(Map<String,Double> v,int i){Double d=v.get(LABELS[i]);return d==null?Float.NaN:d.floatValue();}
    /** Edge to edge: a panel's edge line within the gutter (8 units) of each side, nothing but the background beyond it. */
    static void edges(BufferedImage img,int w,int h,String what){
        int bg=img.getRGB(1,1)&0xffffff;float k=Math.min(w,h)/480f;int g=Math.round(8*k);
        for(int side=0;side<4;side++){boolean hit=false;   // just inside each gutter, at a few places along the side (one may be a gap between panels)
            for(int q=1;q<=5&&!hit;q++)for(int i=0;i<4&&!hit;i++){int x=side==0||side==1?w*q/6:side==2?g+2+i:w-g-3-i,y=side==2||side==3?h*q/6:side==0?g+2+i:h-g-3-i;
                hit=(img.getRGB(x,y)&0xffffff)!=bg;}
            check(hit,what+": no panel at the edge, side "+side);}
    }
}
