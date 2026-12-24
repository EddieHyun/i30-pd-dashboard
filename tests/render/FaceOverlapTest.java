package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import com.veloster.i18n.UiText;
import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Arc2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/** 퍼포먼스 · 게이지 · 기록 (owner 12-23), on the car and 폰 세로, Korean and English: wherever a value stands on its scale, no needle,
 *  line, bar end or other text is over a number or a name, or runs behind it, and none leaves its card; every value 게이지 can
 *  show in each look and both grids. In every theme each text reads on what is under it. A trend has no line where nothing came. The places a tap reaches are the ones drawn.
 *  -Dface.out=DIR keeps the picture of each kind of failure. */
public final class FaceOverlapTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    /** What was drawn, in order, in the picture's pixels: a text {Ink} or a shape {null, shape, clip, full}; full: nothing under it shows (a light is a rectangle fading out). */
    static final class Watch extends Canvas{
        final Graphics2D g;final List<Object[]> l=new ArrayList<Object[]>();
        Watch(Graphics2D g){super(g);this.g=g;}
        void put(Shape s,Paint p){boolean full=p.getStyle()==Paint.Style.FILL&&p.getColor()>>>24==255&&!(s instanceof Rectangle2D&&p.getShader()!=null);if(p.getStyle()==Paint.Style.STROKE)s=new BasicStroke(Math.max(p.getStrokeWidth(),1),BasicStroke.CAP_BUTT,BasicStroke.JOIN_ROUND).createStrokedShape(s);
            Shape k=g.getClip();java.awt.geom.AffineTransform t=g.getTransform();l.add(new Object[]{null,t.createTransformedShape(s),k==null?null:t.createTransformedShape(k),full});}
        @Override public void drawRect(float a,float t,float r,float b,Paint p){super.drawRect(a,t,r,b,p);put(new Rectangle2D.Float(a,t,r-a,b-t),p);}
        @Override public void drawRoundRect(RectF r,float x,float y,Paint p){super.drawRoundRect(r,x,y,p);put(new RoundRectangle2D.Float(r.left,r.top,r.right-r.left,r.bottom-r.top,2*x,2*y),p);}
        @Override public void drawPath(android.graphics.Path q,Paint p){super.drawPath(q,p);put(q.shape,p);}
        @Override public void drawCircle(float x,float y,float r,Paint p){super.drawCircle(x,y,r,p);put(new Ellipse2D.Float(x-r,y-r,2*r,2*r),p);}
        @Override public void drawLine(float x,float y,float x2,float y2,Paint p){super.drawLine(x,y,x2,y2,p);Paint.Style s=p.getStyle();p.setStyle(Paint.Style.STROKE);put(new Line2D.Float(x,y,x2,y2),p);p.setStyle(s);}
        @Override public void drawArc(RectF r,float a,float w,boolean c,Paint p){super.drawArc(r,a,w,c,p);put(new Arc2D.Float(r.left,r.top,r.right-r.left,r.bottom-r.top,-a,-w,Arc2D.OPEN),p);}
    }
    static final class Ink{String s;Rectangle2D box;float size;int rgb,on;}   // on: what it is drawn on
    /** A text's ink: digits stand on the baseline, words may go under it. */
    static Ink ink(String s,float[] b){Ink k=new Ink();k.s=s;k.size=b[3];float up=.72f*b[3],down=0;if("—".equals(s)){up=.42f*b[3];down=-.20f*b[3];}for(char c:s.toCharArray())if(c>=0xac00||"gjpqy,".indexOf(c)>=0){down=.12f*b[3];if(c>=0xac00)up=.80f*b[3];}
        k.box=new Rectangle2D.Float(b[0]+.05f*b[3],b[2]-up,Math.max(.1f,b[1]-b[0]-.1f*b[3]),up+down);return k;}
    static int frames,bads;static final java.util.Set<String> seen=new java.util.HashSet<String>();static final StringBuilder bad=new StringBuilder();static final java.util.Set<String> kinds=new java.util.HashSet<String>();
    interface Draw{void on(Canvas c);}
    /** Draws it and looks at its texts under the header. bar: the rpm bar, whose figures its fill may pass (l, t, r, b), or null. */
    static List<Ink> look(String what,int h,float[] bar,Draw d){
        BufferedImage i=new BufferedImage(800,h,BufferedImage.TYPE_INT_RGB);final Watch w=new Watch(i.createGraphics());
        Canvas.textHook=(s,b)->{if(b[2]<=54||s.trim().isEmpty())return;Ink k=ink(s,b);w.l.add(new Object[]{k});
            Shape in=w.g.getClip();k.rgb=0xff000000|(int)b[4];if(in==null||w.g.getTransform().createTransformedShape(in).contains(k.box.getCenterX(),k.box.getCenterY()))k.on=under(i,k.box);};
        try{d.on(w);}finally{Canvas.textHook=null;}
        frames++;List<Ink> out=new ArrayList<Ink>();
        for(int n=0;n<w.l.size();n++){if(!(w.l.get(n)[0] instanceof Ink))continue;Ink t=(Ink)w.l.get(n)[0];out.add(t);Rectangle2D b=t.box;
            boolean fig=bar!=null&&t.s.length()==1&&b.getMinX()>=bar[0]&&b.getMaxX()<=bar[2]+1&&b.getMinY()>=bar[1]&&b.getMaxY()<=bar[3];   // a figure in the rpm bar
            if(t.on!=0&&!again(w.l,n,t)&&Theme.contrast(t.rgb,t.on)<3)say(what,"faint",String.format("%s: %06x on %06x, %.1f : 1",t.s,t.rgb&0xffffff,t.on&0xffffff,Theme.contrast(t.rgb,t.on)),i);
            if(b.getMinX()<-.5||b.getMaxX()>800.5||b.getMaxY()>h+.5)say(what,"outside",t.s+" "+b,i);
            for(int m=0;m<w.l.size();m++){if(m==n)continue;Object[] q=w.l.get(m);
                if(q[0] instanceof Ink){Ink o=(Ink)q[0];if(m>n)continue;Rectangle2D x=b.createIntersection(o.box);
                    if(x.getWidth()>1.5&&x.getHeight()>1.5&&!(t.s.equals(o.s)&&Math.abs(b.getX()-o.box.getX())<1))say(what,"text",t.s+" over "+o.s+" by "+x.getWidth()+" x "+x.getHeight(),i);continue;}
                Shape s=(Shape)q[1],k=(Shape)q[2];if(!s.intersects(b)||k!=null&&!k.intersects(b)||m<n&&hidden(w.l,m,n,b))continue;
                if(m>n&&s.contains(b)&&(k==null||k.contains(b))&&again(w.l,m,t))continue;   // a head's new face, and the same words on it
                Rectangle2D r=s.getBounds2D();boolean thin=Math.min(r.getWidth(),r.getHeight())<5;
                if(k!=null||!s.contains(b)){Area a=new Area(b);a.intersect(new Area(s));if(k!=null)a.intersect(new Area(k));Rectangle2D v=a.getBounds2D();if(v.getWidth()<=.8||v.getHeight()<=.8)continue;
                    if(m<n&&v.getWidth()>=b.getWidth()-.1&&v.getHeight()>=b.getHeight()-.1&&!thin&&area(a)>=.98*b.getWidth()*b.getHeight())continue;   // all of it on that face
                    if(fig&&!thin)continue;}
                else if(m<n||fig&&!thin)continue;   // a face under it
                say(what,m>n?"covers":"behind",t.s+" "+box(b)+" "+(m>n?"under":"over")+" a "+(thin?"line ":"shape ")+box(r),i);}}
        return out;
    }
    /** A face drawn after m carries the whole text n: what m left there is under it. */
    private static boolean hidden(List<Object[]> l,int m,int n,Rectangle2D b){for(int i=m+1;i<n;i++){Object[] q=l.get(i);if(q[0]==null&&(Boolean)q[3]&&((Shape)q[1]).contains(b)&&(q[2]==null||((Shape)q[2]).contains(b)))return true;}return false;}
    /** The colour most of a line round the box has (16 steps a channel): the words may be there already. */
    private static int under(BufferedImage i,Rectangle2D b){int[] n=new int[4096],c=new int[4096];int best=0;
        for(int k=0;k<128;k++){double u=(k%32+.5)/32;int e=k/32,x=(int)(e<2?b.getX()+b.getWidth()*u:e==2?b.getX()-2:b.getMaxX()+2),y=(int)(e>1?b.getY()+b.getHeight()*u:e==0?b.getY()-2:b.getMaxY()+2);if(x<0||y<0||x>=i.getWidth()||y>=i.getHeight())continue;
            int v=i.getRGB(x,y),q=v>>12&0xf00|v>>8&0xf0|v>>4&15;c[q]=v;if(++n[q]>n[best])best=q;}
        return c[best];}
    /** The same words drawn there again after m (and seen). */
    private static boolean again(List<Object[]> l,int m,Ink t){for(int i=m+1;i<l.size();i++)if(l.get(i)[0] instanceof Ink){Ink o=(Ink)l.get(i)[0];if(o.on!=0&&o.s.equals(t.s)&&o.box.equals(t.box))return true;}return false;}
    private static double area(Area a){double s=0,x=0,y=0,x0=0,y0=0;double[] c=new double[6];for(java.awt.geom.PathIterator p=a.getPathIterator(null,.2);!p.isDone();p.next()){int k=p.currentSegment(c);
        if(k==0){x=x0=c[0];y=y0=c[1];}else if(k==1){s+=x*c[1]-c[0]*y;x=c[0];y=c[1];}else{s+=x*y0-x0*y;x=x0;y=y0;}}return Math.abs(s)/2;}
    private static String box(Rectangle2D b){return String.format(java.util.Locale.US,"(%.0f,%.0f %.0fx%.0f)",b.getX(),b.getY(),b.getWidth(),b.getHeight());}
    static void say(String what,String kind,String s,BufferedImage i){String line=what+kind+s;if(!seen.add(line))return;if(bads++<Integer.getInteger("face.max",60))bad.append(what).append(": ").append(kind).append(' ').append(s).append('\n');
        String o=System.getProperty("face.out");if(o!=null&&i!=null&&kinds.add(what.replaceAll("[0-9.]+","")+kind))try{javax.imageio.ImageIO.write(i,"png",new java.io.File(o,"bad_"+kinds.size()+".png"));}catch(java.io.IOException e){throw new RuntimeException(e);}}

    static void set(Telemetry m,long t,float... kv){for(int i=0;i<kv.length;i+=2)if(!Float.isNaN(kv[i+1]))m.tm((int)kv[i],kv[i+1],true,t);}
    static PitRenderer page(int s){PitRenderer p=new PitRenderer();p.setSymmetric(true);p.setPage(ClusterPicker.page(s));return p;}
    /** A page on the car (480) or 폰 세로 (its own height, Pages.tall). */
    static List<Ink> draw(String what,PitRenderer p,int s,boolean port,float[] bar,Telemetry m,long t){return draw(what,p,s,port?1480:0,bar,m,t);}
    /** ph: the phone's area, its height to a width of 800 (0: the car). */
    static List<Ink> draw(String what,final PitRenderer p,int s,float ph,float[] bar,final Telemetry m,final long t){
        int h=ph>0?com.i30pd.seconddisplay.Pages.tall(s,800,ph):480;PitRenderer.tall(ph>0?h:0);
        try{return look(what+(ph>0?" 세로":""),h,bar,c->p.draw(c,800,480,false,m,t,0,false,null));}finally{PitRenderer.tall(0);}
    }

    static void performance(String lang,long t){
        float[] spd={0,9,88,188,288},tmp={-10,31,99,112,188,203},brk={0,18.4f,100,188.8f};
        for(VehicleProfile.Trans tr:new VehicleProfile.Trans[]{VehicleProfile.Trans.DCT,VehicleProfile.Trans.MT})for(boolean port:new boolean[]{false,true}){Telemetry.transPick=tr;boolean mt=tr==VehicleProfile.Trans.MT;
            PitRenderer p=page(4);LapTimer lap=new LapTimer();if(!port)p.setLap(lap);lap.tap(t-900000);lap.tap(t-134500);lap.tap(t);
            for(int k=0,rpm=0;rpm<=8000;rpm+=port||"en".equals(lang)?70:35,k++){Telemetry m=new Telemetry();t+=5000;if(k==60)lap.hold(t);
                set(m,t,0,rpm,7,spd[k%5],8,k%11==10?Float.NaN:1+k%(mt?6:7),Telemetry.GEAR_SELECTOR,mt?Float.NaN:k%5,Telemetry.THROTTLE_POS,k%101,10,brk[k%4],Telemetry.INTAKE,tmp[k%6],2,tmp[(k+1)%6],Telemetry.CLUTCH_ODD,tmp[(k+2)%6],Telemetry.CLUTCH_EVEN,tmp[(k+3)%6],Telemetry.CLUTCH,k%2,
                    11,(float)Math.sin(k*.4)*1.4f,12,(float)Math.cos(k*.3)*1.4f,Telemetry.SHIFT_HINT,k%3==0?(k%7)-3:0);
                draw(lang+" 퍼포먼스 "+tr+" rpm "+rpm,p,4,port,port?new float[]{36,148,764,220}:new float[]{28,112,772,154},m,t);}
            draw(lang+" 퍼포먼스 "+tr+" none",page(4),4,port,null,new Telemetry(),t+9000);}
        Telemetry.transPick=null;
    }
    static void records(String lang,long t){
        for(VehicleProfile.Trans tr:new VehicleProfile.Trans[]{VehicleProfile.Trans.DCT,VehicleProfile.Trans.MT})for(boolean port:new boolean[]{false,true})for(int q=0;q<5;q++){Telemetry.transPick=tr;
            final PitRenderer p=page(6);final DriveStats d=p.stats();d.take(new DriveStats().numbers());d.running[0]=d.running[1]=d.running[2]=d.quarterRunning=d.brakeRunning=q==2;Telemetry m=new Telemetry();if(q>0)set(m,t,0,3000,7,60);
            if(q>0){for(int i=0;i<3;i++){d.last[i]=q==4?88.88f:5+i;d.best[i]=q==4?88.88f:5;d.finishedAt[i]=t-60000;}d.brakeLastM=q==4?188.8f:39.6f;d.brakeLastS=q==4?18.88f:2.9f;d.brakeBestM=38.4f;d.quarterLastS=q==4?28.88f:17.5f;d.quarterTrap=q==4?288:131;d.quarterBestS=17.1f;
                d.maxLat=1.08f;d.maxDecel=1.08f;d.maxBoost=q==4?-1.88f:1.08f;d.maxRpm=q==4?8888:6550;d.maxSpeed=q==4?288:142;d.maxClutchOdd=q==4?208:112;d.maxClutchEven=q==4?-20:126;}
            if(q==2){d.runStart[0]=d.runStart[1]=d.runStart[2]=d.quarterStart=d.brakeStart=t-68800;d.quarterDist=388;}   // measuring
            if(q==3){for(int i=0;i<3;i++){d.finishedAt[i]=t-900;d.last[i]=d.best[i]=9.64f;}d.brakeFinishedAt=d.quarterFinishedAt=t-900;d.brakeBestM=d.brakeLastM;d.quarterBestS=d.quarterLastS;}   // each a new best
            List<Ink> l=draw(lang+" 기록 "+tr+" state "+q,p,6,port,null,m,t);
            if(!port){float[] r=RecordsRenderer.TAP;Ink note=find(l,UiText.t(q==2?"측정하는 중":q==3?"새 기록":"정지에서 출발")),pk=find(l,UiText.t("이번 주행 최고값"));check(r[1]<=62&&note.box.getMaxY()<r[3]&&r[3]<pk.box.getMinY(),lang+" 기록: a tap on a run's card reaches 기록실, not one on the peaks");}}
        Telemetry.transPick=null;
    }
    static Ink find(List<Ink> l,String s){for(Ink k:l)if(k.s.equals(s))return k;StringBuilder b=new StringBuilder();for(Ink k:l)b.append(k.s).append(" | ");throw new AssertionError("\""+s+"\" not drawn: "+b);}

    static void gauges(String lang,long t){
        List<Integer> sig=new ArrayList<Integer>();for(int i=0;i<Telemetry.LABELS.length;i++)if(!Telemetry.noSource(i)&&Telemetry.pick(i)==i)sig.add(i);
        float[] at={0,.06f,.5f,.94f,1,Float.NaN};
        for(boolean dense:new boolean[]{false,true})for(int f=0;f<at.length;f++){
            for(int k=0;k<sig.size()*3;){final GaugeLayout g=new GaugeLayout();g.dense(dense);Telemetry m=new Telemetry();t+=70000;StringBuilder w=new StringBuilder();
                for(int i=0;i<g.count();i++,k++){int s=sig.get(k/3%sig.size());g.set(i,s,k%3);w.append(s).append('/').append(k%3).append(' ');}
                if(!Float.isNaN(at[f]))for(int i=0;i<g.count();i++){int s=g.signal(i);String u=Telemetry.UNITS[s];float mn=GaugeRenderer.min(s,u),mx=GaugeRenderer.max(s,u);
                    for(int h=0;h<12;h++)m.tm(s,mn+(mx-mn)*(h==11?at[f]:(h%4)/3f),true,t-50000+h*4000+(h==11?6000:0));}
                PitRenderer p=new PitRenderer();p.setGaugeLayout(g);List<Ink> l=draw(lang+" 게이지 "+(dense?"4 × 3 ":"3 × 2 ")+at[f]+" of "+w,p,1,false,null,m,t);
                for(int i=0;i<g.count();i++){Ink n=null;for(Ink q:l)if(q.box.getMinX()>=g.left(i)-1&&q.box.getMaxX()<=g.left(i)+g.width()+1&&q.box.getMinY()>=g.top(i)&&q.box.getMaxY()<g.top(i)+32&&(n==null||q.box.getMinX()<n.box.getMinX()))n=q;
                    if(n==null||n.size<12.9f)say(lang+" 게이지 "+(dense?"4 × 3":"3 × 2"),"name",Telemetry.name(g.signal(i))+": "+(n==null?"not there":n.s+" at "+n.size+" px"),null);}}}
    }

    /** Every theme: the rpm bar, plain and shaded by a torque that falls off at both ends, with its figures lit and not, up into the redline, R's gear plate, 6MT's green bar on a matched blip, 기록's heads, a mixed 게이지. */
    static void themes(long t){
        PowerCurve pc=PowerCurve.shared();for(int n=0;n<PowerCurve.CONF_N;n++)for(int r=1050;r<6800;r+=100)pc.learn(r,r<2200?110+(r-1000)*.12f:r<4200?254:254-(r-4200)*.07f,100,95,85);
        for(String id:Theme.IDS){Theme.select(id);
            for(boolean shade:new boolean[]{false,true})for(boolean mt:new boolean[]{false,true}){Telemetry.transPick=mt?VehicleProfile.Trans.MT:VehicleProfile.Trans.DCT;PowerBand.onBars=shade;
                for(int rpm:new int[]{900,3400,6300,7900}){Telemetry m=new Telemetry();t+=5000;set(m,t,0,rpm,7,rpm/60,8,mt?3:14,Telemetry.THROTTLE_POS,50,10,20,Telemetry.INTAKE,72,2,118,Telemetry.CLUTCH_ODD,168,Telemetry.CLUTCH_EVEN,208,Telemetry.CLUTCH,1,11,.3f,12,.3f);
                    draw(id+" 퍼포먼스 "+(mt?"MT":"DCT")+(shade?" 토크 농담":"")+" rpm "+rpm,page(4),4,false,new float[]{28,112,772,154},m,t);}}
            Telemetry.transPick=null;PowerBand.onBars=false;records(id,t+=5000);
            final GaugeLayout g=new GaugeLayout();g.dense(true);Telemetry m=new Telemetry();for(int i=0;i<g.count();i++){int s=g.signal(i);g.set(i,s,i%3);m.tm(s,GaugeRenderer.max(s,Telemetry.UNITS[s])*.97f,true,t);}
            PitRenderer p=new PitRenderer();p.setGaugeLayout(g);draw(id+" 게이지",p,1,false,null,m,t);}
        Theme.select("n");pc.reset();
    }

    /** 토크 농담 on 퍼포먼스's rpm bar (the car, 12-24: a hole up to 3000, the 3's ground in strips), learned from the redline down to there or not at all, with the
     *  cold limit on it and not: unlit, the bar stands out of its card at every rpm as the plain one does, with no step but the gaps, the limit and the redline. */
    static void bar(long t){
        PowerCurve pc=PowerCurve.shared();
        for(String id:Theme.IDS){Theme.select(id);for(int from:new int[]{9000,3000,1000})for(int cold=0;cold<2;cold++){pc.reset();
            for(int n=0;n<PowerCurve.CONF_N;n++)for(int r=from+50;r<6800;r+=100)pc.learn(r,r<4200?254:254-(r-4200)*.07f,100,95,85);
            int[][] row=new int[2][];for(int k=0;k<2;k++){PowerBand.onBars=k==1;Telemetry m=new Telemetry();set(m,t+=5000,0,0,7,0,2,cold==1?20:90);BufferedImage i=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);
                page(4).draw(new Canvas(i.createGraphics()),800,480,false,m,t,0,false,null);row[k]=i.getRGB(0,118,800,1,null,0,800);}   // over the figures and the short gaps
            int face=row[0][20];float red=28+744*VehicleProfile.PETROL_DCT.redline/8000,lim=cold==1?28+744*ColdRpm.DEFAULT/8000f:0;
            for(int x=36;x<764;x++){float gap=(x-28)%93;if(gap<3||gap>90||Math.abs(x-red)<4||Math.abs(x-lim)<4)continue;String at=id+" learned from "+from+(cold==1?", cold":"")+", x "+x+": ";int a=row[1][x],b=row[1][x-1];
                check(Theme.contrast(a,face)>=Theme.contrast(row[0][x],face)-.04,at+"nearer the card than the plain bar, "+Integer.toHexString(a)+" for "+Integer.toHexString(row[0][x]));
                for(int s=0;s<24;s+=8)check(gap<4||Math.abs((a>>s&255)-(b>>s&255))<7,at+"a step, "+Integer.toHexString(b)+" to "+Integer.toHexString(a));}}}
        PowerBand.onBars=false;Theme.select("n");pc.reset();
    }

    /** The diesel's 게이지 scales: its tile bars' own, and a distance goes past 1 km (they stood at 160 °C, 1 g and 1 km, the needle at the end). */
    static void scales(){
        for(int s:new int[]{Telemetry.DPF_TEMP,Telemetry.EGT_CAT,Telemetry.DPF_SOOT,Telemetry.DPF_DP}){String u=Telemetry.UNITS[s];float lo=GaugeRenderer.min(s,u),hi=GaugeRenderer.max(s,u);
            check(Tiles.fraction(s,lo)==0&&Tiles.fraction(s,hi)==1,Telemetry.LABELS[s]+" "+lo+" to "+hi+": not its tile bar's scale");}
        for(int s:new int[]{Telemetry.DPF_SINCE_KM,Telemetry.DPF_AVG_KM})check(GaugeRenderer.max(s,Telemetry.UNITS[s])==1000,Telemetry.LABELS[s]+" to "+GaugeRenderer.max(s,Telemetry.UNITS[s]));
    }

    /** 숫자's last minute: only what came, broken where nothing did. */
    static void trend(){
        Telemetry m=new Telemetry();long t=1_000_000;float[] o=new float[2000];int s=2;long hole=Telemetry.staleMs(s);
        check(GaugeRenderer.trend(m,s,t,1,0,0,600,100,o)==-1,"nothing came: no trend");
        int rpm=0;long fast=Telemetry.staleMs(rpm);check(fast<5000&&hole>=60000,"rpm goes stale in "+fast+" ms, coolant in "+hole);
        for(int k=0;k<=120;k++){long at=t+k*500;if(k>40&&k<60)continue;m.tm(rpm,1000+k*10,k!=80,at);m.tm(s,90,true,at);}   // rpm: nothing from 20.5 s to 29.5 s, one invalid at 40 s
        long now=t+60000;int n=GaugeRenderer.trend(m,rpm,now,1,0,0,600,100,o);check(n>8,"rpm drawn: "+n);
        float px=600/60000f;for(int i=2;i<n+2;i+=4){float a=o[i],b=o[i+2];check(b>=a&&!(a<20250*px-1&&b>29500*px-1)&&!(a<40000*px-1&&b>40000*px+1),"no line over the hole or the invalid sample: "+a+" to "+b);
            check(b-a<=fast*px,"a piece no longer than the value stays on screen: "+(b-a));}
        check(Math.abs(o[0]-600)<1&&o[1]<1,"it ends at the last sample: "+o[0]+","+o[1]);
        n=GaugeRenderer.trend(m,rpm,now+2000,1,0,0,600,100,o);check(Math.abs(o[0]-580)<1,"2 s after the last sample it ends 2 s back, not drawn on to now: "+o[0]);
        n=GaugeRenderer.trend(m,s,now,1,0,0,600,100,o);boolean flat=true;for(int i=2;i<n+2;i+=2)flat&=Math.abs(o[i+1]-50)<.01f;check(n>0&&flat,"a steady value: a level line in the middle");
    }
    public static void main(String[] a){
        long t=50_000_000;PitRenderer.stillOn=false;   // one pass: what is over what
        LambdaCluster.FACE_BOLD=android.graphics.Typeface.createFromFile("apps/dashboard/res/raw/chakra_petch_bold.ttf");   // the scales' figures, as the apps load it
        String[] only=System.getProperty("face.only","ko,en").split(",");
        trend();scales();
        try{for(String lang:only){UiText.configure(lang,lang);t+=1_000_000_000L;
                performance(lang,t);records(lang,t+300_000_000L);gauges(lang,t+500_000_000L);}}
        finally{UiText.configure("ko","ko");}
        themes(t+1_000_000_000L);bar(t+2_000_000_000L);PitRenderer.stillOn=true;
        check(bads==0,bads+" places:\n"+bad);
        System.out.println("PASS FaceOverlapTest: "+frames+" frames, nothing over a number");
    }
}
