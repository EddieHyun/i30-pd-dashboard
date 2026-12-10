package com.i30pd.seconddisplay;

import java.util.HashMap;
import java.util.Map;

/** LRCLIB's rules (lrclib.net/docs) for every online lookup (lyrics, iTunes art): the app named in the User-Agent, one request at a
 *  time with 300 ms between, and after a 429 / 503 no request to that server until its Retry-After (60 s when none) is over.
 *  Plain Java (the clock is passed in): host-tested. */
final class Polite {
    static final long GAP=300,DEFAULT_WAIT=60000,MAX_WAIT=3600000;
    static final String HOME="https://github.com/sung9155/i30-pd-dashboard";
    private long last=-GAP;private final Map<String,Long> until=new HashMap<String,Long>();

    /** "i30-seconddisplay 0.43 (https://github.com/sung9155/i30-pd-dashboard)": the app, its version and its home page; no person. */
    static String ua(String version){return "i30-seconddisplay "+(version==null||version.isEmpty()?"0":version)+" ("+HOME+")";}
    /** Retry-After in ms: seconds (60 s when missing or not a number; an HTTP date is not parsed), at most an hour. */
    static long retryMs(String header){
        try{long s=Long.parseLong(header.trim());if(s>0)return Math.min(s*1000,MAX_WAIT);}catch(RuntimeException e){/* none */}
        return DEFAULT_WAIT;
    }
    static boolean limited(int code){return code==429||code==503;}
    /** ms to wait before the next request (300 ms after the last one). */
    synchronized long gap(long now){return Math.max(0,last+GAP-now);}
    synchronized void sent(long now){last=now;}
    synchronized boolean blocked(String host,long now){Long u=until.get(host);return u!=null&&now<u;}
    synchronized boolean anyBlocked(long now){for(Long u:until.values())if(now<u)return true;return false;}
    synchronized void limit(String host,long now,String retryAfter){until.put(host,now+retryMs(retryAfter));}
}
