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
            if(k.name.isEmpty()||k.desc.isEmpty()||e.name.equals(k.name)||e.desc.equals(k.desc))throw new AssertionError("names: "+k.id);
            Pages.Page p=Pages.fromLayout(com.veloster.vehicle.CustomLayout.parse(k.layout));
            if(p.tiles.isEmpty()||Pages.graphs(p)!=0)throw new AssertionError("page: "+k.id);
            if(com.veloster.vehicle.CustomLayout.parse(Pages.carLayout(p)).n!=p.tiles.size())throw new AssertionError("sent back: "+k.id);}   // the page goes to the car whole
        if(Gallery.parse("nope",true)!=null||Gallery.parse("{\"format\":\"x\"}",true)!=null)throw new AssertionError("not the list");
        String lay=ko.get(0).layout.replace("\\","\\\\").replace("\"","\\\"").replace("\n","\n");
        List<Gallery.Item> bad=Gallery.parse("{\"format\":\"i30pd-gallery\",\"v\":1,\"layouts\":[{\"id\":\"a\",\"png\":\"../x.png\",\"layout\":\""+lay+"\"},"
            +"{\"id\":\"b\",\"png\":\"b.png\",\"layout\":\"{}\"},{\"id\":\"c\",\"png\":\"c.png\",\"layout\":\""+lay+"\"}]}",true);
        if(bad.size()!=1||!bad.get(0).id.equals("c"))throw new AssertionError("left out: "+bad.size());
        System.out.println("GalleryParseTest PASS: "+ko.size());
    }
}
