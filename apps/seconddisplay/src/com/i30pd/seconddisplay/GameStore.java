package com.i30pd.seconddisplay;

import com.veloster.vehicle.SettingsBackup;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The games' records, on the phone only (files/games): smooth.json (the last 100 drives and the best combo), lap.json
 *  (each circuit's best 5 laps) and lap_<circuit>.ghost (the best lap's path). Small, readable JSON; a broken file reads
 *  as empty. Plain Java: host-tested. */
public final class GameStore {
    public static final int DRIVES=100,TOP=5;
    /** One finished drive. */
    public static final class Drive{
        public long at;public double km;public int rings,cells,best;public int[] breaks=new int[SmoothCombo.NAMES.length];
        /** 차 아끼기 this drive (CarCare.result: 1 earned, 0 missed, -1 not shown). */
        public int[] care=none();
        public int pct(){return cells==0?0:(int)Math.round(rings*100.0/cells);}
    }
    public final List<Drive> drives=new ArrayList<Drive>();
    public int bestCombo;
    /** 차 아끼기: times each badge was earned, all drives. */
    public final int[] earned=new int[CarCare.N];
    static int[] none(){int[] r=new int[CarCare.N];java.util.Arrays.fill(r,-1);return r;}
    /** Circuit id to its best laps (ms, fastest first). */
    public final Map<String,List<Long>> laps=new java.util.TreeMap<String,List<Long>>();
    private final File dir;

    public GameStore(File dir){this.dir=dir;load();}

    /** A drive ended: kept when it counted at least one cell. True when it set a new best combo. */
    public boolean add(SmoothCombo s,long wallMs){return add(s,wallMs,null);}
    public boolean add(SmoothCombo s,long wallMs,int[] care){
        if(s.cells==0)return false;
        Drive d=new Drive();d.at=wallMs;d.km=s.km();d.rings=s.rings;d.cells=s.cells;d.best=s.best;d.breaks=s.counts();
        if(care!=null){d.care=care.clone();for(int i=0;i<CarCare.N;i++)if(care[i]==1)earned[i]++;}
        drives.add(d);while(drives.size()>DRIVES)drives.remove(0);
        boolean top=s.best>bestCombo;bestCombo=Math.max(bestCombo,s.best);
        save("smooth.json",smoothJson());return top;
    }
    /** A finished lap: its place in the circuit's top 5 (0 = new best), or -1 when it is not in it. The best one's path
     *  becomes the ghost. */
    public int lap(String id,long ms,float[] path){
        List<Long> l=laps.get(id);if(l==null){l=new ArrayList<Long>();laps.put(id,l);}
        int at=0;while(at<l.size()&&l.get(at)<=ms)at++;
        if(at>=TOP)return -1;
        l.add(at,ms);while(l.size()>TOP)l.remove(l.size()-1);
        save("lap.json",lapJson());
        if(at==0&&path!=null){StringBuilder b=new StringBuilder();for(int i=0;i<path.length;i++){if(i>0)b.append(i%2==0?';':',');b.append(Math.round(path[i]*10)/10f);}save("lap_"+id+".ghost",b.toString());}
        return at;
    }
    /** The other games' bests (scores.json): name to score. */
    public final Map<String,Double> scores=new java.util.TreeMap<String,Double>();
    /** A finished game's score: true when it is the new best (higher is better unless lower). */
    public boolean score(String name,double v,boolean lower){
        Double b=scores.get(name);if(b!=null&&(lower?v>=b:v<=b))return false;
        scores.put(name,v);StringBuilder t=new StringBuilder("{\"v\":1");
        for(Map.Entry<String,Double> e:scores.entrySet())t.append(",").append(Pages.q(e.getKey())).append(":").append(String.format(Locale.US,"%.3f",e.getValue()));
        save("scores.json",t.append("}\n").toString());return true;
    }
    public double score(String name){Double b=scores.get(name);return b==null?Double.NaN:b;}
    /** The drive under way, kept each time a cell ends (an app killed mid-drive loses at most a cell). */
    public void keep(SmoothCombo s,long wall){save("cur.json",s.json(wall));}
    public void drop(){new File(dir,"cur.json").delete();}
    /** The kept drive, or null. */
    public SmoothCombo kept(long now){
        try{return SmoothCombo.of(SettingsBackup.parseJson(read(new File(dir,"cur.json"))),now);}catch(IOException|RuntimeException e){return null;}
    }
    public long best(String id){List<Long> l=laps.get(id);return l==null||l.isEmpty()?0:l.get(0);}
    public float[] ghost(String id){
        try{String t=read(new File(dir,"lap_"+id+".ghost")).trim();if(t.isEmpty())return null;
            String[] p=t.split("[;,]");float[] g=new float[p.length/2*2];for(int i=0;i<g.length;i++)g[i]=Float.parseFloat(p[i]);return g;}
        catch(IOException|RuntimeException e){return null;}
    }

    String smoothJson(){
        StringBuilder b=new StringBuilder("{\"v\":1,\"best\":").append(bestCombo).append(",\"earned\":").append(list(earned)).append(",\"drives\":[");
        for(int i=0;i<drives.size();i++){Drive d=drives.get(i);if(i>0)b.append(',');
            b.append("\n {\"at\":").append(d.at).append(",\"km\":").append(String.format(Locale.US,"%.2f",d.km)).append(",\"rings\":").append(d.rings)
             .append(",\"cells\":").append(d.cells).append(",\"best\":").append(d.best).append(",\"breaks\":[");
            for(int k=0;k<d.breaks.length;k++){if(k>0)b.append(',');b.append(d.breaks[k]);}
            b.append("],\"care\":").append(list(d.care)).append('}');}
        return b.append("\n]}\n").toString();
    }
    static String list(int[] a){StringBuilder b=new StringBuilder("[");for(int i=0;i<a.length;i++){if(i>0)b.append(',');b.append(a[i]);}return b.append(']').toString();}
    @SuppressWarnings("unchecked")
    static void ints(Object o,int[] into){if(o instanceof List){List<Object> l=(List<Object>)o;for(int k=0;k<Math.min(l.size(),into.length);k++)into[k]=num(l.get(k));}}
    String lapJson(){
        StringBuilder b=new StringBuilder("{\"v\":1,\"laps\":{");boolean first=true;
        for(Map.Entry<String,List<Long>> e:laps.entrySet()){if(!first)b.append(',');first=false;b.append("\n ").append(Pages.q(e.getKey())).append(":").append(e.getValue().toString().replace(" ",""));}
        return b.append("\n}}\n").toString();
    }
    @SuppressWarnings("unchecked")
    private void load(){
        try{Map<String,Object> j=SettingsBackup.parseJson(read(new File(dir,"smooth.json")));
            bestCombo=num(j.get("best"));ints(j.get("earned"),earned);
            if(j.get("drives") instanceof List)for(Object o:(List<Object>)j.get("drives"))if(o instanceof Map){Map<String,Object> m=(Map<String,Object>)o;Drive d=new Drive();
                d.at=(long)dbl(m.get("at"));d.km=dbl(m.get("km"));d.rings=num(m.get("rings"));d.cells=num(m.get("cells"));d.best=num(m.get("best"));
                if(m.get("breaks") instanceof List){List<Object> l=(List<Object>)m.get("breaks");for(int k=0;k<Math.min(l.size(),d.breaks.length);k++)d.breaks[k]=num(l.get(k));}
                ints(m.get("care"),d.care);drives.add(d);}}
        catch(IOException|RuntimeException e){/* none yet, or broken: empty */}
        try{for(Map.Entry<String,Object> e:SettingsBackup.parseJson(read(new File(dir,"scores.json"))).entrySet())if(e.getValue() instanceof Number&&!e.getKey().equals("v"))scores.put(e.getKey(),((Number)e.getValue()).doubleValue());}
        catch(IOException|RuntimeException e){/* none yet */}
        try{Map<String,Object> j=SettingsBackup.parseJson(read(new File(dir,"lap.json")));
            if(j.get("laps") instanceof Map)for(Map.Entry<String,Object> e:((Map<String,Object>)j.get("laps")).entrySet())if(e.getValue() instanceof List){
                List<Long> l=new ArrayList<Long>();for(Object o:(List<Object>)e.getValue())if(o instanceof Number)l.add(((Number)o).longValue());
                java.util.Collections.sort(l);laps.put(e.getKey(),l);}}
        catch(IOException|RuntimeException e){/* none yet */}
    }
    private void save(String name,String text){
        dir.mkdirs();File tmp=new File(dir,name+".tmp");
        try{Writer w=new OutputStreamWriter(new FileOutputStream(tmp),"UTF-8");try{w.write(text);}finally{w.close();}
            if(!tmp.renameTo(new File(dir,name))){new File(dir,name).delete();tmp.renameTo(new File(dir,name));}}
        catch(IOException e){/* storage gone: the score is lost, nothing else */}
    }
    static String read(File f)throws IOException{
        StringBuilder b=new StringBuilder();java.io.BufferedReader r=Recorder.reader(f);try{String l;while((l=r.readLine())!=null)b.append(l).append('\n');}finally{r.close();}return b.toString();
    }
    private static int num(Object o){return o instanceof Number?((Number)o).intValue():0;}
    private static double dbl(Object o){return o instanceof Number?((Number)o).doubleValue():0;}
}
