package com.veloster.vehicle;

import android.graphics.Canvas;
import com.veloster.i18n.UiText;
import java.awt.image.BufferedImage;

/** 전체 조망 최고값 (owner 12-23): every card with a peak, at every size and style, ko / en, usual and extreme readings: the
 *  yellow figure sits on empty card face (nothing under it: name, number, unit, bar, arc, scale ends) and changes nothing else;
 *  the floating window writes the same figure, and 'MAX 지움' clears it in both. */
public final class PeakOverviewTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static float[] at;static String tag;static int tags;
    static BufferedImage draw(PitRenderer p,Telemetry m,long t){
        BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);at=null;tag=null;tags=0;
        Canvas.textHook=(s,b)->{if(s.startsWith("▲ ")){at=b;tag=s;tags++;}};
        try{p.draw(new Canvas(img.createGraphics()),800,480,false,m,t,0,false,null);}finally{Canvas.textHook=null;}
        return img;
    }
    /** Nothing but the card's face where the tag's ink goes, and only that place changes. */
    static void clear(BufferedImage off,BufferedImage on,float[] b,float l,float t,float r,float bt,String what){
        int x0=(int)b[0]-2,x1=(int)Math.ceil(b[1])+2,y0=(int)(b[2]-b[3]*.8f)-1,y1=(int)b[2]+2;
        check(x0>=l+5&&x1<=r-5&&y0>=t+3&&y1<=bt-3,what+": outside the card "+x0+","+y0+" "+x1+","+y1);
        int face=off.getRGB(x0,y0);
        for(int y=y0;y<=y1;y++)for(int x=x0;x<=x1;x++)check(off.getRGB(x,y)==face,what+": over something at "+x+","+y);
        for(int y=0;y<480;y++)for(int x=0;x<800;x++)if(off.getRGB(x,y)!=on.getRGB(x,y))check(x>=x0&&x<=x1&&y>=y0&&y<=y1,what+": moved something at "+x+","+y);
    }
    /** The body is the same picture (soft edges of a lit bar over its track aside: StillLayerTest). */
    static void same(BufferedImage x,BufferedImage y,String what){
        for(int j=52;j<480;j++)for(int i=0;i<800;i++){int p=x.getRGB(i,j),q=y.getRGB(i,j);if(p!=q)for(int sh=0;sh<24;sh+=8)check(Math.abs(((p>>sh)&255)-((q>>sh)&255))<=32,what+" at "+i+","+j);}
    }
    static BufferedImage whole(PitRenderer p,Telemetry m,long t){PitRenderer.stillOn=false;try{return draw(p,m,t);}finally{PitRenderer.stillOn=true;}}
    static void feed(Telemetry m,int s,float v,long t){m.tm(s,v,true,t);if(s==Telemetry.CLUTCH_ODD)m.tm(Telemetry.CLUTCH_EVEN,v-7,true,t);}
    public static void main(String[] a){
        float[][] v={{7,118,299},{0,6400,8000},{9,82,100},{10,32,128},{2,96,-40},{1,104,160},{Telemetry.INTAKE,48,-40},{17,1.12f,2.55f},{11,.72f,-1.98f},{12,-.61f,1.98f},{Telemetry.STEERING_SPEED,240,1020},{Telemetry.CLUTCH_ODD,118,280}};
        Theme.select("n");long t=5_000_000;int n=0,none=0;
        for(int s=0;s<Telemetry.LABELS.length;s++)if(OverviewLayout.offered(s)&&OverviewLayout.peakOf(s)>=0){boolean in=false;for(float[] x:v)in|=x[0]==s;check(in,"a card with a peak this test does not draw: "+s);}
        for(int s:new int[]{8,Telemetry.TPMS_FL,Telemetry.TCS,Telemetry.AMBIENT,Telemetry.BAT_VOLTAGE,Telemetry.STEERING,Telemetry.DCT_LIFE_ODD})check(OverviewLayout.peakOf(s)<0,"no peak for "+s);
        for(String lang:new String[]{"ko","en"}){UiText.configure(lang,"ko");
            for(float[] c:v)for(int k=1;k<3;k++)for(int z=0;z<4;z++){int s=(int)c[0],pk=OverviewLayout.peakOf(s);
                OverviewLayout o=new OverviewLayout();if(!o.allowed(s,z))continue;
                for(int q=0;q<o.all();q++)o.on(o.item(q),o.item(q)==s);o.size(s,z);
                for(int st=0;st<(z==0&&!o.grouped(s)?3:1);st++){o.style(s,z==0?st:2);
                    Telemetry m=new Telemetry();t+=1000;feed(m,s,c[k],t);
                    PitRenderer p=new PitRenderer();p.setOverviewLayout(o);
                    Peaks.reset(pk);draw(p,m,t);BufferedImage off=draw(p,m,t);String what=lang+" signal "+s+" "+OverviewLayout.SIZE_NAMES[z]+" style "+st+" "+c[k];
                    check(tag==null,what+": a peak before any");
                    Peaks.feed(m.snapshot(t),t);BufferedImage on=draw(p,m,t);
                    if(tag==null){none++;check(z==0&&o.grouped(s),what+": no peak drawn");continue;}   // no room beside a long name: left out
                    check(tags==1&&tag.equals(Peaks.text(pk)),what+": "+tag);
                    clear(off,on,at,o.left(s),o.top(s),o.left(s)+o.width(s),o.top(s)+o.height(s),what+" "+tag);n++;
                    draw(p,m,t+100);same(whole(p,m,t+3100),draw(p,m,t+3100),what+": kept in the still layer");
                    if(!o.grouped(s)){draw(p,m,t+3200);check(tag==null,what+": a peak at rest drawn again");}
                    Peaks.reset(pk);same(whole(p,m,t+3300),draw(p,m,t+3300),what+": cleared under the kept one");
                    feed(m,s,c[k]*.5f,t+3400);Peaks.feed(m.snapshot(t+3400),t+3400);
                    same(whole(p,m,t+4400),draw(p,m,t+4400),what+": another over the kept one");check(tag!=null||z==0&&o.grouped(s),what+": the new one");t+=4400;
                }}}
        UiText.configure("ko","ko");
        // one figure: the window's cell and the card, the highest of the drive, whatever the window showed meanwhile
        Telemetry m=new Telemetry();FloatPanel.cells[0]=7;FloatPanel.shape=FloatPanel.CARD;FloatPanel.skin=0;FloatPanel.dn=DayNight.NIGHT;Peaks.reset(7);
        t+=1000;m.tm(7,64,true,t);Peaks.feed(m.snapshot(t),t);t+=1000;m.tm(7,40,true,t);Telemetry.Sample[] q=m.snapshot(t);
        PitRenderer p=new PitRenderer();draw(p,m,t);
        String[] f={null};
        Runnable cell=()->{f[0]=null;Canvas.textHook=(s,b)->{if(s.startsWith("▲ "))f[0]=s;};FloatPanel.draw(new Canvas(new BufferedImage(400,300,BufferedImage.TYPE_INT_ARGB).createGraphics()),FloatPanel.CARD,1,1,q,VehicleProfile.PETROL_DCT,5);Canvas.textHook=null;};
        cell.run();check("▲ 64".equals(f[0])&&f[0].equals(Peaks.text(7))&&FloatPanel.peak(7)==64,"the window and the card: "+f[0]+" / "+Peaks.text(7));
        String was=Peaks.text(7);check(was==Peaks.text(7),"no new string while the figure stays");
        OverviewLayout.clearMax(7);cell.run();check(f[0]==null&&Peaks.text(7)==null,"cleared in both");
        Peaks.feed(q,t);cell.run();check("▲ 40".equals(f[0])&&"▲ 40".equals(Peaks.text(7)),"starts over from the reading now");
        Peaks.feed(new Telemetry.Sample[0],t+Peaks.IDLE_MS+1);check(Float.isNaN(Peaks.value(7)),"the car off for ten minutes: a new drive");
        System.out.println("PASS PeakOverviewTest: "+n+" cards clear, "+none+" left out for room");
    }
}
