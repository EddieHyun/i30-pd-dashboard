package com.veloster.vehicle;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 커스텀 화면 올리기 (owner 12-11): a post in the Discussions category 커스텀 화면 | Custom screens, read by
 *  .github/workflows/layout-share.yml through scripts/layout_share.py. The post is untrusted: it is only read here, as
 *  data. In: the GraphQL answer for one discussion (a file). Out, in a folder: comment.md (our own words, the post's
 *  name only as plain letters), and when the layout passes, preview.png and u<number>.json (the gallery file: the layout
 *  written again from what the car parsed, so nothing else of the post goes in, author = the GitHub login only).
 *  Checked as the car checks (CustomLayout.parse: 12 KB, 48 tiles, weight 32, no script: data only) and as the gallery
 *  checks (every value known, no tile dropped); empty cells are a warning only (the 5 templates stay full, LayoutGalleryTest). */
public final class LayoutSubmit {
    static final String OWNER_REPO="sung9155/i30-pd-dashboard";
    static final String DESC_HEAD="### 설명 | Description",LAYOUT_HEAD="### 레이아웃 | Layout";
    static final int MAX_BODY=64*1024,DESC_MAX=60;
    static final String PREVIEWS="https://raw.githubusercontent.com/"+OWNER_REPO+"/layout-previews/";

    /** java LayoutSubmit <discussion.json> <category slug> <out dir>; exit 0 also when the post is refused (comment.md says
     *  why), 3 when it is not a post of the category (no output: nothing to say). */
    public static void main(String[] a)throws Exception{
        String api=new String(Files.readAllBytes(new File(a[0]).toPath()),StandardCharsets.UTF_8);
        File out=new File(a[2]);out.mkdirs();
        Result r=check(api,a[1]);
        if(r==null)System.exit(3);
        if(r.ok){LayoutGalleryTest.render(r.layout,new File(out,"preview.png"));
            Files.write(new File(out,r.id+".json").toPath(),r.file.getBytes(StandardCharsets.UTF_8));
            Files.write(new File(out,"preview.txt").toPath(),r.png.getBytes(StandardCharsets.UTF_8));}
        Files.write(new File(out,"comment.md").toPath(),r.comment().getBytes(StandardCharsets.UTF_8));
        System.out.println("LayoutSubmit "+(r.ok?"ok "+r.id:"refused: "+r.why));
    }

    static final class Result {
        boolean ok;String why,id,name,file,png;int number,tiles,empty;CustomLayout layout;
        String comment(){
            StringBuilder b=new StringBuilder();
            if(!ok)b.append("**검사 실패 | Check failed** · ").append(why).append("\n\n")
                    .append("편집기에서 다시 [올리기] 하거나 글을 고치면 다시 검사 | Share again from the editor, or edit the post: checked again\n");
            else{b.append("**검사 통과 | Check passed** · `").append(name).append("` · 칸 ").append(tiles).append(" | ").append(tiles).append(" tiles");
                if(empty>0)b.append(" · 빈 칸 ").append(empty).append(" | ").append(empty).append(" empty cells");
                b.append("\n\n![미리보기 | Preview](").append(PREVIEWS).append(png).append(")\n\n")
                 .append("owner 승인 뒤 둘러보기에 실림 · 작성자 표시는 GitHub 아이디만 | Listed in Browse after the owner's approval · credited by GitHub name only\n");}
            return b.append("\n<!-- i30pd-layout-check ").append(ok?png:"refused").append(" -->\n").toString();
        }
    }

    /** null: not a post of the category (or no post). */
    @SuppressWarnings("unchecked")
    static Result check(String api,String category){
        Map<String,Object> d;
        try{Object x=SettingsBackup.parseJson(api);
            for(String k:new String[]{"data","repository","discussion"})x=x instanceof Map?((Map<String,Object>)x).get(k):null;
            if(!(x instanceof Map))return null;d=(Map<String,Object>)x;}
        catch(RuntimeException|StackOverflowError e){return null;}
        Object cat=d.get("category");
        if(!(cat instanceof Map)||!category.equals(((Map<String,Object>)cat).get("slug")))return null;
        Result r=new Result();
        r.number=d.get("number") instanceof Integer?(Integer)d.get("number"):-1;if(r.number<=0)return null;
        r.id="u"+r.number;
        Object au=d.get("author");String login=au instanceof Map&&((Map<String,Object>)au).get("login") instanceof String?(String)((Map<String,Object>)au).get("login"):"";
        if(!login.matches("[A-Za-z0-9](?:[A-Za-z0-9-]{0,38})"))return refuse(r,"작성자 없음 | No author");
        String body=d.get("body") instanceof String?(String)d.get("body"):"",title=d.get("title") instanceof String?(String)d.get("title"):"";
        if(body.length()>MAX_BODY)return refuse(r,"글이 너무 김 | Post too long");
        String lay=section(body,LAYOUT_HEAD),text;
        try{text=layoutText(lay!=null?lay:body);}
        catch(IllegalArgumentException e){return refuse(r,reason(e.getMessage()));}
        if(text==null)return refuse(r,"레이아웃 없음 · #d= 링크나 JSON | No layout · a #d= link or JSON");
        CustomLayout l;
        try{l=CustomLayout.parse(text);}catch(IllegalArgumentException e){return refuse(r,reason(e.getMessage()));}
        if(l.unknown>0)return refuse(r,"모르는 값 · 칸 "+l.unknown+" | Unknown values · "+l.unknown+" tiles");
        if(l.dropped>0)return refuse(r,"겹친 칸 · "+l.dropped+" | Overlapping tiles · "+l.dropped);
        r.layout=l;r.tiles=l.n;int cells=0;for(int i=0;i<l.n;i++)cells+=l.w[i]*l.h[i];r.empty=CustomLayout.COLS*CustomLayout.ROWS-cells;
        r.name=plain(CustomLayout.text(title,CustomLayout.NAME_MAX));if(r.name.isEmpty())r.name=plain(l.name);if(r.name.isEmpty())r.name="#"+r.number;
        String desc=section(body,DESC_HEAD);desc=desc==null||desc.trim().equals("_No response_")?"":plain(CustomLayout.text(desc.replace('\n',' '),DESC_MAX));
        r.file=galleryFile(l,r.name,desc,login,r.number);
        r.png=r.id+"-"+sha8(r.file)+".png";r.ok=true;
        return r;
    }
    static Result refuse(Result r,String why){r.ok=false;r.why=why;return r;}
    /** CustomLayout's short reasons (ours, Korean) with English beside them. */
    static String reason(String m){
        String[][] en={{"빈 파일","Empty"},{"12 KB 초과","Over 12 KB"},{"JSON 아님","Not JSON"},{"레이아웃 파일 아님","Not a layout file"},{"앱 업데이트 필요","Needs a newer app"},
            {"격자는 12×6만","12 × 6 grid only"},{"칸 없음","No tiles"},{"칸 48개 초과","Over 48 tiles"},{"칸 무게 32 초과","Over weight 32"},{"QR 형식 아님","Not an editor link"}};
        for(String[] p:en)if(p[0].equals(m))return p[0]+" | "+p[1];
        return "형식 오류 | Bad format";
    }
    /** The text under a "### heading" of the post (GitHub's form posts, and the editor's [올리기] body), up to the next one. */
    static String section(String body,String head){
        int at=body.indexOf(head);if(at<0)return null;
        int from=at+head.length(),to=body.indexOf("\n### ",from);
        return body.substring(from,to<0?body.length():to).trim();
    }
    static final Pattern LINK=Pattern.compile("[#?&]d=([A-Za-z0-9_-]{1,20000})");
    /** The layout file in the text: the first editor link's #d= (CustomLayout.unpack, capped at 12 KB inflated), else the
     *  JSON between the first "{" and the last "}" (fences around it ignored); null: neither. */
    static String layoutText(String s){
        Matcher m=LINK.matcher(s);
        if(m.find())return CustomLayout.unpack("#d="+m.group(1));
        int a=s.indexOf('{'),b=s.lastIndexOf('}');
        return a>=0&&b>a?s.substring(a,b+1):null;
    }
    /** Letters, digits, spaces and a few marks: what goes into our comment and the gallery's names (no markdown, no mention, no tag). */
    static String plain(String s){
        StringBuilder b=new StringBuilder();
        for(int i=0;i<s.length();i++){char c=s.charAt(i);if(Character.isLetterOrDigit(c)||c==' '||"·.,+-/()%:".indexOf(c)>=0)b.append(c);}
        return b.toString().replaceAll("\\s+"," ").trim();
    }

    /** The gallery file (LayoutGalleryTest's keys): written from the parsed layout, one tile a line as the templates are. */
    static String galleryFile(CustomLayout l,String name,String desc,String login,int number){
        String dko=desc.isEmpty()?"칸 "+l.n+"개":desc,den=desc.isEmpty()?l.n+" tiles":desc;
        StringBuilder b=new StringBuilder("{\"format\":\"").append(CustomLayout.FORMAT).append("\",\"v\":").append(CustomLayout.V)
            .append(",\"name\":").append(LayoutGalleryTest.q(name)).append(",\"name_en\":").append(LayoutGalleryTest.q(name))
            .append(",\"desc\":").append(LayoutGalleryTest.q(dko)).append(",\"desc_en\":").append(LayoutGalleryTest.q(den))
            .append(",\"author\":").append(LayoutGalleryTest.q("@"+login)).append(",\"order\":").append(1000+number)
            .append(",\"discussion\":").append(number).append(",\"tiles\":[");
        for(int i=0;i<l.n;i++){
            b.append(i>0?",\n {":"\n {").append("\"kind\":\"").append(CustomLayout.KINDS[l.kind[i]]).append('"');
            if(l.kind[i]==CustomLayout.BAR&&l.style[i]>0)b.append(",\"style\":\"").append(CustomLayout.STYLES[l.style[i]]).append('"');
            if(l.kind[i]!=CustomLayout.GEAR)b.append(",\"sig\":\"").append(CustomLayout.id(l.sig[i])).append('"');
            b.append(",\"x\":").append(l.x[i]).append(",\"y\":").append(l.y[i]).append(",\"w\":").append(l.w[i]).append(",\"h\":").append(l.h[i]);
            if(l.label[i]!=null)b.append(",\"label\":").append(LayoutGalleryTest.q(l.label[i]));
            if(!Float.isNaN(l.min[i]))b.append(",\"range\":[").append(n(l.min[i])).append(',').append(n(l.max[i])).append(']');
            if(!Float.isNaN(l.hi[i])||!Float.isNaN(l.lo[i])){b.append(",\"warn\":{");
                if(!Float.isNaN(l.hi[i]))b.append("\"hi\":").append(n(l.hi[i]));
                if(!Float.isNaN(l.lo[i]))b.append(Float.isNaN(l.hi[i])?"":",").append("\"lo\":").append(n(l.lo[i]));
                b.append('}');}
            if(l.color[i]>=0)b.append(",\"color\":\"").append(CustomLayout.COLORS[l.color[i]]).append('"');
            b.append('}');}
        return b.append("\n]}\n").toString();
    }
    static String n(float f){return f==Math.rint(f)&&Math.abs(f)<1e9?String.valueOf((long)f):String.format(Locale.US,"%.4f",f).replaceAll("0+$","");}
    static String sha8(String s){try{return LayoutGalleryTest.sha(s).substring(0,8);}catch(Exception e){throw new RuntimeException(e);}}
}
