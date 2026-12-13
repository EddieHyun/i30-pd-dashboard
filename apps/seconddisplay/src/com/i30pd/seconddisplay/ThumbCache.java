package com.i30pd.seconddisplay;

import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** ☷'s previews kept (Board, owner 2026-12-10): one a page and a shape (key), all dropped when the look they were drawn in
 *  changes (theme, the car's paint, the language), the least used dropped past max bytes. Plain Java: host-tested. */
public final class ThumbCache<B> {
    public interface Size<B>{int of(B b);}
    private final LinkedHashMap<String,B> m=new LinkedHashMap<String,B>(16,.75f,true);
    private final int max;private final Size<B> size;private int bytes;private List<Object> look;
    public ThumbCache(int max,Size<B> size){this.max=max;this.size=size;}
    /** A page on a w x h screen: its saved form (screen, placement, cards, tiles, name; not 끔, which only dims it). */
    /** The page, the size and (a dashboard screen) its look or tab: a look picked since shows its own preview (owner 12-13). */
    public static String key(Pages.Page p,int w,int h){return key(p,w,h,0);}
    /** look: the screen's look or tab now (PitRenderer.look). */
    public static String key(Pages.Page p,int w,int h,int look){return Pages.key(p)+'|'+w+'x'+h+(p.type==Pages.DASH&&look!=0?"|"+look:"");}
    public B get(String k){return m.get(k);}
    public void put(String k,B b){
        B o=m.put(k,b);if(o!=null)bytes-=size.of(o);bytes+=size.of(b);
        for(Iterator<Map.Entry<String,B>> i=m.entrySet().iterator();bytes>max&&i.hasNext();){Map.Entry<String,B> e=i.next();
            if(e.getKey().equals(k))continue;bytes-=size.of(e.getValue());i.remove();}   // the oldest first, never the one just made
    }
    /** The look now; another than the previews': all dropped, true. */
    public boolean look(Object... now){List<Object> l=Arrays.asList(now);if(l.equals(look))return false;look=l;m.clear();bytes=0;return true;}
    public int size(){return m.size();}public int bytes(){return bytes;}
}
