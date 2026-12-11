package com.i30pd.seconddisplay;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 둘러보기 (owner 12-11): the custom screens published with the web editor (docs/layout/gallery/, GitHub Pages, no key):
 *  index.json lists them with a preview PNG beside it; the app keeps the last list and the previews it got, for no internet.
 *  Plain Java: host-tested (LayoutGalleryTest checks the published file, GalleryParseTest this reading). */
final class Gallery {
    private Gallery(){}
    static final String BASE="https://sung9155.github.io/i30-pd-dashboard/layout/gallery/";
    static final int MAX_INDEX=256*1024;
    static final class Item {
        final String id,name,desc,png,layout;
        Item(String id,String name,String desc,String png,String layout){this.id=id;this.name=name;this.desc=desc;this.png=png;this.layout=layout;}
    }
    /** The list in the app language (ko: name / desc, else name_en / desc_en); an entry the car would refuse, or a preview
     *  name that is not a plain file name (it becomes a cache file), is left out. null: not the gallery's file. */
    @SuppressWarnings("unchecked")
    static List<Item> parse(String json,boolean ko){
        if(json==null)return null;
        Map<String,Object> j;try{j=com.veloster.vehicle.SettingsBackup.parseJson(json);}catch(RuntimeException|StackOverflowError e){return null;}
        if(!"i30pd-gallery".equals(j.get("format"))||!(j.get("layouts") instanceof List))return null;
        List<Item> out=new ArrayList<Item>();
        for(Object o:(List<Object>)j.get("layouts")){
            if(!(o instanceof Map))continue;Map<String,Object> m=(Map<String,Object>)o;
            String id=s(m,"id"),png=s(m,"png"),lay=s(m,"layout"),name=s(m,ko?"name":"name_en"),desc=s(m,ko?"desc":"desc_en");
            if(id.isEmpty()||!png.matches("[a-z0-9-]{1,48}\\.png")||com.veloster.vehicle.CustomLayout.orNull(lay)==null)continue;
            if(name.isEmpty())name=s(m,"name");
            out.add(new Item(id,name,desc,png,lay));}
        return out;
    }
    private static String s(Map<String,Object> m,String k){Object v=m.get(k);return v instanceof String?(String)v:"";}
}
