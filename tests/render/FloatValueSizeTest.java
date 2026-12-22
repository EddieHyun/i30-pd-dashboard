package com.veloster.vehicle;

import android.graphics.Canvas;
import java.awt.image.BufferedImage;
import java.util.*;

/** 플로팅 숫자 크기 (owner 12-22: 아이들 → 1000 rpm에서 글자가 작아짐): every shape x skin x graph at the smallest, the usual and the largest size, Korean and English, draws each reading over its range
 *  (740, 999, 1000, 6500 rpm; 9, 87, 187 km/h; -0.20, +1.29 bar ...) in the first and the last cell: the size, the baseline and the unit's place stay the same.
 *  -Dreport=true prints what differs instead of failing. */
public final class FloatValueSizeTest {
    static final List<Object[]> T=new ArrayList<Object[]>();
    /** Signal, then the values it runs through. */
    static final float[][] RUN={{0,740,999,1000,6500},{7,9,87,187},{Telemetry.TORQUE,-8,95,265},{Telemetry.POWER,8,95,202},{Telemetry.BOOST,-.2f,0,.42f,1.29f},{2,9,88,112},{Telemetry.INTAKE,-9,34,104},
        {Telemetry.AMBIENT,-12,4,31},{10,.4f,35.5f,101.5f},{9,0,35,100},{Telemetry.BAT_VOLTAGE,9.8f,13.8f},{Telemetry.RANGE,48,412},{Telemetry.AVG_FUEL,8.4f,12.1f},{Telemetry.FUEL_RATE,.8f,41.2f},
        {Telemetry.STEERING,-3,45,-420},{12,-.02f,.61f},{Telemetry.STEERING_SPEED,4,80,420},{Telemetry.CLUTCH_ODD,64,121}};
    /** Text drawn at value v: size and baseline of the number, left end of the unit ({size, baseline, unit}). */
    static float[] look(Telemetry.Sample[] q,int sh,int n,int size,int sig,float v){
        q[sig]=new Telemetry.Sample(v,true,false,true,false,0);T.clear();FloatLayouts.own=0;
        BufferedImage img=new BufferedImage(FloatPanel.width(sh,n,size),FloatPanel.height(sh,n,size),BufferedImage.TYPE_INT_ARGB);
        FloatPanel.drawStill(new Canvas(img.createGraphics()),sh,n,size,q,VehicleProfile.PETROL_DCT,1000);
        String val=Tiles.text(sig,Telemetry.displayValue(sig,v)),unit=FloatPanel.unit(sig);float[] r={FloatLayouts.own,0,0};
        // the last number of that text (narrow digits come in pieces: any piece of it with a digit), and the unit drawn on its own
        for(Object[] o:T){String s=(String)o[0];float[] b=(float[])o[1];if(s.equals(unit)&&!unit.isEmpty())r[2]=b[0];
            String num=unit.isEmpty()?s:s.replace(" "+unit,"");if(num.matches(".*[0-9].*")&&val.contains(num)){r[0]=b[3];r[1]=b[2];}}
        return r;
    }
    static boolean same(float a,float b){return Math.abs(a-b)<.05f;}
    public static void main(String[] a){
        int shard=Integer.getInteger("shard",0),shards=Integer.getInteger("shards",1);   // -Dshard=K -Dshards=N: every Nth 색감 from the Kth, side by side
        boolean report=Boolean.getBoolean("report");Map<String,float[]> worst=new TreeMap<String,float[]>();int n0=0,bad=0;StringBuilder log=new StringBuilder();
        int shape0=FloatPanel.shape;FloatPanel.skin=0;FloatPanel.glideOn=false;Canvas.textHook=(s,b)->T.add(new Object[]{s,b.clone()});DayNight.HOLD.night=true;FloatPanel.dn=DayNight.NIGHT;
        try{for(String lang:new String[]{"ko","en"})for(int sh:FloatPanel.FORMS)for(int sk=0;sk<FloatPanel.skinCount();sk++)for(int n:FloatPanel.counts(sh))for(int[] zs:new int[][]{{0,80},{1,100},{3,150}})for(float[] run:RUN){
            int size=zs[0],sc=zs[1];if(size==3&&run[0]!=0&&run[0]!=Telemetry.BOOST)continue;if(shards>1&&(sk%shards)!=shard)continue;
            if(lang.equals("en")&&(size!=1||(sk!=FloatSkin.VU&&run[0]!=0)))continue;   // the names' language does not touch the numbers' room but for 카세트
            int graphs=sk==0&&FloatPanel.CARD<=sh&&sh<=FloatPanel.SIDE&&size==1?4:1;
            for(int g=0;g<graphs;g++){
                com.veloster.i18n.UiText.configure(lang,lang);FloatPanel.skinNight=sk;FloatPanel.shape=sh;FloatPanel.count=n;FloatPanel.size=size;FloatPanel.scale=sc;Arrays.fill(FloatPanel.graphs,g);
                int sig=(int)run[0];FloatPanel.lyricBar=FloatPanel.cleanLyricBar(sig);Telemetry.Sample[] q=FloatPanel.example().clone();q[8]=q[Telemetry.GEAR_SELECTOR]=new Telemetry.Sample(Float.NaN,false,false,false,false,0);   // no gear, no rpm bar in 가사: their digits are not the reading's
                if(sig!=0)q[0]=q[8];
                for(int cell=0;cell<FloatPanel.used(sh,n);cell+=Math.max(1,FloatPanel.used(sh,n)-1)){Arrays.fill(FloatPanel.cells,FloatSettings.READY);FloatPanel.cells[cell]=sig;   // the others: a gear, no number of this reading
                    float[] first=null;
                    for(int i=1;i<run.length;i++){float[] r=look(q,sh,n,size,sig,run[i]);n0++;
                        if(first==null){first=r;continue;}
                        if(r[0]==0&&first[0]==0)continue;
                        if(same(r[0],first[0])&&same(r[1],first[1])&&Math.abs(r[2]-first[2])<.3f)continue;
                        String at=FloatPanel.SHAPE_NAMES[sh]+" / "+FloatSkin.NAMES[sk]+" / "+FloatPanel.name(sig);float d=Math.abs(1-r[0]/first[0]);float[] w=worst.get(at);
                        if(w==null||d>w[0])worst.put(at,new float[]{d,first[0],r[0],Math.abs(r[2]-first[2])});
                        if(bad++<20)log.append(lang+" "+at+" n"+n+" size"+size+" "+sc+"% graph"+g+" cell"+cell+" at "+run[i]+": "+Arrays.toString(first)+" -> "+Arrays.toString(r)+"\n");}}}}}
        finally{Canvas.textHook=null;FloatPanel.shape=shape0;FloatPanel.scale=100;FloatPanel.size=1;FloatPanel.lyricBar=0;Arrays.fill(FloatPanel.cells,-1);Arrays.fill(FloatPanel.graphs,FloatPanel.BAR);com.veloster.i18n.UiText.configure("ko","ko");}
        if(report)for(Map.Entry<String,float[]> e:worst.entrySet()){float[] w=e.getValue();System.out.printf("%s\t%.0f%%\t%.1f\t%.1f\t%.1f%n",e.getKey(),w[0]*100,w[1],w[2],w[3]);}
        else if(bad>0)throw new AssertionError(bad+" numbers change size or place:\n"+log);
        System.out.println("PASS: FloatValueSizeTest ("+n0+" windows, "+bad+" differ)");
    }
}
