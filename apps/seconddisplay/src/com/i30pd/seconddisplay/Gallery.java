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

    /** 올리기 (커스텀 화면 올리기, owner 12-11): a new post in Discussions → 커스텀 화면 | Custom screens, filled: the name as
     *  its title, the web editor's link under the headings the check reads (tests/render/LayoutSubmit; the editor's own
     *  [올리기] writes the same, GalleryParseTest). Needs a GitHub account; the owner's approval puts it in 둘러보기. */
    static final String SHARE="https://github.com/sung9155/i30-pd-dashboard/discussions/new?category=%EC%BB%A4%EC%8A%A4%ED%85%80-%ED%99%94%EB%A9%B4-custom-screens";
    static final String DESC_HEAD="### 설명 | Description",LAYOUT_HEAD="### 레이아웃 | Layout";
    static String shareUrl(String layout,String name){
        String body=DESC_HEAD+"\n\n\n\n"+LAYOUT_HEAD+"\n\n"+com.veloster.vehicle.CustomLayout.LINK+pack(layout)+"\n";
        return SHARE+"&title="+enc(name==null||name.trim().isEmpty()?"커스텀 화면":name.trim())+"&body="+enc(body);
    }
    /** The editor's link part (docs/layout/codec.js pack): deflate-raw, base64url without padding. */
    static String pack(String file){
        java.util.zip.Deflater d=new java.util.zip.Deflater(java.util.zip.Deflater.BEST_COMPRESSION,true);
        d.setInput(file.getBytes(java.nio.charset.StandardCharsets.UTF_8));d.finish();
        java.io.ByteArrayOutputStream o=new java.io.ByteArrayOutputStream();byte[] buf=new byte[4096];
        while(!d.finished())o.write(buf,0,d.deflate(buf));d.end();
        byte[] z=o.toByteArray();String a="ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";StringBuilder b=new StringBuilder();
        for(int i=0;i<z.length;i+=3){int n=(z[i]&255)<<16|(i+1<z.length?(z[i+1]&255)<<8:0)|(i+2<z.length?z[i+2]&255:0);
            b.append(a.charAt(n>>18&63)).append(a.charAt(n>>12&63));if(i+1<z.length)b.append(a.charAt(n>>6&63));if(i+2<z.length)b.append(a.charAt(n&63));}
        return b.toString();
    }
    private static String enc(String s){try{return java.net.URLEncoder.encode(s,"UTF-8").replace("+","%20");}catch(java.io.UnsupportedEncodingException e){throw new RuntimeException(e);}}
}
