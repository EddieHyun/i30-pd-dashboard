package com.i30pd.seconddisplay;

import java.util.ArrayList;
import java.util.List;

/** 승차감 (리포트's score, 매끄러움 until 0.33, DriveLog; the 매끄러움 콤보 game page left the app 2026-12-09): one drive's score from the car's own values (OBD speed, G, brake pressure, pedal), never a clock.
 *  The counted distance is cut into 100 m cells. A cell with |G| under 0.25, a calm jerk and no harsh moment is a ring,
 *  and rings in a row are the combo; a cell that is not breaks it (no penalty). Only distance at 5 to 120 km/h counts, so
 *  speed earns nothing (per distance, never per time) and creeping in a queue earns nothing either. A harsh moment (brake
 *  pressure rising fast, a launch, a sharp turn, a pedal stab) breaks the combo at once at any speed. Each break keeps its
 *  kind and value only (no position). Score = rings / cells as a percentage. Plain Java: host-tested. */
public final class SmoothCombo {
    // ponytail: first guesses from the 2026-10-29 10-minute drive log (SmoothComboTest prints the spread); tune after a real drive.
    public static final double CELL_M=100,MIN_KMH=5,MAX_KMH=120,G_MAX=0.25,JERK_MAX=1.0,BRAKE_RATE=30,LAUNCH_G=0.3,TURN_G=0.35,PEDAL_RATE=150;
    /** The window rates are taken over (ms), and the longest gap between two lines still driven through. */
    public static final long WIN_MS=300,GAP_MS=1500;
    public static final int BRAKE=0,LAUNCH=1,TURN=2,PEDAL=3,G=4,JERK=5;
    public static final String[] NAMES={"급제동","급출발","급핸들","급페달","큰 G","출렁임"},UNITS={"bar/s","G","G","%/s","G","G/s"};

    /** A broken combo: what, how much, and the combo it ended. */
    public static final class Break{
        public final int kind,combo;public final double val;
        public Break(int kind,double val,int combo){this.kind=kind;this.val=val;this.combo=combo;}
    }
    public int rings,cells,combo,best;
    /** Counted distance (5..120 km/h) in metres. */
    public double counted;
    public long startAt,lastAt;
    public final List<Break> breaks=new ArrayList<Break>();
    /** This kilometre's ten cells: 0 not yet, 1 ring, 2 missed. */
    public final int[] km=new int[10];
    /** The last G (for the circle), NaN when not known. */
    public double lat=Double.NaN,lon=Double.NaN;
    public static final int MAX_BREAKS=200;

    private double cellM,cellG,cellJerk;private int cellKind=-1;private double cellVal;
    private final long[] t=new long[32];private final double[] la=new double[32],lo=new double[32],br=new double[32],pe=new double[32];private int n,head;
    private long prevAt;

    public SmoothCombo(long now){startAt=now;}

    public int pct(){return cells==0?0:(int)Math.round(rings*100.0/cells);}
    public double km(){return counted/1000;}

    /** One state line. Missing values are NaN. */
    public void feed(long now,double v,double lat,double lon,double brake,double pedal){
        this.lat=lat;this.lon=lon;
        double dt=prevAt>0&&now>prevAt&&now-prevAt<=GAP_MS?(now-prevAt)/1000.0:0;prevAt=now;
        boolean move=!Double.isNaN(v)&&v>0;if(move)lastAt=now;
        // rates over the last WIN_MS: the newest earlier line at least that old
        int old=-1;for(int i=0;i<n;i++){int k=(head-1-i+32)%32;if(now-t[k]>=WIN_MS){old=k;break;}}
        if(old>=0&&now-t[old]<=GAP_MS&&move){
            double w=(now-t[old])/1000.0;
            harsh(BRAKE,rate(brake,br[old],w));
            if(!Double.isNaN(lon)&&lon>=LAUNCH_G)harsh(LAUNCH,lon);
            if(!Double.isNaN(lat)&&Math.abs(lat)>=TURN_G)harsh(TURN,Math.abs(lat));
            harsh(PEDAL,rate(pedal,pe[old],w));
            if(counting(v)&&!Double.isNaN(lat)&&!Double.isNaN(lon)&&!Double.isNaN(la[old])&&!Double.isNaN(lo[old]))
                cellJerk=Math.max(cellJerk,Math.hypot(lat-la[old],lon-lo[old])/w);
        }
        t[head]=now;la[head]=lat;lo[head]=lon;br[head]=brake;pe[head]=pedal;head=(head+1)%32;if(n<32)n++;
        if(!counting(v))return;
        if(!Double.isNaN(lat)&&!Double.isNaN(lon))cellG=Math.max(cellG,Math.hypot(lat,lon));
        cellM+=v/3.6*dt;counted+=v/3.6*dt;
        if(cellM>=CELL_M){cellM-=CELL_M;close();}
    }
    private static boolean counting(double v){return !Double.isNaN(v)&&v>=MIN_KMH&&v<=MAX_KMH;}
    /** Rise per second (falls do not count), NaN when either end is missing. */
    private static double rate(double now,double then,double w){return Double.isNaN(now)||Double.isNaN(then)?Double.NaN:(now-then)/w;}
    private void harsh(int kind,double val){
        if(Double.isNaN(val))return;
        double lim=kind==BRAKE?BRAKE_RATE:kind==PEDAL?PEDAL_RATE:0;
        if(lim>0&&val<lim)return;
        if(cellKind>=0)return;   // one break a cell: the first harsh moment
        cellKind=kind;cellVal=val;
        addBreak(kind,val);combo=0;
    }
    private void addBreak(int kind,double val){if(breaks.size()>=MAX_BREAKS)breaks.remove(0);breaks.add(new Break(kind,val,combo));}
    /** A full cell: a ring, or the combo ends (a harsh moment already broke it). */
    private void close(){
        int slot=cells%10;if(slot==0)java.util.Arrays.fill(km,0);
        cells++;
        if(cellKind<0&&cellG<G_MAX&&cellJerk<JERK_MAX){rings++;combo++;best=Math.max(best,combo);km[slot]=1;}
        else{km[slot]=2;if(cellKind<0){boolean g=cellG>=G_MAX;addBreak(g?G:JERK,g?cellG:cellJerk);combo=0;}}
        cellKind=-1;cellG=0;cellJerk=0;
    }
    /** Cells finished this kilometre (0..10; 10 shows as a full row until the next one starts). */
    public int kmDone(){return cells==0?0:cells%10==0?10:cells%10;}
    /** Kept while driving (DriveLog) and read back after a restart: the totals, this kilometre and the breaks; wall is
     *  when it was kept. The cell under way and the rate windows start over. */
    public long wall;
    public String json(long wall){
        StringBuilder b=new StringBuilder("{\"v\":1,\"wall\":").append(wall).append(",\"rings\":").append(rings).append(",\"cells\":").append(cells)
            .append(",\"combo\":").append(combo).append(",\"best\":").append(best).append(",\"counted\":").append(String.format(java.util.Locale.US,"%.1f",counted)).append(",\"km\":[");
        for(int i=0;i<10;i++){if(i>0)b.append(',');b.append(km[i]);}
        b.append("],\"breaks\":[");
        for(int i=0;i<breaks.size();i++){Break k=breaks.get(i);if(i>0)b.append(',');b.append('[').append(k.kind).append(',').append(String.format(java.util.Locale.US,"%.3f",k.val)).append(',').append(k.combo).append(']');}
        return b.append("]}\n").toString();
    }
    /** From json(); null when it is not one. */
    @SuppressWarnings("unchecked")
    public static SmoothCombo of(java.util.Map<String,Object> m,long now){
        if(m==null||!(m.get("cells") instanceof Number))return null;
        SmoothCombo s=new SmoothCombo(now);s.wall=n(m.get("wall"));s.rings=(int)n(m.get("rings"));s.cells=(int)n(m.get("cells"));s.combo=(int)n(m.get("combo"));s.best=(int)n(m.get("best"));
        s.counted=m.get("counted") instanceof Number?((Number)m.get("counted")).doubleValue():0;
        if(m.get("km") instanceof List){List<Object> l=(List<Object>)m.get("km");for(int i=0;i<Math.min(10,l.size());i++)s.km[i]=(int)n(l.get(i));}
        if(m.get("breaks") instanceof List)for(Object o:(List<Object>)m.get("breaks"))if(o instanceof List&&((List<Object>)o).size()>=3){List<Object> l=(List<Object>)o;
            int k=(int)n(l.get(0));if(k>=0&&k<NAMES.length)s.breaks.add(new Break(k,((Number)l.get(1)).doubleValue(),(int)n(l.get(2))));}
        return s;
    }
    private static long n(Object o){return o instanceof Number?((Number)o).longValue():0;}
    /** How many breaks of each kind. */
    public int[] counts(){int[] c=new int[NAMES.length];for(Break b:breaks)c[b.kind]++;return c;}
}
