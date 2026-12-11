package com.veloster.vehicle;

import java.util.List;
import java.util.Map;

/**
 * 커스텀 화면 (사용자 레이아웃 1단계, owner 2026-12-11): a layout file made on the phone (or by hand, docs/LAYOUT_FORMAT.md),
 * read once when it arrives and kept as plain arrays the screen (CustomCluster) draws from: no JSON, no map, no parsing in
 * a frame. Data only: tiles on a 12 x 6 grid, each a number, a bar or the gear, a value by its signal id, a theme role
 * colour. Checked like everything that comes from outside: a file over 12 KB, a later format, more than 48 tiles or a
 * weight over 32 is refused with the reason; a tile out of the grid is pulled in, one that overlaps another is dropped,
 * an unknown kind or value draws "—". No Android: host-tested (tests/CustomLayoutTest).
 */
public final class CustomLayout {
    public static final String FORMAT="i30pd-layout";
    public static final int V=1,COLS=12,ROWS=6,MAX_BYTES=12*1024,MAX_TILES=48,MAX_WEIGHT=32,NAME_MAX=24,LABEL_MAX=16;
    public static final float LIMIT=100000;
    /** Tile kinds; OTHER: a kind this build does not know (a later file's gauge, graph, widget): drawn as "—". */
    public static final int NUM=0,BAR=1,GEAR=2,OTHER=3;
    public static final String[] KINDS={"num","bar","gear"};
    /** Theme roles (no #hex in v1: the theme, day / night and the drive mode's colour stay in one place). */
    public static final int ACCENT=0,TEXT=1,MUTED=2,AMBER=3,GREEN=4,DANGER=5;
    public static final String[] COLORS={"accent","text","muted","amber","green","danger"};
    /** A bar's shape (2단계, owner 12-11): key "style" on a "bar" tile, so a build without it draws the plain bar (an unknown
     *  style too). RING 원형 게이지 (240°), ARC 반원 게이지 (180°), VBAR 세로 막대. */
    public static final int PLAIN=0,RING=1,ARC=2,VBAR=3;
    public static final String[] STYLES={"","ring","arc","vbar"};

    // ---- signal ids: ASCII, one per Telemetry index, then the several-value tiles (Tiles 1000+). Added to only: an id is
    // never renamed nor given to another value, so a file keeps its meaning across versions (tests/CustomLayoutTest freezes them).
    static final String[] IDS={"rpm","oil","coolant","wheel_fl","wheel_fr","wheel_rl","wheel_rr","speed","gear_ems","accel",
        "brake","lat_g","lon_g","steer","ambient","power","torque","boost","tire_fl","tire_fr","tire_rl","tire_rr","tcs","esc","abs",
        "soc","battery","steer_rate","elsd","intake","selector","odo","load","yaw","drive_mode","park_brake","throttle","fuel_flow","range",
        "avg_fuel","torque_corr","torque_friction","spark","brake_switch","steer_torque","door_driver","wiper","door_passenger","trunk","hood","turn_left","turn_right","shift_hint",
        "headlamp","tail_lamp","high_beam","clutch_pedal","fuel_level","cat_temp","abs_load","dpf_dp","dpf_temp","dpf_regen","dpf_trigger","dpf_since_km","dpf_avg_km",
        "clutch_odd","clutch_even","dpf_soot","egt_cat","tire_temp_fl","tire_temp_fr","tire_temp_rl","tire_temp_rr","dct_life_odd","dct_life_even","dct_life_low","",
        "mil","run_time","idle_time","drive_time","oil_ecu","dct_shaft_odd","dct_shaft_even","dct_slip_odd","dct_slip_even"};   // 77: a retired slot, no id
    static final String[] BUNDLE_IDS={"tpms","clutch_dct","dpf","corner_min_speed","corner_max_lat","exhaust"};   // Tiles.TIRES .. EXHAUST
    /** A value's id ("" for none). */
    public static String id(int sig){return sig>=0&&sig<IDS.length?IDS[sig]:sig>=Tiles.TIRES&&sig-Tiles.TIRES<BUNDLE_IDS.length?BUNDLE_IDS[sig-Tiles.TIRES]:"";}
    /** The value an id names, or the phone's v2 name for it (Telemetry.LABELS, Korean); -1 for none. */
    public static int signal(String s){
        if(s==null||s.isEmpty())return -1;
        for(int i=0;i<IDS.length;i++)if(IDS[i].equals(s))return i;
        for(int i=0;i<BUNDLE_IDS.length;i++)if(BUNDLE_IDS[i].equals(s))return Tiles.TIRES+i;
        for(int i=0;i<Telemetry.LABELS.length;i++)if(i!=Telemetry.RETIRED_77&&Telemetry.LABELS[i].equals(s))return i;
        return -1;
    }
    /** What a kind costs to draw; the sum is held under MAX_WEIGHT, so a layout draws no heavier than 클래식. */
    static int weight(int kind){return 1;}   // ponytail: a gauge (ring, arc) draws one arc and the number, as a bar its rect: 1 (CustomCostTest); graph 3 when it comes

    public final String name;
    public final int n;
    /** color: a COLORS index, -1 for the kind's own; style: a bar's STYLES index (0 for the rest). */
    public final int[] kind,sig,x,y,w,h,color,style;
    /** The tile's own name (null: the value's caption). */
    public final String[] label;
    /** A bar's scale (NaN: the value's usual one, Tiles.fraction) and the warnings: at or over hi red, at or under lo amber (NaN: the value's own, Tiles.level). */
    public final float[] min,max,hi,lo;
    /** Tiles left out (overlapping another) and tiles drawn as "—" (a kind or value this build does not know): told to the phone. */
    public final int dropped,unknown;
    /** Changes with anything drawn from the layout (the screen's still layer key). */
    public final int hash;

    private CustomLayout(String name,int n,int[] kind,int[] sig,int[] x,int[] y,int[] w,int[] h,int[] color,int[] style,String[] label,float[] min,float[] max,float[] hi,float[] lo,int dropped,int unknown){
        this.name=name;this.n=n;this.kind=kind;this.sig=sig;this.x=x;this.y=y;this.w=w;this.h=h;this.color=color;this.style=style;this.label=label;this.min=min;this.max=max;this.hi=hi;this.lo=lo;
        this.dropped=dropped;this.unknown=unknown;
        int k=name.hashCode();
        for(int i=0;i<n;i++){k=k*31+kind[i];k=k*31+sig[i];k=k*31+x[i];k=k*31+y[i];k=k*31+w[i];k=k*31+h[i];k=k*31+color[i];k=k*31+style[i];k=k*31+(label[i]==null?0:label[i].hashCode());
            k=k*31+Float.floatToIntBits(min[i]);k=k*31+Float.floatToIntBits(max[i]);}
        hash=k;
    }

    /** The layout in a file's text; IllegalArgumentException with the reason (Korean, short) when it is refused. */
    @SuppressWarnings("unchecked")
    public static CustomLayout parse(String text){
        if(text==null||text.isEmpty())throw new IllegalArgumentException("빈 파일");
        if(utf8(text)>MAX_BYTES)throw new IllegalArgumentException("12 KB 초과");
        Map<String,Object> j;
        try{j=SettingsBackup.parseJson(text);}catch(IllegalArgumentException|StackOverflowError e){throw new IllegalArgumentException("JSON 아님");}
        if(!FORMAT.equals(j.get("format")))throw new IllegalArgumentException("레이아웃 파일 아님");
        Object v=j.get("v");
        if(!(v instanceof Integer)||(Integer)v<1)throw new IllegalArgumentException("레이아웃 파일 아님");
        if((Integer)v>V)throw new IllegalArgumentException("앱 업데이트 필요");
        Object g=j.get("grid");
        if(g!=null){if(!(g instanceof Map)||!Integer.valueOf(COLS).equals(((Map<String,Object>)g).get("cols"))||!Integer.valueOf(ROWS).equals(((Map<String,Object>)g).get("rows")))
            throw new IllegalArgumentException("격자는 12×6만");}
        Object ts=j.get("tiles");
        if(!(ts instanceof List)||((List<Object>)ts).isEmpty())throw new IllegalArgumentException("칸 없음");
        List<Object> l=(List<Object>)ts;
        if(l.size()>MAX_TILES)throw new IllegalArgumentException("칸 48개 초과");
        int m=l.size();int[] kind=new int[m],sig=new int[m],x=new int[m],y=new int[m],w=new int[m],h=new int[m],color=new int[m],style=new int[m];String[] label=new String[m];
        float[] min=new float[m],max=new float[m],hi=new float[m],lo=new float[m];boolean[][] used=new boolean[COLS][ROWS];
        int n=0,dropped=0,unknown=0,weight=0;
        for(Object o:l){
            if(!(o instanceof Map)){dropped++;continue;}
            Map<String,Object> t=(Map<String,Object>)o;
            int k=index(KINDS,t.get("kind"));if(k<0)k=OTHER;
            int tw=clamp(num(t.get("w"),1),1,COLS),th=clamp(num(t.get("h"),1),1,ROWS),tx=clamp(num(t.get("x"),0),0,COLS-tw),ty=clamp(num(t.get("y"),0),0,ROWS-th);   // pulled into the grid
            if(!free(used,tx,ty,tw,th)){dropped++;continue;}   // overlapping another (the phone's Pages.set rule)
            weight+=weight(k);if(weight>MAX_WEIGHT)throw new IllegalArgumentException("칸 무게 32 초과");
            for(int a=tx;a<tx+tw;a++)for(int b=ty;b<ty+th;b++)used[a][b]=true;
            int s=k==GEAR?8:signal(t.get("sig") instanceof String?(String)t.get("sig"):null);
            if(k==OTHER||s<0)unknown++;
            kind[n]=k;sig[n]=s;x[n]=tx;y[n]=ty;w[n]=tw;h[n]=th;
            style[n]=k==BAR?Math.max(0,index(STYLES,t.get("style"))):PLAIN;   // an unknown style: the plain bar
            color[n]=index(COLORS,t.get("color"));   // -1: the kind's own (a number white, a bar and the gear the accent)
            label[n]=t.get("label") instanceof String?text((String)t.get("label"),LABEL_MAX):null;if(label[n]!=null&&label[n].isEmpty())label[n]=null;
            min[n]=max[n]=Float.NaN;
            Object r=t.get("range");
            if(r instanceof List&&((List<Object>)r).size()==2){float a=real(((List<Object>)r).get(0)),b=real(((List<Object>)r).get(1));if(a<b){min[n]=a;max[n]=b;}}
            hi[n]=lo[n]=Float.NaN;
            if(t.get("warn") instanceof Map){Map<String,Object> wm=(Map<String,Object>)t.get("warn");hi[n]=real(wm.get("hi"));lo[n]=real(wm.get("lo"));}
            n++;
        }
        if(n==0)throw new IllegalArgumentException("칸 없음");
        String name=j.get("name") instanceof String?text((String)j.get("name"),NAME_MAX):"";
        return new CustomLayout(name,n,kind,sig,x,y,w,h,color,style,label,min,max,hi,lo,dropped,unknown);
    }
    /** parse, or null (a damaged saved value: the screen falls back to DEFAULT). */
    public static CustomLayout orNull(String text){try{return parse(text);}catch(IllegalArgumentException e){return null;}}

    /** The screen before the phone sends one: speed and rpm on top, the engine's temperatures and pressures under them,
     *  the gear in the middle. Also the format's own example (docs/LAYOUT_FORMAT.md). */
    public static final String EXAMPLE="{\"format\":\"i30pd-layout\",\"v\":1,\"name\":\"커스텀 화면\",\"grid\":{\"cols\":12,\"rows\":6},\"tiles\":["
        +"{\"kind\":\"num\",\"sig\":\"speed\",\"x\":0,\"y\":0,\"w\":4,\"h\":2},"
        +"{\"kind\":\"gear\",\"x\":4,\"y\":0,\"w\":4,\"h\":4},"
        +"{\"kind\":\"num\",\"sig\":\"rpm\",\"x\":8,\"y\":0,\"w\":4,\"h\":2},"
        +"{\"kind\":\"bar\",\"sig\":\"coolant\",\"x\":0,\"y\":2,\"w\":2,\"h\":2},"
        +"{\"kind\":\"bar\",\"sig\":\"oil\",\"x\":2,\"y\":2,\"w\":2,\"h\":2},"
        +"{\"kind\":\"bar\",\"sig\":\"boost\",\"x\":8,\"y\":2,\"w\":2,\"h\":2},"
        +"{\"kind\":\"bar\",\"sig\":\"intake\",\"x\":10,\"y\":2,\"w\":2,\"h\":2},"
        +"{\"kind\":\"bar\",\"sig\":\"accel\",\"x\":0,\"y\":4,\"w\":6,\"h\":1,\"color\":\"green\"},"
        +"{\"kind\":\"bar\",\"sig\":\"brake\",\"x\":6,\"y\":4,\"w\":6,\"h\":1,\"color\":\"danger\"},"
        +"{\"kind\":\"num\",\"sig\":\"battery\",\"x\":0,\"y\":5,\"w\":3,\"h\":1},"
        +"{\"kind\":\"num\",\"sig\":\"avg_fuel\",\"x\":3,\"y\":5,\"w\":3,\"h\":1},"
        +"{\"kind\":\"num\",\"sig\":\"range\",\"x\":6,\"y\":5,\"w\":3,\"h\":1},"
        +"{\"kind\":\"num\",\"sig\":\"ambient\",\"x\":9,\"y\":5,\"w\":3,\"h\":1}]}";
    public static final CustomLayout DEFAULT=parse(EXAMPLE);

    /** The phone's tile (Pages.Tile) as a v1 tile, appended to b: kind "num" "bar" "gear", a bar's style ("ring" "arc"
     *  "vbar", null or "" for the plain bar), its value by name (Telemetry.LABELS) as the id, NaN for none. */
    public static void tile(StringBuilder b,String kind,String style,String key,String name,int x,int y,int w,int h,double min,double max,double hi,double lo){
        if(b.charAt(b.length()-1)!='[')b.append(',');
        b.append("{\"kind\":");str(b,kind);
        if(style!=null&&!style.isEmpty()){b.append(",\"style\":");str(b,style);}
        if(!kind.equals("gear")){int s=signal(key);b.append(",\"sig\":");str(b,s>=0?id(s):key==null?"":key);}   // a name this build lacks goes as it is: a later car may know it
        b.append(",\"x\":").append(x).append(",\"y\":").append(y).append(",\"w\":").append(w).append(",\"h\":").append(h);
        if(name!=null&&!name.isEmpty()){b.append(",\"label\":");str(b,text(name,LABEL_MAX));}
        if(!Double.isNaN(min)&&!Double.isNaN(max)&&min<max)b.append(",\"range\":[").append(n(min)).append(',').append(n(max)).append(']');
        if(!Double.isNaN(hi)||!Double.isNaN(lo))b.append(",\"warn\":{\"hi\":").append(n(hi)).append(",\"lo\":").append(n(lo)).append('}');
        b.append('}');
    }
    /** A file's head up to its tiles' "[": the phone adds tile() after it and closes with "]}". */
    public static StringBuilder head(String name){
        StringBuilder b=new StringBuilder("{\"format\":\"").append(FORMAT).append("\",\"v\":").append(V).append(",\"name\":");str(b,text(name==null?"":name,NAME_MAX));
        return b.append(",\"grid\":{\"cols\":").append(COLS).append(",\"rows\":").append(ROWS).append("},\"tiles\":[");
    }

    /** The web editor's link (docs/layout/, its QR code): the file deflated (raw) and base64url after "d=". The phone's
     *  scanner and the link opening the app (i30pd://layout?d=…) read the same. */
    public static final String LINK="https://sung9155.github.io/i30-pd-dashboard/layout/#d=";
    /** The file in a scanned QR code or a link: what follows "d=" inflated; IllegalArgumentException("QR 형식 아님") for
     *  anything else, also when it would inflate past MAX_BYTES (checked again by parse). */
    public static String unpack(String link){
        int at=link==null?-1:Math.max(link.lastIndexOf("#d="),link.lastIndexOf("?d="));
        if(at<0)throw new IllegalArgumentException("QR 형식 아님");
        String d=link.substring(at+3);int amp=d.indexOf('&');if(amp>=0)d=d.substring(0,amp);
        byte[] raw=new byte[d.length()*3/4+3];int n=0,bits=0,acc=0;
        for(int i=0;i<d.length();i++){char c=d.charAt(i);
            int v=c>='A'&&c<='Z'?c-'A':c>='a'&&c<='z'?c-'a'+26:c>='0'&&c<='9'?c-'0'+52:c=='-'||c=='+'?62:c=='_'||c=='/'?63:c=='='?-2:-1;
            if(v==-2)break;if(v<0)throw new IllegalArgumentException("QR 형식 아님");
            acc=acc<<6|v;bits+=6;if(bits>=8){bits-=8;raw[n++]=(byte)(acc>>bits);}}
        java.util.zip.Inflater z=new java.util.zip.Inflater(true);
        try{z.setInput(raw,0,n+1);   // +1: the dummy byte nowrap asks for (Inflater)
            byte[] out=new byte[MAX_BYTES+1];int got=0;
            while(got<out.length&&!z.finished()){int k=z.inflate(out,got,out.length-got);if(k==0&&(z.needsInput()||z.needsDictionary()))break;got+=k;}
            if(!z.finished())throw new IllegalArgumentException(got>MAX_BYTES?"12 KB 초과":"QR 형식 아님");
            return new String(out,0,got,java.nio.charset.StandardCharsets.UTF_8);}
        catch(java.util.zip.DataFormatException e){throw new IllegalArgumentException("QR 형식 아님");}
        finally{z.end();}
    }

    // ---- small helpers --------------------------------------------------------------------------------------------
    private static boolean free(boolean[][] used,int x,int y,int w,int h){for(int a=x;a<x+w;a++)for(int b=y;b<y+h;b++)if(used[a][b])return false;return true;}
    private static int index(String[] names,Object o){if(o instanceof String)for(int i=0;i<names.length;i++)if(names[i].equals(o))return i;return -1;}
    private static int clamp(int v,int a,int b){return Math.max(a,Math.min(b,v));}
    private static int num(Object o,int d){if(!(o instanceof Number))return d;double v=((Number)o).doubleValue();return Double.isNaN(v)?d:(int)Math.max(-1000,Math.min(1000,v));}
    /** A number within ±LIMIT, else NaN (none). */
    private static float real(Object o){if(!(o instanceof Number))return Float.NaN;double v=((Number)o).doubleValue();return v>=-LIMIT&&v<=LIMIT?(float)v:Float.NaN;}
    /** Control characters out, at most max characters. */
    static String text(String s,int max){
        StringBuilder b=new StringBuilder();
        for(int i=0;i<s.length()&&b.length()<max;i++){char c=s.charAt(i);if(c>=0x20&&c!=0x7f&&!(c>=0x80&&c<0xa0))b.append(c);}
        return b.toString().trim();
    }
    private static int utf8(String s){int n=0;for(int i=0;i<s.length();i++){char c=s.charAt(i);n+=c<0x80?1:c<0x800?2:Character.isSurrogate(c)?2:3;}return n;}
    private static String n(double d){return Double.isNaN(d)||d<-LIMIT||d>LIMIT?"null":d==Math.rint(d)?String.valueOf((long)d):String.format(java.util.Locale.US,"%.4f",d).replaceAll("0+$","");}
    private static void str(StringBuilder b,String s){b.append('"');for(char c:s.toCharArray()){if(c=='"'||c=='\\')b.append('\\').append(c);else if(c<0x20)b.append(String.format(java.util.Locale.US,"\\u%04x",(int)c));else b.append(c);}b.append('"');}
}
