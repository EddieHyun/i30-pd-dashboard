package com.i30pd.seconddisplay;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

/** 둘러보기 (owner 12-11): the app reads the published list (docs/layout/gallery/index.json) as each layout's page, in both
 *  languages, and leaves out what it must not take (a refused layout, a preview name that is a path). */
public final class GalleryParseTest {
    public static void main(String[] a)throws Exception{
        String j=new String(Files.readAllBytes(Paths.get("docs/layout/gallery/index.json")),StandardCharsets.UTF_8);
        List<Gallery.Item> ko=Gallery.parse(j,true),en=Gallery.parse(j,false);
        if(ko==null||ko.size()<4||en.size()!=ko.size())throw new AssertionError("list: "+(ko==null?"null":ko.size()));
        for(int i=0;i<ko.size();i++){Gallery.Item k=ko.get(i),e=en.get(i);
            if(k.name.isEmpty()||k.desc.isEmpty()||!k.id.matches("u[0-9]+")&&(e.name.equals(k.name)||e.desc.equals(k.desc)))throw new AssertionError("names: "+k.id);   // a post (u<n>): one language on both sides
            Pages.Page p=Pages.fromLayout(com.veloster.vehicle.CustomLayout.parse(k.layout));
            if(p.tiles.isEmpty()||Pages.graphs(p)!=0)throw new AssertionError("page: "+k.id);
            if(com.veloster.vehicle.CustomLayout.parse(Pages.carLayout(p)).n!=p.tiles.size())throw new AssertionError("sent back: "+k.id);}   // the page goes to the car whole
        if(Gallery.parse("nope",true)!=null||Gallery.parse("{\"format\":\"x\"}",true)!=null)throw new AssertionError("not the list");
        String lay=ko.get(0).layout.replace("\\","\\\\").replace("\"","\\\"").replace("\n","\n");
        List<Gallery.Item> bad=Gallery.parse("{\"format\":\"i30pd-gallery\",\"v\":1,\"layouts\":[{\"id\":\"a\",\"png\":\"../x.png\",\"layout\":\""+lay+"\"},"
            +"{\"id\":\"b\",\"png\":\"b.png\",\"layout\":\"{}\"},{\"id\":\"c\",\"png\":\"c.png\",\"layout\":\""+lay+"\"}]}",true);
        if(bad.size()!=1||!bad.get(0).id.equals("c"))throw new AssertionError("left out: "+bad.size());
        // 올리기: the post page filled with the layout as the editor's link (the car reads it back whole), the same headings,
        // page and category as the web editor's [올리기] and the check (tests/render/LayoutSubmit)
        String url=Gallery.shareUrl(ko.get(0).layout,"내 화면 & co");
        if(!url.startsWith(Gallery.SHARE+"&title=%EB%82%B4%20%ED%99%94%EB%A9%B4%20%26%20co&body="))throw new AssertionError("title: "+url);
        String body=java.net.URLDecoder.decode(url.substring(url.indexOf("&body=")+6),"UTF-8");
        if(!body.startsWith(Gallery.DESC_HEAD+"\n")||!body.contains("\n"+Gallery.LAYOUT_HEAD+"\n\n"+com.veloster.vehicle.CustomLayout.LINK))throw new AssertionError("body: "+body);
        if(com.veloster.vehicle.CustomLayout.parse(com.veloster.vehicle.CustomLayout.unpack(body.trim())).hash!=com.veloster.vehicle.CustomLayout.parse(ko.get(0).layout).hash)throw new AssertionError("link");
        if(url.length()>8000)throw new AssertionError("url "+url.length());
        String html=new String(Files.readAllBytes(Paths.get("docs/layout/index.html")),StandardCharsets.UTF_8);
        String slug=Gallery.SHARE.substring(Gallery.SHARE.indexOf("?category=")+10);
        for(String s:new String[]{Gallery.SHARE.substring(0,Gallery.SHARE.indexOf('?')),Gallery.DESC_HEAD,Gallery.LAYOUT_HEAD,java.net.URLDecoder.decode(slug,"UTF-8")})
            if(!html.contains(s))throw new AssertionError("web editor's 올리기 lacks "+s);
        String yml=new String(Files.readAllBytes(Paths.get(".github/workflows/layout-share.yml")),StandardCharsets.UTF_8);
        if(!yml.contains("'"+java.net.URLDecoder.decode(slug,"UTF-8")+"'"))throw new AssertionError("layout-share.yml's category");
        System.out.println("GalleryParseTest PASS: "+ko.size());
    }
}
