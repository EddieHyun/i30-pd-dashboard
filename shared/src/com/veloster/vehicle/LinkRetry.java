package com.veloster.vehicle;

/** CarBtOut's waits between tries, and what the tries met (owner 12-24). A try waits 5, 10, 20, then 30 s. While it waits,
 *  CarPlay coming on or ending brings the next try to 5 s away, once a change and at most once in GAP_MS; the waits then
 *  grow again, so a missing phone is not tried every 5 s. CarPlay is asked only by the outlet's own thread, at a try and
 *  every LOOK_MS of a wait, never while linked and never before the engine starts (ENGINE_UI_RULES 4-1).
 *  The last KEEP tries' results go to the phone on connecting ({"btlog":1,"l":[..]}) for 문제 신고: time, result and
 *  CarPlay, no address and no name. Plain Java (tests/LinkRetryTest.java). */
public final class LinkRetry {
    public static final int UNKNOWN=-1,OFF=0,ON=1;
    public static final long MIN_MS=5000,MAX_MS=30000,LOOK_MS=5000,GAP_MS=60000;
    static final int KEEP=8;
    /** The wait before the next try. */
    public long wait=MIN_MS;
    private int seen=UNKNOWN;private long resetAt=Long.MIN_VALUE;

    /** The stock DiPO status: 4 = a CarPlay session (the stock Bluetooth manager asks the same), 0..5 the others. */
    public static int state(int dipo){return dipo<0||dipo>5?UNKNOWN:dipo==4?ON:OFF;}
    public static String name(int s){return s==ON?"carplay on":s==OFF?"carplay off":"carplay unknown";}

    public void linked(){wait=MIN_MS;}
    /** The wait is over: woken (Bluetooth back) starts from 5 s again, else twice as long. */
    public void waited(boolean woken){wait=woken?MIN_MS:Math.min(wait*2,MAX_MS);}
    /** CarPlay now. True when it came on or ended during a wait longer than 5 s: that wait is now 5 s. The first known
     *  state is no change, an unknown one is passed over. */
    public boolean saw(int s,long now){
        if(s==UNKNOWN||s==seen)return false;
        boolean first=seen==UNKNOWN;seen=s;
        if(first||wait<=MIN_MS||resetAt!=Long.MIN_VALUE&&now-resetAt<GAP_MS)return false;
        resetAt=now;wait=MIN_MS;return true;
    }

    // ---- what the tries met ----
    private static final java.util.ArrayList<String[]> LOG=new java.util.ArrayList<String[]>();   // {what, first, last, count}
    /** One result at t ("HH:mm:ss"); the same again counts up in its line. */
    public static void note(String t,String what,int carplay){
        String w=clean(what)+", "+name(carplay);
        synchronized(LOG){
            String[] l=LOG.isEmpty()?null:LOG.get(LOG.size()-1);
            if(l!=null&&l[0].equals(w)){l[2]=t;l[3]=String.valueOf(Integer.parseInt(l[3])+1);}
            else{LOG.add(new String[]{w,t,t,"1"});if(LOG.size()>KEEP)LOG.remove(0);}
            com.veloster.diagnostics.ErrorLog.link=lines();
        }
    }
    /** An exception's message as a short plain text: up to the first bracket, addresses masked, ASCII only. */
    static String clean(String s){
        if(s==null)return "failed";int b=s.indexOf(" (");if(b>0)s=s.substring(0,b);
        s=com.veloster.diagnostics.CarCrash.plain(s);
        if(s==null||s.trim().isEmpty())return "failed";s=s.trim();return s.length()>60?s.substring(0,60):s;
    }
    /** The kept results, oldest first: "10:00:05-10:03:10 x9 read failed, carplay on". */
    public static java.util.List<String> lines(){
        java.util.List<String> out=new java.util.ArrayList<String>();
        synchronized(LOG){for(String[] l:LOG)out.add((l[3].equals("1")?l[1]:l[1]+"-"+l[2]+" x"+l[3])+" "+l[0]);}
        return out;
    }
    /** The outlet's line, null when nothing was tried. */
    public static String outLine(){
        java.util.List<String> l=lines();if(l.isEmpty())return null;
        StringBuilder b=new StringBuilder("{\"btlog\":1,\"l\":[");
        for(int i=0;i<l.size();i++)b.append(i>0?",":"").append('"').append(l.get(i).replace("\\","\\\\").replace("\"","\\\"").replace("\t"," ")).append('"');
        return b.append("]}").toString();
    }
    static void clear(){synchronized(LOG){LOG.clear();}}
}
