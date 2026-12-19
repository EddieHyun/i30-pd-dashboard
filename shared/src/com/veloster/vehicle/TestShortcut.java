package com.veloster.vehicle;

/** 시험용 바로가기 (owner 12-18, docs/TEST_SHORTCUTS.md): the plain-Java parts both apps' adb commands share. The commands come
 *  only from adb (a receiver behind the DUMP permission: the shell and the system hold it, no ordinary app). Host-tested. */
public final class TestShortcut {
    private TestShortcut(){}
    public static final String TAG="I30TEST";

    /** "set key value": the value in the type the key has now (none yet: true/false, a whole number, a decimal, else text). */
    public static Object typed(Object old,String v){
        if(old instanceof Boolean||old==null&&(v.equals("true")||v.equals("false")))return Boolean.valueOf(v);
        if(old instanceof Long)return Long.valueOf(v);
        if(old instanceof Integer||old==null&&v.matches("-?\\d+"))return Integer.valueOf(v);
        if(old instanceof Float||old==null&&v.matches("-?\\d*\\.\\d+"))return Float.valueOf(v);
        return v;
    }

    /** "launch": one made-up standing start (드래그 · 기록 · 풀가속 on a K88 or an emulator, where no hscan comes): 4 s held on
     *  the brake in D (드래그's tree is green 3.5 s after a stop: 1.5 s + 2 s, so the launch is no jump start), full throttle
     *  through the gears for 12 s (0-100 in about 8 s), then braking to a stop. Torque · power · load ride along (풀가속's run). */
    public static final float LAUNCH_END_S=21;
    /** The Telemetry signals at() gives, in order: rpm, speed, EMS gear, pedal %, brake bar, long G, lever (3 = D), brake switch,
     *  coolant (a warm 88 °C, slow: 60 s, since 12-19: after the run the value tiles show it dim at 30 s, Telemetry.old, C2), torque N·m, power PS, load %. */
    public static final int[] LAUNCH_SIGS={0,7,8,9,10,12,Telemetry.GEAR_SELECTOR,Telemetry.BRAKE_SWITCH,2,Telemetry.TORQUE,Telemetry.POWER,Telemetry.ENGINE_LOAD};
    public static final float HOLD_S=4,PULL_S=12,BRAKE_KMHS=30;
    private static final int[] RPM_PER_KMH={133,80,56,43,35,29,25};   // a 7DCT-like ladder: 1st to 46 km/h at 6,200 rpm
    public static float launchKmh(float t){
        if(t<HOLD_S)return 0;float u=t-HOLD_S;
        if(u<=PULL_S)return (float)(200*(1-Math.exp(-u/11)));
        return Math.max(0,launchKmh(HOLD_S+PULL_S)-(u-PULL_S)*BRAKE_KMHS);
    }
    public static int gear(float kmh){for(int g=0;g<RPM_PER_KMH.length;g++)if(kmh*RPM_PER_KMH[g]<=6200)return g+1;return RPM_PER_KMH.length;}
    /** The values at t s in (LAUNCH_SIGS' order). */
    public static float[] launchAt(float t){
        float v=launchKmh(t);boolean pull=t>=HOLD_S&&t<=HOLD_S+PULL_S;int g=gear(v);
        float rpm=pull?Math.max(2800,v*RPM_PER_KMH[g-1]):Math.max(850,v*RPM_PER_KMH[g-1]);
        float dvdt=pull?(float)(200/11.0*Math.exp(-(t-HOLD_S)/11)):v>0?-BRAKE_KMHS:0;   // km/h per s
        float nm=pull?260:20;   // 1.6 T-GDi-like: flat 260 N·m under full throttle
        return new float[]{rpm,v,g,pull?100:0,pull?0:t<HOLD_S?15:60,dvdt/3.6f/9.81f,3,pull?0:1,88,nm,nm*rpm/7023f,pull?95:15};
    }
    /** "tap NAME": a row's name as typed (no spaces, any case, the ›s and the switch's words aside). */
    public static boolean same(String a,String b){return a!=null&&b!=null&&norm(a).equals(norm(b));}
    private static String norm(String s){return s.replace("›","").replaceAll("\\s+","").toLowerCase(java.util.Locale.ROOT);}
    /** 켬 / 끔 typed as on, true, 1 · off, false, 0; null: neither. */
    public static Boolean onOff(String v){
        if(v==null)return null;String n=norm(v);
        if(n.equals("켬")||n.equals("on")||n.equals("true")||n.equals("1"))return Boolean.TRUE;
        if(n.equals("끔")||n.equals("off")||n.equals("false")||n.equals("0"))return Boolean.FALSE;
        return null;
    }
    /** A row's key: the name of c's static int field equal to v among those named (a name ending in _ : every field it starts),
     *  the ..._FIRST / _LAST / _DEFAULT stand-ins aside; null: none. Fields read by reflection (the app is not shrunk: d8 only). */
    public static String key(Class<?> c,int v,String... names){
        String best=null;
        for(java.lang.reflect.Field f:c.getFields()){
            String n=f.getName();if(f.getType()!=int.class||!java.lang.reflect.Modifier.isStatic(f.getModifiers()))continue;
            if(n.endsWith("_FIRST")||n.endsWith("_LAST")||n.endsWith("_DEFAULT"))continue;
            boolean named=false;for(String m:names)named|=m.endsWith("_")?n.startsWith(m):n.equals(m);
            if(!named)continue;
            try{if(f.getInt(null)==v&&(best==null||n.compareTo(best)<0))best=n;}catch(IllegalAccessException e){/* public */}
        }
        return best;
    }

    /** "play FILE" (시험 시나리오, owner 12-19 T1): one step a line, "SECONDS COMMAND" (any TEST command, or "shot NAME": the PC
     *  takes a picture). "cut hscan N" · "cut bt N" are "hscan cut N" · "bt cut N". # starts a comment; a line without a time
     *  is reported, not guessed. In time order (same time: file order). */
    public static final class Step{public final long ms;public final String cmd;Step(long ms,String cmd){this.ms=ms;this.cmd=cmd;}}
    public static java.util.List<Step> scenario(String text,java.util.List<String> bad){
        java.util.ArrayList<Step> out=new java.util.ArrayList<Step>();
        for(String line:text.split("\n")){int h=line.indexOf('#');String l=(h>=0?line.substring(0,h):line).trim();if(l.isEmpty())continue;
            String[] p=l.split("\\s+",2);float s;
            try{s=Float.parseFloat(p[0]);}catch(NumberFormatException e){s=-1;}
            if(s<0||p.length<2){if(bad!=null)bad.add(l);continue;}
            String c=p[1].trim();String[] w=c.split("\\s+");
            if(w[0].equals("cut")&&w.length>1)c=w[1]+" cut"+(w.length>2?" "+w[2]:"");   // the idea page's "cut hscan 3"
            out.add(new Step(Math.round(s*1000),c));}
        java.util.Collections.sort(out,new java.util.Comparator<Step>(){public int compare(Step a,Step b){return Long.compare(a.ms,b.ms);}});   // stable
        return out;
    }

    /** "audit" (owner 12-19 T5): a text as drawn in one frame, its ink box and the clip it was drawn under (800 x 480 units). */
    public static final class Text{public final String s;public final float l,t,r,b,cl,ct,cr,cb;
        public Text(String s,float l,float t,float r,float b,float cl,float ct,float cr,float cb){this.s=s;this.l=l;this.t=t;this.r=r;this.b=b;this.cl=cl;this.ct=ct;this.cr=cr;this.cb=cb;}
        public String box(){return "["+Math.round(l)+","+Math.round(t)+" "+Math.round(r)+","+Math.round(b)+"]";}
        /** This and the next piece of the same number (NumText draws a narrow glyph or a sign in its cell apart): one text over both. */
        public Text with(Text o){return new Text(s+o.s,Math.min(l,o.l),Math.min(t,o.t),Math.max(r,o.r),Math.max(b,o.b),cl,ct,cr,cb);}
        boolean cut(){return cr>cl&&cb>ct&&(l<cl-SLACK||t<ct-SLACK||r>cr+SLACK||b>cb+SLACK);}
        /** The part that shows: the ink inside its clip (no clip: all of it). A scrolling title's (marquee) ink past its clip
         *  is not on screen: off and overlap go by this (12-19 택시 음악 칸: the clipped title "overlapped" the cells under it).
         *  A clip as big as the screen (w x h) is no clip: ink past the screen stays off. */
        float[] seen(float w,float h){boolean c=cr>cl&&cb>ct&&(cl>0||ct>0||cr<w||cb<h);return c?new float[]{Math.max(l,cl),Math.max(t,ct),Math.min(r,cr),Math.min(b,cb)}:new float[]{l,t,r,b};}}
    /** More than this past an edge is a problem: anti-aliasing and rounding aside. */
    public static final float SLACK=2;
    /** What is wrong in one frame's texts: "off" (past the screen), "cut" (past its clip: part of it not drawn), "overlap" (two
     *  texts' ink over each other, more than OVERLAP of the smaller; the same text drawn twice in one place, a shadow, aside).
     *  ponytail: every pair, O(n²); a frame has a few hundred texts at most. */
    public static final float OVERLAP=0.15f;
    public static java.util.List<String> audit(java.util.List<Text> ts,float w,float h){
        java.util.ArrayList<String> out=new java.util.ArrayList<String>();
        float[][] v=new float[ts.size()][];
        for(int i=0;i<ts.size();i++){Text t=ts.get(i);float[] e=v[i]=t.seen(w,h);
            if(e[2]<=e[0]||e[3]<=e[1])continue;   // wholly past its clip: not drawn (a marquee's next copy)
            if(e[0]<-SLACK||e[1]<-SLACK||e[2]>w+SLACK||e[3]>h+SLACK)out.add("off \""+t.s+"\" "+t.box());
            else if(t.cut()&&!whole(ts,t))
                out.add("cut \""+t.s+"\" "+t.box()+" clip ["+Math.round(t.cl)+","+Math.round(t.ct)+" "+Math.round(t.cr)+","+Math.round(t.cb)+"]");}
        for(int i=0;i<ts.size();i++)for(int j=i+1;j<ts.size();j++){Text a=ts.get(i),b=ts.get(j);float[] p=v[i],q=v[j];
            float x=Math.min(p[2],q[2])-Math.max(p[0],q[0]),y=Math.min(p[3],q[3])-Math.max(p[1],q[1]);if(x<=0||y<=0)continue;
            if(a.s.equals(b.s)&&Math.abs(a.l-b.l)<4&&Math.abs(a.t-b.t)<4)continue;   // drawn twice (shadow, outline)
            float small=Math.min((p[2]-p[0])*(p[3]-p[1]),(q[2]-q[0])*(q[3]-q[1]));
            if(small>0&&x*y>OVERLAP*small)out.add("overlap \""+a.s+"\" "+a.box()+" \""+b.s+"\" "+b.box());}
        return out;
    }
    /** t is drawn again whole in the same place: the clipped one is a second colour over a fill (람다's lamps, 12-19 night run). */
    private static boolean whole(java.util.List<Text> ts,Text t){
        for(Text o:ts)if(o!=t&&o.s.equals(t.s)&&Math.abs(o.l-t.l)<4&&Math.abs(o.t-t.t)<4&&!o.cut())return true;return false;}

    /** "hscan cut" · "bt cut" (owner 12-18): a held cut that lets go by itself, DEFAULT_S if no number, MAX_S at most; "… back"
     *  ends it early. ms on the caller's clock (elapsedRealtime on the car, uptimeMillis on the phone). Host-tested. */
    public static final class Cut{
        public static final int DEFAULT_S=5,MAX_S=60;
        private static final long NONE=Long.MIN_VALUE;private volatile long at=NONE,until;
        /** The seconds in w[i] (none: DEFAULT_S), 1..MAX_S. */
        public static int secs(String[] w,int i){return Math.max(1,Math.min(MAX_S,w.length>i?Integer.parseInt(w[i]):DEFAULT_S));}
        public void start(long now,int s){until=now+s*1000L;at=now;}
        public boolean on(long now){return at!=NONE&&now<until;}
        public long left(long now){return at==NONE?0:Math.max(0,until-now);}
        public void end(long now){if(now<until)until=now;}
        /** The first link or data after a cut: "N ms after the cut, M ms after the hold" once; null when no cut waits. */
        public String back(long now){long a=at;if(a==NONE||now<until)return null;at=NONE;return (now-a)+" ms after the cut, "+(now-until)+" ms after the hold";}
    }
}
