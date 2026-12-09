package com.i30pd.seconddisplay;

import com.veloster.vehicle.ArtCache;
import com.veloster.vehicle.BtUpdate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Album art for a track the car has none for (its {"media"} line says art:false): the iTunes Search API (no key) by
 *  artist + title, tags stripped (ArtCache.strip: " - Single", "(feat. X)"), the 300 px cover of the best match; and the
 *  art back to the car in parts ({"cmd":"art",..}: CarOutlet.art), one after another's ack. Plain Java: host-tested. */
final class ArtFind {
    private ArtFind(){}
    static final int PART=6144,SIZE=300;
    static final String API="https://itunes.apple.com/search?media=music&entity=song&limit=10&term=";

    static String url(String artist,String title){
        try{return API+java.net.URLEncoder.encode((ArtCache.strip(artist)+" "+ArtCache.strip(title)).trim(),"UTF-8");}
        catch(java.io.UnsupportedEncodingException e){throw new IllegalStateException(e);}
    }
    /** The cover URL (SIZE px) of the result whose artist and title match best: the title must match (tags stripped, case
     *  folded), then the artist; null when nothing matches (a different song's art is worse than none). */
    static String pick(String json,String artist,String title){
        if(json==null)return null;
        Map<String,Object> j;try{j=com.veloster.vehicle.SettingsBackup.parseJson(json);}catch(RuntimeException e){return null;}
        Object rs=j==null?null:j.get("results");if(!(rs instanceof List))return null;
        String want=ArtCache.key(artist,title);int nl=want.indexOf('\n');if(nl<0)return null;
        String wa=want.substring(0,nl),wt=want.substring(nl+1);
        String best=null;int score=0;
        for(Object o:(List<?>)rs){if(!(o instanceof Map))continue;Map<?,?> m=(Map<?,?>)o;
            Object a=m.get("artistName"),t=m.get("trackName"),u=m.get("artworkUrl100");
            if(!(t instanceof String)||!(u instanceof String))continue;
            String k=ArtCache.key(a instanceof String?(String)a:"",(String)t);int i=k.indexOf('\n');
            String ka=k.substring(0,i),kt=k.substring(i+1);
            if(!kt.equals(wt))continue;
            int s=ka.equals(wa)?3:!wa.isEmpty()&&(ka.contains(wa)||wa.contains(ka))?2:wa.isEmpty()?1:0;
            if(s>score){score=s;best=(String)u;}}
        if(best==null||!best.startsWith("https://"))return null;
        return best.replaceAll("/\\d+x\\d+(bb)?\\.(jpg|png)$","/"+SIZE+"x"+SIZE+"bb.jpg");
    }
    /** The command lines for an image: offset, total, base64 of PART bytes each (a line stays far under the car's 16 KB). */
    static List<String> parts(String key,byte[] img){
        List<String> out=new ArrayList<String>();
        for(int o=0;o<img.length;o+=PART){int n=Math.min(PART,img.length-o);
            StringBuilder b=new StringBuilder(n*4/3+160).append("{\"cmd\":\"art\",\"k\":");com.veloster.vehicle.MediaLine.json(b,key);
            b.append(",\"o\":").append(o).append(",\"n\":").append(img.length).append(",\"d\":\"").append(BtUpdate.b64(img,o,n)).append("\"}");
            out.add(b.toString());}
        return out;
    }
}
