package com.veloster.vehicle;

import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;

/** 커스텀 화면 둘러보기 (owner 12-11): the layouts in docs/layout/gallery/ (published with the web editor by Pages) that the
 *  phone app lists and imports. Each <id>.json is a layout file (docs/LAYOUT_FORMAT.md) plus its own list keys
 *  (name_en, desc, desc_en, author, order; the car ignores them). Checked as the car checks it (CustomLayout.parse): every
 *  value known, no tile dropped, the 12 x 6 grid filled. index.json and the previews are made from them:
 *  <id>-<first 8 hex of the file's sha256>.png, the body of the car's 커스텀 화면 drawn by PitRenderer at half size, so a
 *  changed file without a new preview fails here (and in CI). To make them: GALLERY_WRITE=1 python scripts/test.py
 *  u<number>.json: a post in Discussions (커스텀 화면 | Custom screens) the owner approved, written by LayoutSubmit. */
public final class LayoutGalleryTest {
    static final File DIR=new File("docs/layout/gallery");
    static final String[] KEYS={"name","name_en","desc","desc_en","author"};

    public static void main(String[] a)throws Exception{
        boolean write="1".equals(System.getenv("GALLERY_WRITE"));
        File[] files=DIR.listFiles();if(files==null)throw new AssertionError("no "+DIR);
        List<Object[]> items=new ArrayList<Object[]>();List<String> pngs=new ArrayList<String>();
        for(File f:files){String n=f.getName();if(!n.endsWith(".json")||n.equals("index.json"))continue;
            String id=n.substring(0,n.length()-5);if(!id.matches("[a-z0-9-]{1,32}"))throw new AssertionError(n+": id a-z 0-9 -");
            String text=new String(Files.readAllBytes(f.toPath()),StandardCharsets.UTF_8).replace("\r\n","\n");
            CustomLayout l=CustomLayout.parse(text);
            if(l.unknown>0||l.dropped>0)throw new AssertionError(n+": unknown "+l.unknown+", dropped "+l.dropped);
            int cells=0;for(int i=0;i<l.n;i++)cells+=l.w[i]*l.h[i];
            boolean posted=id.matches("u[0-9]{1,9}");   // 커스텀 화면 올리기: u<Discussion number>, added by layout-share.yml after the owner's approval
            if(!posted&&cells!=CustomLayout.COLS*CustomLayout.ROWS)throw new AssertionError(n+": "+cells+" of 72 cells filled");   // the templates full; a post may leave cells empty
            Map<String,Object> j=SettingsBackup.parseJson(text);
            for(String k:KEYS)if(!(j.get(k) instanceof String)||((String)j.get(k)).trim().isEmpty())throw new AssertionError(n+": no "+k);
            if(!(j.get("order") instanceof Integer))throw new AssertionError(n+": no order");
            String png=id+"-"+sha(text).substring(0,8)+".png";pngs.add(png);
            if(write)render(l,new File(DIR,png));
            if(!new File(DIR,png).exists())throw new AssertionError(n+" changed, its preview "+png+" is missing: GALLERY_WRITE=1 python scripts/test.py");
            items.add(new Object[]{j.get("order"),id,text,j,png});}
        if(items.size()<4)throw new AssertionError("gallery: "+items.size()+" layouts");
        items.sort((x,y)->(Integer)x[0]-(Integer)y[0]);
        for(File f:files){String n=f.getName();if(n.endsWith(".png")&&!pngs.contains(n)){
            if(write)f.delete();else throw new AssertionError("old preview "+n+": GALLERY_WRITE=1 python scripts/test.py");}}
        String want=index(items);File idx=new File(DIR,"index.json");
        if(write)Files.write(idx.toPath(),want.getBytes(StandardCharsets.UTF_8));
        String have=idx.exists()?new String(Files.readAllBytes(idx.toPath()),StandardCharsets.UTF_8).replace("\r\n","\n"):"";
        if(!want.equals(have))throw new AssertionError("docs/layout/gallery/index.json is not the layouts': GALLERY_WRITE=1 python scripts/test.py");
        System.out.println("LayoutGalleryTest PASS: "+items.size()+" layouts"+(write?" (written)":""));
    }

    /** {"format":"i30pd-gallery","v":1,"layouts":[{id, name, name_en, desc, desc_en, author, png, layout: the file's text}]} */
    @SuppressWarnings("unchecked")
    static String index(List<Object[]> items){
        StringBuilder b=new StringBuilder("{\"format\":\"i30pd-gallery\",\"v\":1,\"layouts\":[");
        for(int i=0;i<items.size();i++){Object[] it=items.get(i);Map<String,Object> j=(Map<String,Object>)it[3];
            b.append(i>0?",\n":"\n").append("{\"id\":").append(q((String)it[1]));
            for(String k:KEYS)b.append(",\"").append(k).append("\":").append(q((String)j.get(k)));
            b.append(",\"png\":").append(q((String)it[4])).append(",\"layout\":").append(q((String)it[2])).append('}');}
        return b.append("\n]}\n").toString();
    }
    static String q(String s){StringBuilder b=new StringBuilder("\"");
        for(char c:s.toCharArray()){if(c=='"'||c=='\\')b.append('\\').append(c);else if(c=='\n')b.append("\\n");else if(c<0x20)b.append(String.format(Locale.US,"\\u%04x",(int)c));else b.append(c);}
        return b.append('"').toString();}
    static String sha(String s)throws Exception{StringBuilder b=new StringBuilder();
        for(byte x:MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)))b.append(String.format(Locale.US,"%02x",x&255));return b.toString();}

    /** The car's 커스텀 화면 body (800 x 428 under the header) with steady values, theme N, at half size. */
    static void render(CustomLayout l,File out)throws Exception{
        Theme.select("n");CustomCluster.layout=l;long t=5_000_000;
        Telemetry m=new Telemetry();
        Object[][] v={{"rpm",3400},{"speed",72},{"coolant",91},{"oil",98},{"intake",34},{"ambient",12},{"boost",0.9},{"accel",38},{"brake",4},
            {"throttle",32},{"load",46},{"spark",18},{"battery",14.1},{"fuel_level",62},{"range",410},{"avg_fuel",13.6},{"fuel_flow",2.4},
            {"lat_g",0.62},{"lon_g",0.12},{"steer",-35},{"cat_temp",610},{"odo",48210},{"mil",0},{"gear_ems",3}};
        for(Object[] x:v)m.tm(CustomLayout.signal((String)x[0]),((Number)x[1]).floatValue(),true,t);
        for(int k=Telemetry.TPMS_FL;k<=Telemetry.TPMS_RR;k++)m.tm(k,35,true,t);
        m.tm(8,3,true,t);
        PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(ClusterPicker.CUSTOM));
        BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);
        for(int f=0;f<3;f++)r.draw(new android.graphics.Canvas(img.createGraphics()),800,480,false,m,t+f*66,0,false,null);   // the still layer, then a frame on it
        BufferedImage half=new BufferedImage(400,214,BufferedImage.TYPE_INT_RGB);java.awt.Graphics2D g=half.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);g.setRenderingHint(RenderingHints.KEY_RENDERING,RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(img.getSubimage(0,480-428,800,428),0,0,400,214,null);g.dispose();
        ImageIO.write(half,"png",out);CustomCluster.layout=CustomLayout.DEFAULT;
    }
}
