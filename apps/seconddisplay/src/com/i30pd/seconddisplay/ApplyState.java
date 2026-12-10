package com.i30pd.seconddisplay;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The [차에 적용] bar's state for one group of car settings (플로팅, 소리, 차 화면): what the phone changed and has not sent,
 * what went and where it is (Edits' pending: sent, the car's 'waiting'), and when it was applied. Reads Edits, never changes
 * it (the car protocol stays as it is). After an edit leaves Edits (applied) the draft still differs until the car's next
 * cfg line: the sent value is remembered until then, so the bar does not flash 변경됨 again. No Android: host-tested.
 */
public final class ApplyState {
    public static final int SAME=0,CHANGED=1,SENDING=2,DONE=3;
    /** How long ✓ 적용됨 stays before the bar settles to 차와 같음. */
    public static final long DONE_MS=10000;
    public int state;
    /** SENDING: the step now (0 전송, 1 차가 받음, 2 정차 시 적용). */
    public int step;
    /** CHANGED: how many and their names; SENDING: how many went. */
    public int n;public String what="";
    /** CHANGED: the keys not sent yet (what 차에 적용 sends). */
    public final List<String> unsent=new ArrayList<String>();
    /** false: the car refused or kept its own value (the newest result says which). */
    public boolean ok=true;public String why="";
    public boolean link;
    /** When the last apply finished (0: not on this run). */
    public long doneAt;
    private final Map<String,String> sent=new TreeMap<String,String>();
    private boolean waitDone;

    /** A setting's value as Edits writes it ("v":...). */
    public static String json(Object v){return v instanceof String?"\""+((String)v).replace("\\","\\\\").replace("\"","\\\"")+"\"":String.valueOf(v);}
    private static boolean pending(Edits e,String key,String v){
        String tail="\"key\":\""+key+"\",\"v\":"+v+"}";for(Edits.Edit x:e.pending)if(x.line.endsWith(tail))return true;return false;}
    private static Edits.Edit pending(Edits e,String key){
        String k="\"key\":\""+key+"\"";for(Edits.Edit x:e.pending)if(x.line.contains(k))return x;return null;}

    /** The changes were handed to Edits (key → json). */
    public void sent(Map<String,String> kv){sent.putAll(kv);waitDone=true;}
    /** The car's values came: what it did not take shows as changed again. */
    public void carCame(Edits e){for(String k:new ArrayList<String>(sent.keySet()))if(pending(e,k)==null)sent.remove(k);}

    /**
     * changes: the draft's keys that differ from the car (key → json), names: key → its name, keys: every key of the group.
     * true: it just finished (a toast may say so).
     */
    public boolean update(Map<String,String> changes,Map<String,String> names,Collection<String> keys,Edits e,boolean link,long now){
        this.link=link;List<String> un=unsent;un.clear();
        for(Map.Entry<String,String> c:changes.entrySet()){String k=c.getKey(),v=c.getValue();
            if(pending(e,k,v)||v.equals(sent.get(k)))continue;un.add(k);}
        int go=0,notSent=0,notWaiting=0;for(String k:keys){Edits.Edit x=pending(e,k);if(x==null)continue;go++;if(!x.sent)notSent++;else if(!x.waiting)notWaiting++;}
        boolean fin=false;if(go>0)waitDone=true;   // also edits kept from before a restart
        if(go==0&&waitDone){waitDone=false;doneAt=now;fin=true;ok=true;why="";
            for(String r:e.results){boolean mine=false;for(String k:sent.keySet()){String nm=names.get(k);if(nm!=null&&r.startsWith(nm+": "))mine=true;}
                if(mine){if(!r.contains("적용됨")&&!r.contains("저장됨")){ok=false;why=r;}break;}}}   // the newest answer for these
        if(!un.isEmpty()){state=CHANGED;n=un.size();StringBuilder b=new StringBuilder();
            for(int i=0;i<un.size()&&i<3;i++){if(i>0)b.append(", ");String nm=names.get(un.get(i));b.append(nm==null?un.get(i):nm);}
            if(un.size()>3)b.append(" +").append(un.size()-3);what=b.toString();return fin;}
        what="";
        if(go>0){state=SENDING;n=go;step=notSent>0?0:notWaiting>0?1:2;return fin;}
        n=0;state=doneAt>0&&now-doneAt<DONE_MS?DONE:SAME;return fin;
    }
}
