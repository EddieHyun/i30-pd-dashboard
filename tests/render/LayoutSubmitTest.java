package com.veloster.vehicle;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.Deflater;

/** 커스텀 화면 올리기 (owner 12-11): LayoutSubmit reads a Discussions post as data only. A link or JSON passes as the car
 *  would take it, credited by login only; what the car or the gallery would refuse, an oversized post or inflate, another
 *  category or no author is refused or ignored; the post's name reaches our comment as plain letters only. */
public final class LayoutSubmitTest {
    static final String CAT="커스텀-화면-custom-screens";

    public static void main(String[] a)throws Exception{
        String lay=CustomLayout.EXAMPLE,link=CustomLayout.LINK+pack(lay);
        String form=LayoutSubmit.DESC_HEAD+"\n\n와인딩용\n\n"+LayoutSubmit.LAYOUT_HEAD+"\n\n"+link+"\n";

        LayoutSubmit.Result r=LayoutSubmit.check(post(7,"내 화면","kim-1",CAT,form),CAT);
        ok(r!=null&&r.ok,"link: "+(r==null?"null":r.why));
        ok(r.id.equals("u7")&&r.png.matches("u7-[0-9a-f]{8}\\.png"),"names "+r.png);
        ok(CustomLayout.parse(r.file).hash==CustomLayout.parse(lay.replace("커스텀 화면","내 화면")).hash,"the gallery file draws as the post");
        java.util.Map<String,Object> j=SettingsBackup.parseJson(r.file);
        ok("@kim-1".equals(j.get("author"))&&"내 화면".equals(j.get("name"))&&"와인딩용".equals(j.get("desc"))&&Integer.valueOf(1007).equals(j.get("order")),"keys "+j);
        ok(!r.file.contains("kim-1\"")||r.file.contains("\"@kim-1\""),"login only");
        ok(r.empty==0&&!r.comment().contains("빈 칸"),"full: "+r.empty);
        LayoutSubmit.Result gap=LayoutSubmit.check(post(6,"x","lee",CAT,lay.replace(",{\"kind\":\"num\",\"sig\":\"ambient\",\"x\":9,\"y\":5,\"w\":3,\"h\":1}","")),CAT);
        ok(gap.ok&&gap.empty==3&&gap.comment().contains("빈 칸 3"),"empty cells a warning only: "+gap.empty);
        ok(r.comment().contains(LayoutSubmit.PREVIEWS+r.png),"preview link");

        // JSON instead of a link, in fences, a post written by hand (no headings): the title names it
        r=LayoutSubmit.check(post(8,"Track","lee",CAT,"here:\n```json\n"+lay+"\n```\n"),CAT);
        ok(r.ok&&r.name.equals("Track"),"json: "+r.why);

        // the name: plain letters only (no markdown, mention, tag, backtick)
        r=LayoutSubmit.check(post(9,"<script>x</script> @all [a](http://e) `b`","lee",CAT,form),CAT);
        ok(r.ok&&!r.comment().contains("<script")&&!r.comment().contains("@all")&&!r.comment().contains("`b`")&&r.name.equals("scriptx/script all"),"name: "+r.name);

        ok(LayoutSubmit.check(post(10,"x","lee","general",form),CAT)==null,"other category ignored");
        ok(LayoutSubmit.check("not json",CAT)==null&&LayoutSubmit.check("{\"data\":{\"repository\":{\"discussion\":null}}}",CAT)==null,"no post");
        refused(post(11,"x","",CAT,form),"작성자");
        refused(post(12,"x","a b",CAT,form),"작성자");
        refused(post(13,"x","lee",CAT,"그냥 글"),"레이아웃 없음");
        refused(post(14,"x","lee",CAT,form+repeat("가",LayoutSubmit.MAX_BODY)),"너무 김");
        refused(post(15,"x","lee",CAT,LayoutSubmit.LAYOUT_HEAD+"\n\n"+CustomLayout.LINK+pack("{\"a\":\""+repeat("a",20000)+"\"}")),"12 KB");
        refused(post(16,"x","lee",CAT,lay.replace("\"oil\"","\"nope\"")),"모르는 값");
        refused(post(17,"x","lee",CAT,lay.replace("\"x\":4,\"y\":0,\"w\":4,\"h\":4","\"x\":0,\"y\":0,\"w\":4,\"h\":4")),"겹친 칸");
        refused(post(18,"x","lee",CAT,"{\"format\":\"i30pd-layout\",\"v\":1,\"tiles\":["+repeat("{\"kind\":\"num\",\"sig\":\"speed\"},",48)+"{}]}"),"48");
        refused(post(19,"x","lee",CAT,LayoutSubmit.LAYOUT_HEAD+"\n\nhttps://e/#d=!!!"),"레이아웃 없음");
        refused(post(20,"x","lee",CAT,"{\"format\":\"i30pd-layout\",\"v\":1,\"tiles\":["+repeat("[",3000)+"}"),"JSON");
        String phone=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("apps/seconddisplay/src/com/i30pd/seconddisplay/Gallery.java")),StandardCharsets.UTF_8);
        ok(phone.contains("\""+LayoutSubmit.DESC_HEAD+"\"")&&phone.contains("\""+LayoutSubmit.LAYOUT_HEAD+"\""),"the phone's 올리기 writes the headings read here");
        System.out.println("LayoutSubmitTest PASS");
    }
    static void refused(String api,String why){LayoutSubmit.Result r=LayoutSubmit.check(api,CAT);
        ok(r!=null&&!r.ok&&r.why.contains(why)&&r.comment().contains("검사 실패"),"refused "+why+": "+(r==null?"null":r.ok?"ok":r.why));}
    static void ok(boolean b,String m){if(!b)throw new AssertionError(m);}
    static String repeat(String s,int n){StringBuilder b=new StringBuilder();for(int i=0;i<n;i++)b.append(s);return b.toString();}
    static String post(int n,String title,String login,String cat,String body){
        return "{\"data\":{\"repository\":{\"discussion\":{\"number\":"+n+",\"title\":"+LayoutGalleryTest.q(title)+",\"body\":"+LayoutGalleryTest.q(body)
            +",\"author\":"+(login.isEmpty()?"null":"{\"login\":"+LayoutGalleryTest.q(login)+"}")+",\"category\":{\"slug\":"+LayoutGalleryTest.q(cat)+"}}}}}";
    }
    /** The web editor's link part (codec.js pack): deflate-raw, base64url without padding. */
    static String pack(String file){
        Deflater d=new Deflater(Deflater.BEST_COMPRESSION,true);d.setInput(file.getBytes(StandardCharsets.UTF_8));d.finish();
        ByteArrayOutputStream o=new ByteArrayOutputStream();byte[] buf=new byte[4096];while(!d.finished())o.write(buf,0,d.deflate(buf));d.end();
        return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(o.toByteArray());
    }
}
