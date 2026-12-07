package com.i30pd.seconddisplay;

import com.veloster.vehicle.ClusterPicker;
import com.veloster.vehicle.SettingsBackup;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The phone's pages, two sets: landscape and portrait (turning the phone shows the other set; each keeps its own page).
 *  A page is a dashboard screen (ClusterPicker number, drawn by PitRenderer), a floating-window shape (FloatPanel), or
 *  tiles on a grid: landscape 12 x 6 cells, portrait 6 x 12. A tile is a number, a bar, a graph over the last minute or
 *  the gear; one tile drawer serves both sets, only the placement differs. Saved, exported and imported as JSON.
 *  Plain Java: host-tested. */
public final class Pages {
    public static final int DASH=0,FLOAT=1,FREE=2;
    public static final int LAND_COLS=12,LAND_ROWS=6,PORT_COLS=6,PORT_ROWS=12;
    public static int cols(boolean portrait){return portrait?PORT_COLS:LAND_COLS;}
    public static int rows(boolean portrait){return portrait?PORT_ROWS:LAND_ROWS;}
    /** Tile kinds. */
    public static final int NUM=0,BAR=1,GRAPH=2,GEAR=3;
    public static final String[] KINDS={"num","bar","graph","gear"},KIND_NAMES={"숫자","막대","그래프 (1분)","단수"};

    public static final class Tile {
        /** The value's label in the outlet (Telemetry.LABELS, or a newer head unit's); GEAR ignores it. */
        public String key="",name="";public int kind=NUM,x,y,w=3,h=2;
        /** Warn at or over hi, at or under lo (NaN: none); sound: beep when it starts. */
        public double hi=Double.NaN,lo=Double.NaN;public boolean sound=true;
        /** A bar's or graph's scale (NaN: the value's usual range, range()). */
        public double min=Double.NaN,max=Double.NaN;
        /** 1 over hi, -1 under lo, 0 fine or no value. */
        public int warn(Double v){if(v==null||v.isNaN())return 0;if(!Double.isNaN(hi)&&v>=hi)return 1;if(!Double.isNaN(lo)&&v<=lo)return -1;return 0;}
        public String title(){return name!=null&&!name.isEmpty()?name:kind==GEAR?"단수":key;}
        public double[] scale(){double[] r=range(key);return new double[]{Double.isNaN(min)?r[0]:min,Double.isNaN(max)?r[1]:max};}
    }
    /** A bar's usual range for a value. */
    public static double[] range(String key){
        if(key.equals("엔진 회전수"))return new double[]{0,7000};
        if(key.equals("차량 속도"))return new double[]{0,240};
        if(key.startsWith("부스트"))return new double[]{-1,2};
        if(key.equals("브레이크 압력"))return new double[]{0,80};
        if(key.equals("횡가속")||key.equals("종가속"))return new double[]{-1.2,1.2};
        if(key.contains("온도")||key.startsWith("유온"))return new double[]{0,150};
        if(key.equals("배터리 전압"))return new double[]{10,16};
        return new double[]{0,100};
    }
    public static final class Page {
        public int type=DASH,screen=8,shape=1;public String name="";
        public List<Tile> tiles=new ArrayList<Tile>();
        /** A 계기판 page in its own placement (null: the whole car screen, WHOLE). Rows top to bottom, each
         *  {share of the width, x,y,w,h, x,y,w,h, ...}: pieces of the car screen (800 x 480 units, the same PitRenderer
         *  drawing) side by side filling that share. Only the placement is the phone's; the drawing is the dashboard's. */
        public float[][] rows;
    }
    /** The car screen whole, one piece: what a page without its own placement shows. */
    public static final float[][] WHOLE={{1,0,0,800,480}};
    /** How a placement fills a w x h screen of any shape, nothing stretched on one axis: {src x,y,w,h, dst x,y,w,h, piece}.
     *  Rows grow (a row narrower than the width widens first) or shrink together to the height; what is left goes into even
     *  gaps, between rows and between a row's pieces. Fills come first (piece 0): the screen's background corner under all,
     *  then each row's band from the car screen's own left edge at its first piece's height (the header's or the page's
     *  background), pieces top-aligned,
     *  so no strip is left empty; the pieces (1) go over them. */
    public static List<float[]> cut(float[][] rows,float w,float h){
        if(rows==null)rows=WHOLE;
        int n=rows.length;float[] sw=new float[n],sh=new float[n],y0=new float[n],k=new float[n];
        for(int r=0;r<n;r++){for(int i=1;i+3<rows[r].length;i+=4){sw[r]+=rows[r][i+2];sh[r]=Math.max(sh[r],rows[r][i+3]);}if(rows[r].length>4)y0[r]=rows[r][2];}
        float t=1,tmax=1;for(int r=0;r<n;r++)if(rows[r][0]>0)tmax=Math.max(tmax,1/rows[r][0]);
        float tall=tall(rows,sw,sh,w,1,k);
        if(tall>h){for(int r=0;r<n;r++)k[r]*=h/tall;}
        else if(tall(rows,sw,sh,w,tmax,k)<=h)t=tmax;
        else{float lo=1,hi=tmax;for(int i=0;i<30;i++){t=(lo+hi)/2;if(tall(rows,sw,sh,w,t,k)>h)hi=t;else lo=t;}t=lo;tall(rows,sw,sh,w,t,k);}
        float used=0;int live=0;for(int r=0;r<n;r++)if(sw[r]>0){used+=sh[r]*k[r];live++;}
        float gap=live>1?Math.max(0,h-used)/(live-1):0,y=live>1?0:Math.max(0,h-used)/2;
        List<float[]> out=new ArrayList<float[]>(),pieces=new ArrayList<float[]>();
        out.add(new float[]{799,479,1,1,0,0,w,h,0});
        for(int r=0;r<n;r++){if(sw[r]<=0)continue;float[] row=rows[r];int m=(row.length-1)/4;
            float rh=sh[r]*k[r],left=w-sw[r]*k[r],x=m>1?0:left/2,gx=m>1?left/(m-1):0;
            out.add(new float[]{0,y0[r],1,sh[r],0,y,w,rh,0});
            for(int i=1;i+3<row.length;i+=4){pieces.add(new float[]{row[i],row[i+1],row[i+2],row[i+3],x,y,row[i+2]*k[r],row[i+3]*k[r],1});x+=row[i+2]*k[r]+gx;}
            y+=rh+gap;}
        out.addAll(pieces);
        return out;
    }
    /** The rows' height when a share s grows to min(1, s*t); each row's scale into k. */
    private static float tall(float[][] rows,float[] sw,float[] sh,float w,float t,float[] k){
        float y=0;for(int r=0;r<rows.length;r++){if(sw[r]<=0){k[r]=0;continue;}k[r]=w*Math.min(1,rows[r][0]*t)/sw[r];y+=sh[r]*k[r];}return y;
    }
    public final List<Page> land=new ArrayList<Page>(),port=new ArrayList<Page>();
    public List<Page> of(boolean portrait){return portrait?port:land;}

    private static Tile t(int kind,String key,String name,int x,int y,int w,int h){Tile t=new Tile();t.kind=kind;t.key=key;t.name=name;t.x=x;t.y=y;t.w=w;t.h=h;return t;}
    private static Tile warn(Tile t,double hi,double lo){t.hi=hi;t.lo=lo;return t;}
    private static Page free(String name,Tile... ts){Page p=new Page();p.type=FREE;p.name=name;for(Tile t:ts)p.tiles.add(t);return p;}
    private static final double N=Double.NaN;
    private static Page dash(int screen,float[]... rows){Page d=new Page();d.type=DASH;d.screen=screen;d.rows=rows;return d;}
    /** 전체 조망's 20 cards (5 x 4 at 155 x 104 units), three to a row. */
    private static float[][] overview(){
        float[][] r=new float[7][];
        for(int i=0;i<20;i+=3){int n=Math.min(3,20-i);float[] row=new float[1+4*n];row[0]=1;   // the short last row too: its cards grow
            for(int j=0;j<n;j++){int c=(i+j)%5,q=(i+j)/5;row[1+4*j]=14+155*c;row[2+4*j]=56+104*q;row[3+4*j]=155;row[4+4*j]=104;}
            r[i/3]=row;}
        return r;
    }
    /** First run. Landscape: 주행 tiles, 그래프, the dashboard's 레이스 · F1 · 클래식 · 전체 조망 · RPM, the floating card. Portrait (its own
     *  designs for a tall screen): 기본, 주행, 그래프 tiles, then the dashboard's 전체 조망 · F1 · 레이스 · 클래식 re-stacked
     *  from the same drawing (cut()). */
    public static Pages defaults(){
        Pages p=new Pages();
        p.land.add(free("주행",t(NUM,"차량 속도","속도",0,0,3,3),t(NUM,"엔진 회전수","RPM",3,0,3,3),t(NUM,"부스트 (계산)","부스트",6,0,3,3),warn(t(NUM,"냉각수 온도","수온",9,0,3,3),110,N),
            warn(t(NUM,"유온 (ECU 후보)","유온",0,3,3,3),130,N),t(NUM,"흡기 온도","흡기온",3,3,3,3),warn(t(NUM,"DCT 홀수단 클러치 온도","클러치 홀",6,3,3,3),150,N),warn(t(NUM,"배터리 전압","배터리",9,3,3,3),N,11.8)));
        p.land.add(free("그래프",t(GRAPH,"엔진 회전수","RPM",0,0,8,2),t(GRAPH,"부스트 (계산)","부스트",0,2,8,2),t(GRAPH,"차량 속도","속도",0,4,8,2),
            t(GEAR,"","단수",8,0,4,3),warn(t(NUM,"냉각수 온도","수온",8,3,2,3),110,N),t(NUM,"흡기 온도","흡기온",10,3,2,3)));
        for(int s:new int[]{5,3,8,ClusterPicker.TAXI,0})p.land.add(dash(s,landRows(s)));
        Page fl=new Page();fl.type=FLOAT;fl.shape=1;p.land.add(fl);
        p.port.add(free("기본",t(NUM,"차량 속도","속도",0,0,4,3),t(GEAR,"","단수",4,0,2,3),t(BAR,"엔진 회전수","RPM",0,3,6,1),
            t(NUM,"부스트 (계산)","부스트",0,4,3,2),warn(t(NUM,"냉각수 온도","수온",3,4,3,2),110,N),
            warn(t(NUM,"유온 (ECU 후보)","유온",0,6,3,2),130,N),t(NUM,"흡기 온도","흡기온",3,6,3,2),
            warn(t(NUM,"배터리 전압","배터리",0,8,3,2),N,11.8),warn(t(NUM,"연료 잔량","연료",3,8,3,2),N,10),
            t(NUM,"외기 온도","외기온",0,10,3,2),t(NUM,"주행가능거리","주행가능",3,10,3,2)));
        p.port.add(free("주행",t(GEAR,"","단수",0,0,2,3),t(NUM,"차량 속도","속도",2,0,4,3),
            t(BAR,"엔진 회전수","RPM",0,3,6,1),t(BAR,"가속 페달","가속",0,4,6,1),t(BAR,"브레이크 압력","브레이크",0,5,6,1),t(BAR,"부스트 (계산)","부스트",0,6,6,1),
            t(NUM,"횡가속","횡 G",0,7,2,2),t(NUM,"종가속","종 G",2,7,2,2),t(NUM,"조향각","조향",4,7,2,2),
            t(NUM,"토크 (계산)","토크",0,9,3,3),warn(t(NUM,"DCT 홀수단 클러치 온도","클러치 홀",3,9,3,3),150,N)));
        p.port.add(free("그래프",t(GRAPH,"엔진 회전수","RPM",0,0,6,3),t(GRAPH,"차량 속도","속도",0,3,6,3),t(GRAPH,"부스트 (계산)","부스트",0,6,6,3),
            warn(t(NUM,"냉각수 온도","수온",0,9,2,3),110,N),warn(t(NUM,"유온 (ECU 후보)","유온",2,9,2,3),130,N),t(NUM,"흡기 온도","흡기온",4,9,2,3)));
        for(int s:new int[]{0,3,5,8,ClusterPicker.TAXI})p.port.add(dash(s,portRows(s)));
        return p;
    }

    /** A screen's own placement for the set (null: WHOLE): the dashboard's panels as they are, only placed for the shape.
     *  Without the dashboard's header (clock and tabs): the phone's own bar has the page and the time. Landscape: the panel
     *  columns spread apart on a wider phone. Portrait: re-stacked. */
    public static float[][] rowsFor(int screen,boolean portrait){return portrait?portRows(screen):landRows(screen);}
    private static float[][] landRows(int s){
        switch(s){
            case 0:{float[][] r=new float[4][];
                for(int q=0;q<4;q++){r[q]=new float[21];r[q][0]=1;for(int c=0;c<5;c++){r[q][1+4*c]=14+155*c;r[q][2+4*c]=56+104*q;r[q][3+4*c]=155;r[q][4+4*c]=104;}}
                return r;}
            case 3:return new float[][]{{1,0,52,800,64},{1,0,116,288,256,288,116,224,256,512,116,288,256},{1,0,372,400,62,400,372,400,62},{1,0,434,400,46,400,434,400,46}};
            case 5:return new float[][]{{1,0,52,800,50},{1,0,102,304,348,304,102,192,348,496,102,304,348},{1,0,450,800,30}};
            case 8:return new float[][]{{1,0,52,800,82},{1,0,134,266,258,266,134,268,258,534,134,266,258},{1,0,392,800,88}};
            case ClusterPicker.TAXI:return new float[][]{{1,0,52,530,244,530,52,270,236},{1,0,296,530,184,530,288,270,184}};   // the meter | radio / receipt in two rows (fare window | cells and button; the receipt cut above 합계), so a tall phone spreads them instead of banding
            default:return null;}
    }
    private static float[][] portRows(int s){
        switch(s){
            case 0:return overview();
            case 3:return new float[][]{{1,0,56,800,58},{.7f,288,116,224,256},{1,10,116,274,248,516,116,274,248},{1,10,370,394,64},{1,398,370,394,64},{1,0,434,400,46},{1,400,434,400,46}};
            case 5:return new float[][]{{1,0,54,800,46},{1,10,102,294,348,304,102,192,348},{.6f,498,102,292,348},{1,0,450,400,30},{1,400,450,400,30}};
            case 8:return new float[][]{{1,0,54,800,76},{.8f,266,136,268,256},{1,10,136,256,256,534,136,256,256},{1,0,392,400,84},{1,400,392,400,84}};
            case ClusterPicker.TAXI:return new float[][]{{1,8,54,522,420},{.35f,532,56,260,404}};   // the meter over the radio / receipt
            default:return null;}
    }
    /** The dashboard screens a page can show: every PitRenderer page (not 게이지·그래프, which need the car's own
     *  layouts, nor 내 차 · 네온 드라이브, their own views). */
    public static List<Integer> dashScreens(){
        List<Integer> l=new ArrayList<Integer>();
        for(int s=0;s<ClusterPicker.COUNT;s++)if(ClusterPicker.has(s)&&s!=ClusterPicker.GAUGES&&s!=ClusterPicker.GRAPHS&&s!=ClusterPicker.CAR3D&&s!=ClusterPicker.NEON_DRIVE&&!ClusterPicker.NAMES[s].isEmpty())l.add(s);
        return l;
    }
    /** A tile of w x h where it first fits (row by row), added, or null when the grid is full. */
    public static Tile place(List<Tile> tiles,int cols,int rows,int w,int h){
        for(int y=0;y+h<=rows;y++)for(int x=0;x+w<=cols;x++)if(free(tiles,null,x,y,w,h)){Tile t=new Tile();t.x=x;t.y=y;t.w=w;t.h=h;tiles.add(t);return t;}
        return null;
    }
    static boolean free(List<Tile> tiles,Tile skip,int x,int y,int w,int h){
        for(Tile o:tiles)if(o!=skip&&x<o.x+o.w&&o.x<x+w&&y<o.y+o.h&&o.y<y+h)return false;return true;
    }
    /** Move or resize within the grid; refused (false, unchanged) when it would cover another tile. */
    public static boolean set(List<Tile> tiles,Tile t,int x,int y,int w,int h,int cols,int rows){
        w=Math.max(1,Math.min(cols,w));h=Math.max(1,Math.min(rows,h));x=Math.max(0,Math.min(cols-w,x));y=Math.max(0,Math.min(rows-h,y));
        if(!free(tiles,t,x,y,w,h))return false;
        t.x=x;t.y=y;t.w=w;t.h=h;return true;
    }
    public static void move(List<Page> l,int from,int to){if(from<0||to<0||from>=l.size()||to>=l.size())return;l.add(to,l.remove(from));}
    /** Every key a graph tile draws (the history kept for them). */
    public java.util.Set<String> graphKeys(){
        java.util.Set<String> s=new java.util.HashSet<String>();
        for(List<Page> l:new List[]{land,port})for(Object o:l){Page p=(Page)o;for(Tile t:p.tiles)if(t.kind==GRAPH)s.add(t.key);}
        return s;
    }

    // ---- JSON ----
    public String toJson(){
        StringBuilder b=new StringBuilder("{\"app\":\"i30pd-seconddisplay\",\"v\":2,\"land\":");
        set(b,land);b.append(",\"port\":");set(b,port);
        return b.append("\n}\n").toString();
    }
    private static void set(StringBuilder b,List<Page> l){
        b.append('[');
        for(int i=0;i<l.size();i++){Page p=l.get(i);if(i>0)b.append(',');
            b.append("\n {\"type\":\"").append(p.type==DASH?"dash":p.type==FLOAT?"float":"free").append("\",\"name\":").append(q(p.name));
            if(p.type==DASH)b.append(",\"screen\":").append(p.screen);
            if(p.type==DASH&&p.rows!=null){b.append(",\"rows\":[");
                for(int j=0;j<p.rows.length;j++){if(j>0)b.append(',');b.append('[');for(int k=0;k<p.rows[j].length;k++){if(k>0)b.append(',');b.append(n(p.rows[j][k]));}b.append(']');}
                b.append(']');}
            if(p.type==FLOAT)b.append(",\"shape\":").append(p.shape);
            if(p.type==FREE){b.append(",\"tiles\":[");
                for(int j=0;j<p.tiles.size();j++){Tile t=p.tiles.get(j);if(j>0)b.append(',');
                    b.append("\n  {\"kind\":\"").append(KINDS[t.kind]).append("\",\"key\":").append(q(t.key)).append(",\"name\":").append(q(t.name))
                     .append(",\"x\":").append(t.x).append(",\"y\":").append(t.y).append(",\"w\":").append(t.w).append(",\"h\":").append(t.h)
                     .append(",\"hi\":").append(n(t.hi)).append(",\"lo\":").append(n(t.lo)).append(",\"min\":").append(n(t.min)).append(",\"max\":").append(n(t.max))
                     .append(",\"sound\":").append(t.sound).append('}');}
                b.append(']');}
            b.append('}');}
        b.append(']');
    }
    private static String n(double d){return Double.isNaN(d)?"null":String.format(Locale.US,"%.4f",d).replaceAll("0+$","").replaceAll("\\.$",".0");}
    static String q(String s){
        StringBuilder b=new StringBuilder("\"");
        for(char c:(s==null?"":s).toCharArray()){if(c=='"'||c=='\\')b.append('\\').append(c);else if(c<0x20)b.append(String.format("\\u%04x",(int)c));else b.append(c);}
        return b.append('"').toString();
    }
    /** IllegalArgumentException when it is not our JSON (nothing is replaced then). A set the file lacks is the default's. */
    public static Pages parse(String text){
        Map<String,Object> j=SettingsBackup.parseJson(text);
        if(!(j.get("land") instanceof List)&&!(j.get("port") instanceof List))throw new IllegalArgumentException("no pages");
        Pages out=new Pages(),def=defaults();
        if(!pages(j.get("land"),out.land,false))out.land.addAll(def.land);
        if(!pages(j.get("port"),out.port,true))out.port.addAll(def.port);
        return out;
    }
    @SuppressWarnings("unchecked")
    private static boolean pages(Object ps,List<Page> out,boolean portrait){
        if(!(ps instanceof List))return false;
        for(Object o:(List<Object>)ps){if(!(o instanceof Map))continue;Map<String,Object> m=(Map<String,Object>)o;Page p=new Page();
            String t=String.valueOf(m.get("type"));p.type=t.equals("free")?FREE:t.equals("float")?FLOAT:DASH;
            p.name=str(m.get("name"));p.screen=num(m.get("screen"),8);p.shape=num(m.get("shape"),1);
            if(p.type==DASH&&m.get("rows") instanceof List){List<float[]> rs=new ArrayList<float[]>();
                for(Object r:(List<Object>)m.get("rows"))if(r instanceof List&&((List<Object>)r).size()>=5){List<Object> l=(List<Object>)r;float[] f=new float[1+(l.size()-1)/4*4];
                    for(int k=0;k<f.length;k++){float v=(float)dbl(l.get(k));f[k]=Float.isNaN(v)?0:Math.max(0,v);}if(f[0]>0)rs.add(f);}
                if(!rs.isEmpty())p.rows=rs.toArray(new float[0][]);}
            if(p.type==FREE&&m.get("tiles") instanceof List)for(Object e:(List<Object>)m.get("tiles")){if(!(e instanceof Map))continue;Map<String,Object> tm=(Map<String,Object>)e;Tile x=new Tile();
                x.key=str(tm.get("key"));x.name=str(tm.get("name"));x.hi=dbl(tm.get("hi"));x.lo=dbl(tm.get("lo"));x.min=dbl(tm.get("min"));x.max=dbl(tm.get("max"));x.sound=!Boolean.FALSE.equals(tm.get("sound"));
                x.kind=Math.max(0,java.util.Arrays.asList(KINDS).indexOf(str(tm.get("kind"))));
                if(set(p.tiles,x,num(tm.get("x"),0),num(tm.get("y"),0),num(tm.get("w"),3),num(tm.get("h"),2),cols(portrait),rows(portrait)))p.tiles.add(x);}   // an overlapping one is dropped
            out.add(p);}
        return !out.isEmpty();
    }
    private static String str(Object o){return o==null?"":String.valueOf(o);}
    private static int num(Object o,int d){return o instanceof Number?((Number)o).intValue():d;}
    private static double dbl(Object o){return o instanceof Number?((Number)o).doubleValue():Double.NaN;}
}
