package com.i30pd.seconddisplay;

import com.veloster.vehicle.ClusterPicker;
import com.veloster.vehicle.SettingsBackup;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The phone's pages, one list in two sets: landscape and portrait (owner 2026-12-10: the order, 켬 · 끔, adding and
 *  deleting are shared, align / twin; each set keeps its own placement, and its own page on show when the phone turns).
 *  A page is a dashboard screen (ClusterPicker number, drawn by PitRenderer), (FLOAT: a floating shape, and "game": the
 *  phone's games, no longer offered: dropped when read), or
 *  tiles on a grid: landscape 12 x 6 cells, portrait 6 x 12. A tile is a number, a bar, a graph over the last minute or
 *  the gear; one tile drawer serves both sets, only the placement differs. Saved, exported and imported as JSON.
 *  Plain Java: host-tested. */
public final class Pages {
    public static final int DASH=0,FLOAT=1,FREE=2,PHONE=3;
    /** PhonePage.REPORT (kept here too: this class runs in the host tests without the drawing). */
    public static final int REPORT=3,TELEMETRY=4,HUD=5,HUD_CRUISE=6;   // PHONE: 주행 · 성능 · 상태 · 리포트 · 텔레메트리 · HUD 주행 · HUD 크루징 (PhonePage), screen = which
    public static final int LAND_COLS=12,LAND_ROWS=6,PORT_COLS=6,PORT_ROWS=12;
    public static int cols(boolean portrait){return portrait?PORT_COLS:LAND_COLS;}
    public static int rows(boolean portrait){return portrait?PORT_ROWS:LAND_ROWS;}
    /** Tile kinds. */
    public static final int NUM=0,BAR=1,GRAPH=2,GEAR=3,RING=4,ARC=5,VBAR=6;
    /** RING · ARC · VBAR (2단계, owner 12-11): the bar's shapes, the car's "bar" tile with its style (CustomLayout.STYLES).
     *  An older app reads them as numbers (index -1 → NUM). */
    public static final String[] KINDS={"num","bar","graph","gear","ring","arc","vbar"},KIND_NAMES={"숫자","막대","그래프 (1분)","단수","원형 게이지","반원 게이지","세로 막대"};
    /** Kinds with a scale (최소 · 최대): the bar and its shapes, the graph. */
    public static boolean scaled(int kind){return kind==BAR||kind==GRAPH||kind>=RING;}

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
        if(key.endsWith("축 회전수"))return new double[]{0,7000};
        if(key.endsWith("슬립"))return new double[]{-500,500};
        return new double[]{0,100};
    }
    public static final class Page {
        public int type=DASH,screen=8,shape=1;public String name="";
        /** 끔 (☷ 편집, owner 2026-12-10): kept in the list, dimmed, skipped by the page turns (step). Not part of key(). */
        public boolean off;
        public List<Tile> tiles=new ArrayList<Tile>();
        /** A 계기판 page in its own placement (null: the whole car screen, WHOLE). Rows top to bottom, each
         *  {share of the width, x,y,w,h, x,y,w,h, ...}: pieces of the car screen (800 x 480 units, the same PitRenderer
         *  drawing) side by side filling that share. Only the placement is the phone's; the drawing is the dashboard's. */
        public float[][] rows;
        /** 게이지 · 그래프 (cards): each card's value (a Telemetry index; -1: its place's default, gaugeDefault / graphDefault)
         *  and a gauge's look (0 원형, 1 막대, 2 숫자; -1: the first row round, the rest numbers), 촘촘히 (more, smaller gauges),
         *  the graphs' window (ms: 1분 or 5분). Edited on the phone (hold a card); the car's own picks stay the car's. */
        public final int[] vals=new int[MAX_GAUGES],looks=new int[MAX_GAUGES];public boolean dense;public int window=60000;
        {java.util.Arrays.fill(vals,-1);java.util.Arrays.fill(looks,-1);}
    }
    // ---- 게이지 · 그래프 (owner 2026-12-09): the dashboard's own cards on a grid made for the phone's shape, so both sets fill
    // the screen: the card keeps its shape and its text size, a wider or taller phone gets more cards (never wider ones) ----
    public static final int MAX_GAUGES=24,MAX_GRAPHS=8;
    /** A gauge card with its gap, a graph card with its gap (GaugeRenderer.CARD_W x CARD_H + 10 x 8, GraphRenderer.CARD_H + 6), car px. */
    public static final float GAUGE_W=262,GAUGE_H=198,GRAPH_H=130;
    /** Cards share the 계기판 type: the page is the dashboard's 게이지 or 그래프 screen. */
    public static boolean cards(Page p){return p.type==DASH&&(p.screen==ClusterPicker.GAUGES||p.screen==ClusterPicker.GRAPHS);}
    /** 게이지's grid for a w x h px area at density d: {columns, rows}, the one whose cards (shape kept) cover most of the
     *  area among those with a card GAUGE_DP wide (크게 150-340 dp, 촘촘히 113-170 dp: its smallest text stays 4.5 dp) and
     *  MAX_GAUGES at most; of two that cover the same, the one with fewer, larger cards. */
    public static int[] gaugeGrid(float w,float h,float d,boolean dense){
        float lo=GAUGE_DP[dense?2:0]*d,hi=GAUGE_DP[dense?3:1]*d,bf=-1,bany=-1;int bc=1,br=1,ac=1,ar=1;
        for(int c=1;c<=8;c++){float s=w/c/GAUGE_W;int r0=Math.max(1,(int)(h/(GAUGE_H*s)));
            for(int r=r0;r<=r0+1;r++){if(c*r>MAX_GAUGES)continue;
                float k=Math.min(w/c/GAUGE_W,h/r/GAUGE_H),f=c*r*k*k,cw=(GAUGE_W-10)*k;
                if(f>bany*1.001f){bany=f;ac=c;ar=r;}
                if(cw>=lo&&cw<=hi&&f>bf*1.001f){bf=f;bc=c;br=r;}}}
        return bf<0?new int[]{ac,ar}:new int[]{bc,br};   // a shape no size fits (a watch, a wall): the fullest grid
    }
    static final float[] GAUGE_DP={150,340,113.4f,170};
    /** 그래프's cards for an area h px tall on a phone whose short side is shortPx (bar included): a card is as tall as on the
     *  car's screen scaled to that short side (480 units), so a landscape 16:9 phone shows the car's three and a portrait one six. */
    public static int graphRows(float h,float shortPx){return Math.max(1,Math.min(MAX_GRAPHS,Math.round(h/(GRAPH_H*shortPx/480))));}
    private static final int[] GAUGE_CAR={0,7,9,com.veloster.vehicle.Telemetry.INTAKE,2,10,11,12,com.veloster.vehicle.Telemetry.POWER,com.veloster.vehicle.Telemetry.TORQUE,com.veloster.vehicle.Telemetry.BOOST,com.veloster.vehicle.Telemetry.STEERING};   // GaugeLayout's defaults
    private static final int[] GRAPH_CAR={1,2,com.veloster.vehicle.Telemetry.STEERING,0,7,9,10,com.veloster.vehicle.Telemetry.BOOST};   // GraphLayout's three, then the driving values
    private static int[] gaugeAll;
    /** The value a gauge place shows until one is picked: the dashboard's twelve, then SPARE's (what it lacks). */
    public static int gaugeDefault(int i){
        if(gaugeAll==null){int[] g=java.util.Arrays.copyOf(GAUGE_CAR,MAX_GAUGES);int n=GAUGE_CAR.length;
            for(int s:SPARE){if(n==g.length)break;boolean in=com.veloster.vehicle.Telemetry.noSource(s);for(int k=0;k<n;k++)in|=g[k]==s;if(!in)g[n++]=s;}
            gaugeAll=g;}
        return gaugeAll[Math.max(0,Math.min(MAX_GAUGES-1,i))];
    }
    public static int graphDefault(int i){return GRAPH_CAR[Math.max(0,Math.min(GRAPH_CAR.length-1,i))];}
    /** A card's value and a gauge's look as drawn (cols: the grid's columns, for the default look). */
    public static int cardValue(Page p,int i){int v=i<p.vals.length?p.vals[i]:-1;return v>=0?v:p.screen==ClusterPicker.GRAPHS?graphDefault(i):gaugeDefault(i);}
    public static int cardLook(Page p,int i,int cols){int v=i<p.looks.length?p.looks[i]:-1;return v>=0?v:i<cols?0:2;}
    /** A picked value: a Telemetry index the cards can show, else -1 (the default). */
    public static int validValue(int s){return s>=0&&s<com.veloster.vehicle.Telemetry.LABELS.length&&!com.veloster.vehicle.Telemetry.noSource(s)?s:-1;}
    /** The car screen under its header (y 52 on: the header's tabs, clock and buttons are the car's, the phone has its own
     *  상단바), one piece: what a page without its own placement shows. Until 0.34 it was the screen from y 0, and every such
     *  page (람다, RPM, ☷'s 다른 화면) showed the car's header under the phone's (owner 2026-12-09). */
    public static final float HEADER=52;
    public static final float[][] WHOLE={{1,0,HEADER,800,480-HEADER}};
    /** 네온 드라이브 (its own renderer, PhoneNeon): no car header, its clock and date at the top, so the screen from y 0. */
    static final float[][] FULL={{1,0,0,800,480}};
    /** How a placement fills a w x h screen of any shape, nothing stretched on one axis: {src x,y,w,h, dst x,y,w,h, piece}.
     *  Rows grow (a row narrower than the width widens first) or shrink together to the height; what is left goes into even
     *  gaps, between rows and between a row's pieces. Fills come first (piece 0): the screen's background corner under all,
     *  then each row's band from the car screen's own left edge at its first piece's height (the header's or the page's
     *  background), pieces top-aligned,
     *  so no strip is left empty; the pieces (1) go over them. */
    /** 상단바 height in dp (PhoneBar, fixed above every page): the car header's 52 of 480 of the short side, at least a thumb's 48, at most 64. */
    public static float barDp(float shortDp){return Math.max(48,Math.min(64,shortDp*52/480));}
    public static List<float[]> cut(float[][] rows,float w,float h){return cut(rows,w,h,Float.MAX_VALUE,null);}
    /** As cut(rows, w, h) with Board's spare tiles: a row's pieces sit at the left, and the width left over goes to one band at
     *  the right when at least spare px (Board fills it with value tiles, spare()); narrower, the pieces widen to the edge
     *  instead (owner 2026-12-08: the cells together at one side, tiles only at the right, never narrow tiles on both sides).
     *  tile {w, h}: the spare tile, car px (tileSize); a row too short for one spare wide widens its cells too. */
    public static List<float[]> cut(float[][] rows,float w,float h,float spare,float[] tile){
        if(rows==null)rows=WHOLE;
        int n=rows.length;float[] sw=new float[n],sh=new float[n],y0=new float[n],k=new float[n];
        for(int r=0;r<n;r++){for(int i=1;i+3<rows[r].length;i+=4){sw[r]+=rows[r][i+2];sh[r]=Math.max(sh[r],rows[r][i+3]);}if(rows[r].length>4)y0[r]=rows[r][2];}
        float t=1,tmax=1;for(int r=0;r<n;r++)if(rows[r][0]>0)tmax=Math.max(tmax,1/rows[r][0]);
        float tall=tall(rows,sw,sh,w,1,k);
        if(tall>h){for(int r=0;r<n;r++)k[r]*=h/tall;}
        else if(tall(rows,sw,sh,w,tmax,k)<=h)t=tmax;
        else{float lo=1,hi=tmax;for(int i=0;i<30;i++){t=(lo+hi)/2;if(tall(rows,sw,sh,w,t,k)>h)hi=t;else lo=t;}t=lo;tall(rows,sw,sh,w,t,k);}
        float used=0;int live=0;for(int r=0;r<n;r++)if(sw[r]>0){used+=sh[r]*k[r];live++;}
        boolean top=spare<Float.MAX_VALUE&&live==1;   // one row (a page without its own placement): at the top, the height left below for tiles (spare())
        float gap=live>1?Math.max(0,h-used)/(live-1):0,y=live>1||top?0:Math.max(0,h-used)/2;
        List<float[]> out=new ArrayList<float[]>(),pieces=new ArrayList<float[]>();
        out.add(new float[]{799,479,1,1,0,0,w,h,0});
        float[] ry=new float[n];for(int r=0;r<n;r++){if(sw[r]<=0)continue;ry[r]=y;y+=sh[r]*k[r]+gap;}
        float topY=0;   // each row's band also covers half the gap to its neighbours (a tall phone: no dark strip between rows)
        for(int r=0;r<n;r++){if(sw[r]<=0)continue;float[] row=rows[r];int m=(row.length-1)/4;
            float rh=sh[r]*k[r],left=w-sw[r]*k[r],x=m>1?0:left/2,gx=m>1?left/(m-1):0;y=ry[r];
            float sx=1;if(spare<Float.MAX_VALUE){x=0;gx=0;if(left>0&&(left<spare||tile[0]*rh/(tile[1]+SPARE_GAP)<spare||rh<(tile[1]+SPARE_GAP)*k[r]*0.75f))sx=w/(sw[r]*k[r]);}   // a strip row (a header, a bottom line): no tile as tall as its cells   // left, the band at the right; too narrow for a tile: wider cells
            int nx=r+1;while(nx<n&&sw[nx]<=0)nx++;float bot=nx<n?(y+rh+ry[nx])/2:top&&h-(y+rh)>=spare?y+rh:Math.max(h,y+rh);   // one row at the top: its band down to the edge when no tile fits below (a 16:10 tablet under WHOLE)
            float st=Math.max(0,y0[r]+sh[r]*(topY-y)/rh),sb=Math.min(480,y0[r]+sh[r]*(bot-y)/rh);   // inside the car screen: the column stretched where it would run past
            out.add(new float[]{0,st,1,Math.max(1,sb-st),0,topY,w,bot-topY,0});topY=bot;
            for(int i=1;i+3<row.length;i+=4){pieces.add(new float[]{row[i],row[i+1],row[i+2],row[i+3],x,y,row[i+2]*k[r]*sx,row[i+3]*k[r],1});x+=row[i+2]*k[r]*sx+gx;}}
        out.addAll(pieces);
        return out;
    }
    /** The side bands a placement leaves (a row narrower than the screen, or a gap inside a row), each {x, y, w, h, scale} in
     *  screen px (scale: the row's pieces' px per car px), at least minW wide: Board puts extra value tiles there (SPARE). */
    public static List<float[]> spare(List<float[]> cut,float w,float minW){
        java.util.TreeMap<Float,List<float[]>> rows=new java.util.TreeMap<Float,List<float[]>>();
        for(float[] o:cut){if(o[8]==0)continue;List<float[]> r=rows.get(o[5]);if(r==null)rows.put(o[5],r=new ArrayList<float[]>());r.add(o);}
        List<float[]> out=new ArrayList<float[]>();
        for(Map.Entry<Float,List<float[]>> e:rows.entrySet()){List<float[]> r=e.getValue();float y=e.getKey(),h=0,x=0;
            java.util.Collections.sort(r,new java.util.Comparator<float[]>(){public int compare(float[] p,float[] q){return Float.compare(p[4],q[4]);}});
            float sc=0;for(float[] o:r){h=Math.max(h,o[7]);sc=Math.max(sc,o[7]/o[3]);}
            for(float[] o:r){if(o[4]-x>=minW)out.add(new float[]{x,y,o[4]-x,h,sc});x=o[4]+o[6];}
            if(w-x>=minW)out.add(new float[]{x,y,w-x,h,sc});}
        float h=cut.get(0)[7],b=0,sc=1;for(float[] o:cut)if(o[8]!=0){b=Math.max(b,o[5]+o[7]);sc=o[7]/o[3];}
        if(rows.size()==1&&h-b>=minW)out.add(new float[]{0,b,w,h-b,sc});   // a one-row page at the top: the height below
        return out;
    }
    /** What the spare bands show, in order, a layout's own values skipped: values the dashboard screens mostly leave out. */
    public static final int[] SPARE={com.veloster.vehicle.Telemetry.OIL_ECU,com.veloster.vehicle.Telemetry.AMBIENT,com.veloster.vehicle.Telemetry.ENGINE_LOAD,
        com.veloster.vehicle.Telemetry.FUEL_LEVEL,com.veloster.vehicle.Telemetry.BAT_VOLTAGE,com.veloster.vehicle.Telemetry.CAT_TEMP,com.veloster.vehicle.Telemetry.YAW,
        com.veloster.vehicle.Telemetry.FUEL_RATE,com.veloster.vehicle.Telemetry.RANGE,com.veloster.vehicle.Telemetry.AVG_FUEL,com.veloster.vehicle.Telemetry.THROTTLE_POS,
        com.veloster.vehicle.Telemetry.INTAKE,2,com.veloster.vehicle.Telemetry.BOOST,com.veloster.vehicle.Telemetry.SPARK,
        com.veloster.vehicle.Telemetry.ODOMETER,com.veloster.vehicle.Telemetry.STEERING_SPEED,com.veloster.vehicle.Telemetry.STEERING,11,12,
        0,7,1,9,10,com.veloster.vehicle.Telemetry.POWER,com.veloster.vehicle.Telemetry.TORQUE,18,19,20,21,3,4,5,6,com.veloster.vehicle.Telemetry.STEER_TORQUE,com.veloster.vehicle.Telemetry.ABS_LOAD};   // more than a band takes: what a page shows is skipped
    /** The narrowest band that takes spare tiles, dp: a tile narrower is hard to read; a narrower leftover widens the row's cells. */
    public static final float SPARE_MIN_DP=88;
    /** The narrowest spare tile, dp (the fill audit fails one under 80). */
    public static final float TILE_MIN_DP=84;
    /** Values a screen already shows outside its tiles: the spare tiles leave them out. */
    public static boolean shown(int screen,int sig){
        int[] l;
        if(screen==0){com.veloster.vehicle.OverviewLayout o=new com.veloster.vehicle.OverviewLayout();for(int i=0;i<o.count();i++)if(o.signalAt(i)==sig)return true;return false;}
        else if(screen==ClusterPicker.F1)l=new int[]{0,7,2,com.veloster.vehicle.Telemetry.INTAKE};
        else if(screen==ClusterPicker.NEON_DRIVE)l=new int[]{7,9,10,com.veloster.vehicle.Telemetry.STEERING};   // its HUD
        else if(screen==ClusterPicker.TRAIN)l=new int[]{0,7,com.veloster.vehicle.Telemetry.BOOST,com.veloster.vehicle.Telemetry.SPARK,com.veloster.vehicle.Telemetry.INTAKE,
            com.veloster.vehicle.Telemetry.ENGINE_LOAD,com.veloster.vehicle.Telemetry.THROTTLE_POS,com.veloster.vehicle.Telemetry.CLUTCH_ODD,com.veloster.vehicle.Telemetry.CLUTCH_EVEN,8};   // boost panel, the gear, the table's head
        else if(tileLayout(screen)==com.veloster.vehicle.Tiles.RACE)l=new int[]{com.veloster.vehicle.Telemetry.BAT_VOLTAGE,com.veloster.vehicle.Telemetry.RANGE,com.veloster.vehicle.Telemetry.AVG_FUEL,
            com.veloster.vehicle.Telemetry.ODOMETER,com.veloster.vehicle.Telemetry.BOOST,com.veloster.vehicle.Telemetry.FUEL_RATE,0,7,
            com.veloster.vehicle.Telemetry.STEERING,com.veloster.vehicle.Telemetry.STEERING_SPEED,com.veloster.vehicle.Telemetry.STEER_TORQUE,11,12,9,10,18,19,20,21};   // the bottom line, the boost, accel, brake, steer, G and TPMS cells
        else if(tileLayout(screen)==com.veloster.vehicle.Tiles.CLASSIC)l=new int[]{com.veloster.vehicle.Telemetry.BAT_VOLTAGE,com.veloster.vehicle.Telemetry.FUEL_RATE,com.veloster.vehicle.Telemetry.AVG_FUEL,
            com.veloster.vehicle.Telemetry.RANGE,com.veloster.vehicle.Telemetry.ODOMETER,0,7};   // the bottom line
        else return false;
        for(int x:l)if(x==sig)return true;return false;
    }
    /** The Tiles layout a screen's spare tiles copy (its renderer draws them, Board), or -1: SpareCell (전체 조망's card). */
    public static int tileLayout(int screen){
        if(screen==ClusterPicker.F1)return com.veloster.vehicle.Tiles.F1;
        if(screen<=ClusterPicker.F1)return -1;
        switch(ClusterPicker.page(screen)){case 2:return com.veloster.vehicle.Tiles.RACE;case 5:return com.veloster.vehicle.Tiles.CLASSIC;case 6:return com.veloster.vehicle.Tiles.RETRO;default:return -1;}   // PitRenderer.PAGE_RACE, _CLASSIC, _RETRO
    }
    /** A spare tile's size on the car's screen, px: the layout's own tile, or SpareCell's card. */
    public static float[] tileSize(int layout){
        if(layout<0)return new float[]{CARD_W,CARD_H};
        float[] r=com.veloster.vehicle.Tiles.RECTS[layout][0];return new float[]{r[2]-r[0],r[3]-r[1]};
    }
    /** The tiles a spare band {x, y, w, h, scale} takes, {x, y, scale} each (a tile is tw x th car px at scale): as many columns and
     *  rows as come nearest the row's own scale (the page's cells' size); one uniform scale fills the band's width or height,
     *  the rest spread as even gaps. Never squashed: the tile keeps its shape. */
    public static List<float[]> spareGrid(float[] band,float tw,float th,float minW){
        float g=SPARE_GAP,cw=tw+g,ch=th+g;int cols=Math.max(1,Math.min(Math.round(band[2]/(cw*band[4])),(int)(band[2]*tw/(cw*minW))));float s=band[2]/(cols*cw);   // about the row's own size, none narrower than minW px
        int rows=Math.max(1,Math.round(band[3]/(ch*s)));s=Math.min(s,band[3]/(rows*ch));
        float px=band[2]/cols,py=band[3]/rows;List<float[]> out=new ArrayList<float[]>();
        for(int j=0;j<rows;j++)for(int i=0;i<cols;i++)out.add(new float[]{band[0]+i*px+(px-tw*s)/2,band[1]+j*py+(py-th*s)/2,s});
        return out;
    }
    /** SpareCell's card, car px: 전체 조망's (OverviewLayout.width, height). */
    public static final float CARD_W=147,CARD_H=98;
    /** The gap around a spare tile, car px (the layouts' own tiles sit about 4 px apart). */
    static final float SPARE_GAP=6;
    /** The rows' height when a share s grows to min(1, s*t); each row's scale into k. */
    private static float tall(float[][] rows,float[] sw,float[] sh,float w,float t,float[] k){
        float y=0;for(int r=0;r<rows.length;r++){if(sw[r]<=0){k[r]=0;continue;}k[r]=w*Math.min(1,rows[r][0]*t)/sw[r];y+=sh[r]*k[r];}return y;
    }
    public final List<Page> land=new ArrayList<Page>(),port=new ArrayList<Page>();
    public List<Page> of(boolean portrait){return portrait?port:land;}

    private static final double N=Double.NaN;
    public static Page phone(int k){Page d=new Page();d.type=PHONE;d.screen=k;return d;}
    private static Page dash(int screen,float[]... rows){Page d=new Page();d.type=DASH;d.screen=screen;d.rows=rows;return d;}
    /** 전체 조망's 20 cards (5 x 4 at 155 x 104 units), three to a row. */
    private static float[][] overview(){
        float[][] r=new float[7][];
        for(int i=0;i<20;i+=3){int n=Math.min(3,20-i);float[] row=new float[1+4*n];row[0]=1;   // the short last row too: its cards grow
            for(int j=0;j<n;j++){int c=(i+j)%5,q=(i+j)/5;row[1+4*j]=14+155*c;row[2+4*j]=56+104*q;row[3+4*j]=155;row[4+4*j]=104;}
            r[i/3]=row;}
        return r;
    }
    /** First run, both sets: the phone's own 주행 · 성능 · 상태 (PhonePage), then the dashboard's screens placed for the
     *  shape (cut()): landscape 레이스 · F1 · 클래식 · 택시 · 전체 조망, portrait 전체 조망 · F1 · 레이스 ·
     *  클래식 · 택시; then 게이지 · 그래프 (cards()). */
    public static Pages defaults(){
        Pages p=new Pages();
        for(int k=0;k<=TELEMETRY;k++){p.land.add(phone(k));p.port.add(phone(k));}   // 3: 리포트 (2026-12-08), 4: 텔레메트리 (2026-12-10); HUD (2026-12-11) waits in 미사용
        for(int s:new int[]{0,3,5,8,ClusterPicker.TAXI}){p.land.add(dash(s,landRows(s)));p.port.add(dash(s,portRows(s)));}   // one list (align): 세로's order
        return p;
    }
    // ---- 가로 · 세로 한 목록 (owner 2026-12-10): land.get(i) and port.get(i) are one page, twins: the type, screen, name and
    // 끔 are shared, the placement (rows), the tiles and the cards each its set's own, so each shape keeps its own design ----
    /** Twins: the same page in the other set (a tile page by its name). */
    static boolean same(Page a,Page b){return a.type==b.type&&(a.type==FREE?a.name.equals(b.name):a.screen==b.screen);}
    /** p's twin for the other set (portrait: the set it goes into): a 계기판 screen placed for that shape (rowsFor), the cards'
     *  picks copied, a tile page's tiles where they were or the first place they fit (one that fits nowhere is left out). */
    public static Page twin(Page p,boolean portrait){
        Page t=new Page();t.type=p.type;t.screen=p.screen;t.shape=p.shape;t.name=p.name;t.off=p.off;
        if(p.type==DASH)t.rows=rowsFor(p.screen,portrait);
        System.arraycopy(p.vals,0,t.vals,0,MAX_GAUGES);System.arraycopy(p.looks,0,t.looks,0,MAX_GAUGES);t.dense=p.dense;t.window=p.window;
        int cols=cols(portrait),rows=rows(portrait);
        for(Tile s:p.tiles){Tile c=new Tile();c.key=s.key;c.name=s.name;c.kind=s.kind;c.hi=s.hi;c.lo=s.lo;c.sound=s.sound;c.min=s.min;c.max=s.max;
            if(set(t.tiles,c,s.x,s.y,s.w,s.h,cols,rows)){t.tiles.add(c);continue;}
            Tile at=place(t.tiles,cols,rows,Math.min(cols,s.w),Math.min(rows,s.h));
            if(at!=null){c.x=at.x;c.y=at.y;c.w=at.w;c.h=at.h;t.tiles.set(t.tiles.size()-1,c);}}
        return t;
    }
    /** Makes the two sets one list, the set of the shape in use (portrait) first: its order, each page with its twin from the
     *  other set or a new one (twin); the other set's pages it lacks after, in their order. Name and 끔 follow it. Sets
     *  that are one list already keep everything. */
    public void align(boolean portrait){
        List<Page> base=of(portrait),other=of(!portrait);
        boolean ok=base.size()==other.size();for(int i=0;ok&&i<base.size();i++)ok=same(base.get(i),other.get(i));
        if(!ok){List<Page> left=new ArrayList<Page>(other),o=new ArrayList<Page>();
            for(Page b:base){Page m=null;for(Page x:left)if(same(b,x)){m=x;break;}
                if(m!=null)left.remove(m);else m=twin(b,!portrait);o.add(m);}
            for(Page x:left){o.add(x);base.add(twin(x,portrait));}
            other.clear();other.addAll(o);}
        if(!base.isEmpty()&&onCount(base)==0)base.get(0).off=false;   // a file with every page off: the first one on
        for(int i=0;i<base.size();i++){Page x=other.get(i);x.off=base.get(i).off;x.name=base.get(i).name;}
    }
    /** 편집 on the one list: page from to place to in both sets. */
    public void move(int from,int to){move(land,from,to);move(port,from,to);}
    /** 켬 · 끔 of page i in both sets; false (unchanged) for the last one on. */
    public boolean toggle(int i){if(!toggle(land,i))return false;port.get(i).off=land.get(i).off;return true;}
    /** Page p, placed for the set of portrait, at the end of both sets: its twin placed for the other. */
    public void add(Page p,boolean portrait){of(portrait).add(p);of(!portrait).add(twin(p,!portrait));}
    public void remove(int i){land.remove(i);port.remove(i);}
    /** Page i's twin in the other set. */
    public Page twinOf(boolean portrait,int i){return of(!portrait).get(i);}

    /** A screen's own placement for the set (null: WHOLE): the dashboard's panels as they are, only placed for the shape.
     *  Without the dashboard's header (clock and tabs): the phone's own bar has the page and the time. Landscape: the panel
     *  columns spread apart on a wider phone. Portrait: re-stacked. */
    public static float[][] rowsFor(int screen,boolean portrait){return portrait?portRows(screen):landRows(screen);}
    /** The placement for a w x h area: the page's own, but a first-run landscape F1 on a screen wider than 2.1 : 1 (19.5:9 and
     *  up, under the fixed 상단바) puts its two bottom strip rows side by side, so the rows are as wide as the screen and the
     *  pieces do not part; a portrait F1 under 1.7 : 1 pairs its strips the same way. 택시 on 19.5:9 and up keeps gaps
     *  of 18 to 26 % between the meter and the receipt (its 5:3 pieces cannot grow wider without stretching). */
    public static float[][] fit(Page pg,float w,float h){
        if(w>h*2.1f&&pg.screen==ClusterPicker.F1&&java.util.Arrays.deepEquals(pg.rows,landRows(pg.screen)))
            return new float[][]{{1,0,52,800,64},{1,0,116,288,256,288,116,224,256,512,116,288,256},{1,0,372,400,62,400,372,400,62,0,434,400,46,400,434,400,46}};
        if(h>w&&h<w*1.7f&&pg.screen==ClusterPicker.F1&&java.util.Arrays.deepEquals(pg.rows,portRows(pg.screen)))   // a tablet, or a phone's short area under the bar
            return new float[][]{{1,0,56,800,58},{.7f,288,116,224,256},{1,10,116,274,248,516,116,274,248},{1,10,370,394,64,398,370,394,64},{1,0,434,400,46,400,434,400,46}};
        if(pg.rows==null&&pg.screen==ClusterPicker.NEON_DRIVE)return FULL;
        return pg.rows;
    }
    /** 택시 landscape as first saved (the meter cut at 296, the radio at 288: a dark line between): replaced on load. */
    static final float[][] TAXI_OLD={{1,0,52,530,244,530,52,270,236},{1,0,296,530,184,530,288,270,184}};
    private static float[][] landRows(int s){
        switch(s){
            case 0:{float[][] r=new float[4][];
                for(int q=0;q<4;q++){r[q]=new float[21];r[q][0]=1;for(int c=0;c<5;c++){r[q][1+4*c]=14+155*c;r[q][2+4*c]=56+104*q;r[q][3+4*c]=155;r[q][4+4*c]=104;}}
                return r;}
            case 3:return new float[][]{{1,0,52,800,64},{1,0,116,288,256,288,116,224,256,512,116,288,256},{1,0,372,400,62,400,372,400,62},{1,0,434,400,46,400,434,400,46}};
            case 5:return new float[][]{{1,0,52,800,50},{1,0,102,304,348,304,102,192,348,496,102,304,348},{1,0,450,800,30}};
            case 8:return new float[][]{{1,0,52,800,82},{1,0,134,266,258,266,134,268,258,534,134,266,258},{1,0,392,800,88}};
            case ClusterPicker.TAXI:return new float[][]{{1,0,52,530,232,530,52,270,232},{1,0,284,530,196,530,284,270,196}};   // the meter | radio / receipt in two rows (fare window | cells and button; the receipt cut above 합계), so a tall phone spreads them instead of banding
            default:return null;}
    }
    private static float[][] portRows(int s){
        switch(s){
            case 0:return overview();
            case 3:return new float[][]{{1,0,56,800,58},{.7f,288,116,224,256},{1,10,116,274,248,516,116,274,248},{1,10,370,394,64},{1,398,370,394,64},{1,0,434,400,46},{1,400,434,400,46}};
            case 5:return new float[][]{{1,0,54,800,46},{1,10,102,294,348,304,102,192,348},{.6f,498,102,292,348},{1,10,450,390,30,776,450,14,30},{1,10,450,14,30,400,450,390,30}};   // the bottom line (one box, 12..788) in two: each half closed by the box's other end, both from x 10 like the cells above
            case 8:return new float[][]{{1,0,54,800,76},{.8f,266,136,268,256},{1,10,136,256,256,534,136,256,256},{1,0,392,400,84},{1,400,392,400,84}};
            case ClusterPicker.TAXI:return new float[][]{{1,8,54,522,420},{.35f,532,56,260,404}};   // the meter over the radio / receipt
            case ClusterPicker.TRAIN:return new float[][]{{1,8,60,242,412,258,60,280,412},{.74f,546,60,246,412}};   // the table as large as a 1080x2200 phone allows; the band at its right gets value cards (owner 12-11: no empty sides)   // 파워트레인: boost and DCT side by side, the gear table under
            default:return null;}
    }
    /** The dashboard screens a page can show: every PitRenderer page, 게이지 · 그래프 as the phone's own card grids
     *  (cards()), 네온 드라이브 by its own renderer (Board, PhoneNeon), 내 차 as its own 3D view over the page (Board.syncCar). */
    public static List<Integer> dashScreens(){
        List<Integer> l=new ArrayList<Integer>();
        for(int s=0;s<ClusterPicker.COUNT;s++)if(ClusterPicker.has(s)&&!ClusterPicker.NAMES[s].isEmpty())l.add(s);
        return l;
    }
    /** ☷'s 다른 화면 (owner 2026-12-09: every layout one tap away): the phone pages (PHONE_PAGES) and dashboard screens the
     *  set has no page of, phone pages first, then the screens in the dashboard's default order. Picked, one shows at once
     *  without becoming a page (MainActivity.peek); its placement is set then (rowsFor). */
    public static List<Page> others(List<Page> set){
        List<Page> o=new ArrayList<Page>();
        for(int k=0;k<PHONE_PAGES;k++)if(!has(set,PHONE,k))o.add(phone(k));
        List<Integer> all=dashScreens();
        for(int s:ClusterPicker.defaultOrder())if(all.contains(s)&&!has(set,DASH,s))o.add(dash(s,(float[][])null));
        return o;
    }
    /** PhonePage.NAMES's count (kept here too: host tests). */
    public static final int PHONE_PAGES=HUD_CRUISE+1;
    private static boolean has(List<Page> set,int type,int screen){for(Page p:set)if(p.type==type&&p.screen==screen)return true;return false;}
    /** A page as saved (its JSON): the same screen with the same edits (placement, cards, tiles, name) is the same text. */
    public static String key(Page p){StringBuilder b=new StringBuilder();set(b,java.util.Collections.singletonList(p),false);return b.toString();}
    /** The page a turn from page at goes to (dir +1 next, -1 before, wrapping), off pages skipped; at itself when no other is on. */
    public static int step(List<Page> l,int at,int dir){
        int n=l.size();for(int k=1;k<=n;k++){int i=(((at+dir*k)%n)+n)%n;if(!l.get(i).off)return i;}
        return at;
    }
    public static int onCount(List<Page> l){int n=0;for(Page p:l)if(!p.off)n++;return n;}
    /** 켬 · 끔 of page i; false (unchanged) for the last one on (owner 2026-12-10: one at least). */
    public static boolean toggle(List<Page> l,int i){Page p=l.get(i);if(!p.off&&onCount(l)<=1)return false;p.off=!p.off;return true;}
    /** Where a page equal to p (key) already is in the set, p itself not counted, or -1 (owner 2026-12-10: the same screen
     *  added twice). The same screen edited differently is another page. */
    public static int find(List<Page> set,Page p){String k=key(p);for(int i=0;i<set.size();i++)if(set.get(i)!=p&&key(set.get(i)).equals(k))return i;return -1;}
    /** Later copies of an equal page dropped, the first kept where it is; how many went. */
    public static int dedup(List<Page> set){
        java.util.Set<String> seen=new java.util.HashSet<String>();int n=0;
        for(java.util.Iterator<Page> i=set.iterator();i.hasNext();)if(!seen.add(key(i.next()))){i.remove();n++;}
        return n;
    }
    /** Copies parse() dropped (dedup): the caller saves the cleaned set. */
    public int dropped;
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

    /** 커스텀 화면 (owner 2026-12-11): a 칸 배치 page as the car's layout file (CustomLayout v1, docs/LAYOUT_FORMAT.md). Pass the
     *  landscape set's page: its 12 x 6 placement is the car's grid. Values by id (the Korean name when this build has none).
     *  Graph tiles stay on the phone (owner 12-11: the car has no history to draw them; graphs(p) says how many). */
    public static String carLayout(Page p){
        StringBuilder b=com.veloster.vehicle.CustomLayout.head(p.name);
        for(Tile t:p.tiles){if(t.kind==GRAPH)continue;boolean shape=t.kind>=RING;
            com.veloster.vehicle.CustomLayout.tile(b,shape?"bar":KINDS[t.kind],shape?com.veloster.vehicle.CustomLayout.STYLES[t.kind-RING+1]:null,t.key,t.name,t.x,t.y,t.w,t.h,t.min,t.max,t.hi,t.lo);}
        return b.append("]}").toString();
    }
    public static int graphs(Page p){int n=0;for(Tile t:p.tiles)if(t.kind==GRAPH)n++;return n;}
    /** A layout file (the web editor's, by QR code) as a new 칸 배치 page on the landscape 12 x 6 grid: values by the phone's
     *  names (an id the phone has no name for, a several-value tile, kept as its id: "—" here, the same tile when sent back),
     *  a tile kind this build lacks left out. Colours are the car's only (the phone's tiles follow the theme). */
    public static Page fromLayout(com.veloster.vehicle.CustomLayout l){
        Page p=new Page();p.type=FREE;p.name=l.name.isEmpty()?"QR 화면":l.name;
        for(int i=0;i<l.n;i++){int k=l.kind[i];if(k==com.veloster.vehicle.CustomLayout.OTHER)continue;
            Tile t=new Tile();t.kind=k==com.veloster.vehicle.CustomLayout.GEAR?GEAR:k==com.veloster.vehicle.CustomLayout.NUM?NUM:l.style[i]==0?BAR:RING+l.style[i]-1;
            int s=l.sig[i];t.key=k==com.veloster.vehicle.CustomLayout.GEAR?"":s>=0&&s<com.veloster.vehicle.Telemetry.LABELS.length?com.veloster.vehicle.Telemetry.LABELS[s]:s>=0?com.veloster.vehicle.CustomLayout.id(s):"";
            if(t.key.isEmpty()&&t.kind!=GEAR)continue;
            t.name=l.label[i]==null?"":l.label[i];t.min=l.min[i];t.max=l.max[i];t.hi=l.hi[i];t.lo=l.lo[i];
            t.x=l.x[i];t.y=l.y[i];t.w=l.w[i];t.h=l.h[i];p.tiles.add(t);}   // the file's own checks placed them: none outside, none overlapping
        return p;
    }
    // ---- JSON ----
    public String toJson(){
        StringBuilder b=new StringBuilder("{\"app\":\"i30pd-seconddisplay\",\"v\":2,\"land\":");
        set(b,land,true);b.append(",\"port\":");set(b,port,true);
        return b.append("\n}\n").toString();
    }
    private static void set(StringBuilder b,List<Page> l,boolean off){
        b.append('[');
        for(int i=0;i<l.size();i++){Page p=l.get(i);if(i>0)b.append(',');
            b.append("\n {\"type\":\"").append(p.type==DASH?"dash":p.type==FLOAT?"float":p.type==PHONE?"phone":"free").append("\",\"name\":").append(q(p.name));
            if(p.type==DASH||p.type==PHONE)b.append(",\"screen\":").append(p.screen);
            if(p.type==DASH&&p.rows!=null){b.append(",\"rows\":[");
                for(int j=0;j<p.rows.length;j++){if(j>0)b.append(',');b.append('[');for(int k=0;k<p.rows[j].length;k++){if(k>0)b.append(',');b.append(n(p.rows[j][k]));}b.append(']');}
                b.append(']');}
            if(cards(p)){int n=0;for(int j=0;j<MAX_GAUGES;j++)if(p.vals[j]>=0||p.looks[j]>=0)n=j+1;
                b.append(",\"vals\":[");for(int j=0;j<n;j++){if(j>0)b.append(',');b.append(q(p.vals[j]>=0?com.veloster.vehicle.Telemetry.LABELS[p.vals[j]]:""));}
                b.append("],\"looks\":[");for(int j=0;j<n;j++){if(j>0)b.append(',');b.append(p.looks[j]);}
                b.append("],\"dense\":").append(p.dense).append(",\"window\":").append(p.window);}
            if(p.type==FLOAT)b.append(",\"shape\":").append(p.shape);
            if(off&&p.off)b.append(",\"off\":true");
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
    public static Pages parse(String text){return parse(text,true);}
    /** portrait: the set in use, the one a file with two different sets is merged on (align). */
    public static Pages parse(String text,boolean portrait){
        Map<String,Object> j=SettingsBackup.parseJson(text);
        if(!(j.get("land") instanceof List)&&!(j.get("port") instanceof List))throw new IllegalArgumentException("no pages");
        Pages out=new Pages(),def=defaults();
        if(!pages(j.get("land"),out.land,false))out.land.addAll(def.land);
        if(!pages(j.get("port"),out.port,true))out.port.addAll(def.port);
        redo(out.land);redo(out.port);
        out.dropped=dedup(out.land)+dedup(out.port);   // copies saved before 0.38 (owner 2026-12-10)
        out.align(portrait);   // two sets saved before 0.5x: one list
        return out;
    }
    /** Saved before 주행 · 성능 · 상태 (2026-12-07): the old first-run tile pages (기본 · 주행 · 그래프) go, the new three come
     *  first. A set that has one of the new pages is left as it is. */
    static void redo(List<Page> set){
        for(Page p:set)if(p.type==PHONE)return;
        for(java.util.Iterator<Page> i=set.iterator();i.hasNext();){Page p=i.next();if(p.type==FREE&&(p.name.equals("기본")||p.name.equals("주행")||p.name.equals("그래프")))i.remove();}
        for(int k=2;k>=0;k--)set.add(0,phone(k));
    }
    /** 리포트 (2026-12-08) into a set saved before it: after the phone's own pages. False when it was there. */
    public static boolean addReport(List<Page> set){return addPhone(set,REPORT);}
    /** Phone page k (리포트, 텔레메트리 2026-12-10) into a set saved before it, once: after the phone's own pages. False when it was there. */
    public static boolean addPhone(List<Page> set,int k){
        int at=0;for(int i=0;i<set.size();i++){Page p=set.get(i);if(p.type==PHONE){if(p.screen==k)return false;at=i+1;}}
        set.add(at,phone(k));return true;
    }
    @SuppressWarnings("unchecked")
    private static boolean pages(Object ps,List<Page> out,boolean portrait){
        if(!(ps instanceof List))return false;
        for(Object o:(List<Object>)ps){if(!(o instanceof Map))continue;Map<String,Object> m=(Map<String,Object>)o;Page p=new Page();
            String t=String.valueOf(m.get("type"));if(t.equals("game"))continue;   // the games left the phone app (owner 2026-12-09): a saved or imported one is dropped quietly
            p.type=t.equals("free")?FREE:t.equals("float")?FLOAT:t.equals("phone")?PHONE:DASH;
            p.name=str(m.get("name"));p.screen=num(m.get("screen"),8);p.shape=num(m.get("shape"),1);p.off=Boolean.TRUE.equals(m.get("off"));
            if(p.type==DASH&&m.get("rows") instanceof List){List<float[]> rs=new ArrayList<float[]>();
                for(Object r:(List<Object>)m.get("rows"))if(r instanceof List&&((List<Object>)r).size()>=5){List<Object> l=(List<Object>)r;float[] f=new float[1+(l.size()-1)/4*4];
                    for(int k=0;k<f.length;k++){float v=(float)dbl(l.get(k));f[k]=Float.isNaN(v)?0:Math.max(0,v);}if(f[0]>0)rs.add(f);}
                if(!rs.isEmpty())p.rows=rs.toArray(new float[0][]);
                if(p.screen==ClusterPicker.TAXI&&java.util.Arrays.deepEquals(p.rows,TAXI_OLD))p.rows=landRows(ClusterPicker.TAXI);}   // saved before the one cut line
            if(cards(p)){p.dense=Boolean.TRUE.equals(m.get("dense"));p.window=num(m.get("window"),60000)==300000?300000:60000;
                if(m.get("vals") instanceof List){List<Object> l=(List<Object>)m.get("vals");
                    for(int k=0;k<l.size()&&k<MAX_GAUGES;k++)p.vals[k]=validValue(java.util.Arrays.asList(com.veloster.vehicle.Telemetry.LABELS).indexOf(str(l.get(k))));}
                if(m.get("looks") instanceof List){List<Object> l=(List<Object>)m.get("looks");
                    for(int k=0;k<l.size()&&k<MAX_GAUGES;k++){int v=num(l.get(k),-1);p.looks[k]=v>=0&&v<=2?v:-1;}}}
            if(p.type==FREE&&m.get("tiles") instanceof List)for(Object e:(List<Object>)m.get("tiles")){if(!(e instanceof Map))continue;Map<String,Object> tm=(Map<String,Object>)e;Tile x=new Tile();
                x.key=str(tm.get("key"));x.name=str(tm.get("name"));x.hi=dbl(tm.get("hi"));x.lo=dbl(tm.get("lo"));x.min=dbl(tm.get("min"));x.max=dbl(tm.get("max"));x.sound=!Boolean.FALSE.equals(tm.get("sound"));
                x.kind=Math.max(0,java.util.Arrays.asList(KINDS).indexOf(str(tm.get("kind"))));
                if(set(p.tiles,x,num(tm.get("x"),0),num(tm.get("y"),0),num(tm.get("w"),3),num(tm.get("h"),2),cols(portrait),rows(portrait)))p.tiles.add(x);}   // an overlapping one is dropped
            if(p.type!=FLOAT)out.add(p);}   // 플로팅 left the phone app (owner 2026-12-08): a saved or imported one is dropped quietly
        return !out.isEmpty();
    }
    private static String str(Object o){return o==null?"":String.valueOf(o);}
    private static int num(Object o,int d){return o instanceof Number?((Number)o).intValue():d;}
    private static double dbl(Object o){return o instanceof Number?((Number)o).doubleValue():Double.NaN;}
}
