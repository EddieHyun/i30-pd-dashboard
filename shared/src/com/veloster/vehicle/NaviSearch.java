package com.veloster.vehicle;

/** 내비 검색 (from upstream 3a23e795 NaviSearch · NaviRows): the phone's words go to the stock navigation's own search (the
 *  entry its voice recognition uses, NaviVRRecevier android.intent.action.VIT_REQ_POI_SEARCH, Value1 the words, Value2 0 =
 *  around the car, nearest first); the navi leaves the list in content://com.mnsoft.navi/Search_Table and the car reads it
 *  back as root (the provider is not exported: targetSdk 17). Only the words go to the navi: its screen stays as it is
 *  (upstream, checked in the Veloster 2026-12-18). Our V141 navi (HKMC_Navi_ExSL 1505201417) has the action and the table
 *  with the same Info_ columns (its odex); not tried in our car yet.
 *  {"cmd":"navsearch","id":"<hex>","q":"words"} -> {"ack":"navsearch","id":..,"r":..,"l":[[name,addr,metres,lat,lon,fuel],..]}
 *  r: ok (l: up to 50, metres -1 unknown, fuel "" none), bad (the words), slow (under 1 s after the last), busy (one at a
 *  time), unavailable (no receiver, or no root), timeout, failed. The search waits up to 5.5 s: its own thread, the answer
 *  through the client's queue. Plain Java but the Finder: host-tested (NaviSearchTest). */
public final class NaviSearch {
    private NaviSearch(){}
    /** VehicleDash: the stock navigation's search, the raw `content query` lines or a status word (upper case). */
    public interface Finder{boolean present();String find(String q);long now();}
    public static volatile Finder finder;
    public static final String PACKAGE="com.mnsoft.navi",RECEIVER=PACKAGE+".message.NaviVRRecevier",ACTION="android.intent.action.VIT_REQ_POI_SEARCH",
        TABLE="content://com.mnsoft.navi/Search_Table";
    public static final String[] COLUMNS={"Info_Name","Info_Address","Info_Distance","Info_Latitude","Info_Longitude","Info_Oilprice"};
    public static final int MAX_ROWS=50,MAX_KEYWORD=60;

    /** Upstream's keyword(): 1..60 characters, no edge spaces, no control or format characters. */
    public static boolean keyword(String q){
        if(q==null||q.isEmpty()||q.length()>MAX_KEYWORD||!q.equals(q.trim()))return false;
        for(int i=0;i<q.length();i++){char c=q.charAt(i);if(Character.isISOControl(c)||Character.getType(c)==Character.FORMAT||c==0x2028||c==0x2029)return false;}
        return true;
    }
    /** `content query` lines ("Row: 0 Info_Name=…, Info_Address=…, …") as the answer's list (JSON), at most 50; a row without
     *  a name or with coordinates outside Korea is dropped. */
    public static String rows(String out){
        StringBuilder b=new StringBuilder("[");int n=0;
        for(String line:out.split("\n")){
            if(n>=MAX_ROWS)break;
            if(!line.startsWith("Row: "))continue;
            String[] v=fields(line);if(v==null)continue;
            String name=clean(v[0],100),addr=clean(v[1],160),lat=coordinate(v[3],33,39),lon=coordinate(v[4],124,132);
            if(name.isEmpty()||lat==null||lon==null)continue;
            String fuel=v[5].matches("[1-9][0-9]{2,4}")?v[5]:"";
            if(n++>0)b.append(',');
            b.append('[');MediaLine.json(b,name);b.append(',');MediaLine.json(b,addr);b.append(',').append(metres(v[2]))
             .append(",\"").append(lat).append("\",\"").append(lon).append("\",\"").append(fuel).append("\"]");
        }
        return b.append(']').toString();
    }
    /** The values of COLUMNS in order, cut at each ", Info_X=" (names and addresses may hold commas). */
    static String[] fields(String line){
        String[] v=new String[COLUMNS.length];
        int at=line.indexOf(COLUMNS[0]+"=");if(at<0)return null;
        at+=COLUMNS[0].length()+1;
        for(int i=0;i<COLUMNS.length;i++){
            int end=i+1<COLUMNS.length?line.indexOf(", "+COLUMNS[i+1]+"=",at):line.length();
            if(end<0)return null;
            v[i]=line.substring(at,end).trim();
            if(i+1<COLUMNS.length)at=end+2+COLUMNS[i+1].length()+1;
        }
        return v;
    }
    private static String clean(String s,int max){
        if("NULL".equals(s))return "";
        StringBuilder b=new StringBuilder();
        for(int i=0;i<s.length();i++){char c=s.charAt(i);b.append(Character.isISOControl(c)||Character.getType(c)==Character.FORMAT||c==0x2028||c==0x2029?' ':c);}
        String t=b.toString().replaceAll("\\s+"," ").trim();
        return t.length()>max?t.substring(0,max).trim():t;
    }
    private static String coordinate(String s,int min,int max){
        if(!s.matches("[1-9][0-9]{1,2}(\\.[0-9]{1,10})?"))return null;
        double d=Double.parseDouble(s);
        return d>=min&&d<=max?String.format(java.util.Locale.US,"%.6f",d):null;
    }
    /** "570 m", "1.1 km" → metres; -1 when unreadable. */
    static int metres(String s){
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("([0-9]+(?:\\.[0-9]+)?)\\s*(km|m)").matcher(s.toLowerCase(java.util.Locale.US));
        if(!m.matches())return -1;
        double v=Double.parseDouble(m.group(1));
        return (int)Math.round(m.group(2).equals("km")?v*1000:v);
    }

    private static long last;private static boolean running;
    /** Upstream's limits: one at a time, at most one a second (the table is shared with the navi's own voice search). Null:
     *  go ahead (and the search is now running); else the status word. */
    static synchronized String take(Finder f,String q){
        if(!keyword(q))return "bad";
        if(f==null||!f.present())return "unavailable";
        long now=f.now();
        if(running)return "busy";
        if(last!=0&&now-last<1000)return "slow";
        last=now;running=true;return null;
    }
    static synchronized void done(){running=false;}
    /** The search itself (the caller's thread): the answer line. */
    static String search(Finder f,String id,String q){
        String r,l=null;
        try{String out=f.find(q);
            if(out==null)r="failed";
            else if(out.matches("[A-Z]+")){r=out.toLowerCase(java.util.Locale.US);}
            else{r="ok";l=rows(out);}}
        catch(RuntimeException e){r="failed";}
        finally{done();}
        return answer(id,r,l);
    }
    static String answer(String id,String r,String l){
        return "{\"ack\":\"navsearch\""+(id!=null?",\"id\":\""+id+"\"":"")+",\"r\":\""+r+"\""+(l!=null?",\"l\":"+l:"")+"}";
    }
    private static final java.util.regex.Pattern ID=java.util.regex.Pattern.compile("\"id\"\\s*:\\s*\"([0-9a-f]{1,24})\"");
    /** CarOutlet "navsearch" (the link's reader thread): a refusal at once, or null and the list later through done. */
    static String command(String line,final java.util.Queue<String> to){
        java.util.regex.Matcher m=ID.matcher(line==null?"":line);final String id=m.find()?m.group(1):null;
        Object q=null;try{q=SettingsBackup.parseJson(line).get("q");}catch(RuntimeException e){/* bad */}
        final String words=q instanceof String?(String)q:null;
        final Finder f=finder;
        String no=id==null||to==null?"bad":take(f,words);
        if(no!=null)return answer(id,no,null);
        new Thread("navi-search"){public void run(){String a=search(f,id,words);if(to.size()<64)to.add(a);}}.start();
        return null;
    }
}
