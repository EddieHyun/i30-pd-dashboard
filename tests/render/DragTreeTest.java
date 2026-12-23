package com.veloster.vehicle;

import java.awt.image.BufferedImage;
import java.io.File;

/** 드래그's baked tree (12-23): each picture fits its rect (car 1x), they load off the draw and go when the screen is left, none
 *  to read leaves the drawn tree, and the lamps' times are the same with the pictures, without them and while they load. */
public final class DragTreeTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static Telemetry m;static long t;
    static BufferedImage frame(PitRenderer r){BufferedImage i=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);r.draw(new android.graphics.Canvas(i.createGraphics()),800,480,false,m,t,0,false,null);return i;}
    static void still(){m.tm(7,0,true,t);m.tm(0,800,true,t);m.tm(9,0,true,t);m.tm(Telemetry.BRAKE_SWITCH,1,true,t);}
    static PitRenderer open(){PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(ClusterPicker.DRAG));return r;}
    /** Arms and runs to the green: the ms after the start each lamp's cue came. Nothing is played (cue() only names the tone). */
    static String times(PitRenderer r){
        m=new Telemetry();t=1_000_000;DragCluster d=r.drag();d.pause();StringBuilder b=new StringBuilder();long arm=0;
        for(int i=0;i<300;i++,t+=20){still();if(i==100){check(d.tap(130,433)&&d.noticeTap(520,350,520,350),"arms");arm=t;}
            frame(r);int c=d.cue(t);if(c!=0){b.append(c).append('@').append(t-arm).append(' ');d.clearCue();}}
        return b.toString();
    }
    static void loaded(DragCluster d)throws Exception{for(int i=0;i<500&&!d.ready();i++)Thread.sleep(10);check(d.ready(),"read within 5 s");}
    static int px(BufferedImage i,int x,int y){return i.getRGB(x,y)&0xffffff;}
    public static void main(String[] a)throws Exception{
        String root=System.getProperty("vn.root",".");boolean sound=DragCluster.soundEnabled;DragCluster.soundEnabled=true;
        // the car's PNGs fit their rects; the phone's list is the same one
        java.nio.file.Path car=new File(root,"apps/dashboard/assets/drag").toPath(),phone=new File(root,"apps/seconddisplay/drag").toPath();
        java.util.List<String> at=java.nio.file.Files.readAllLines(car.resolve("tree.txt"));check(at.size()==7&&at.equals(java.nio.file.Files.readAllLines(phone.resolve("tree.txt"))),"one list of rects");
        for(int i=0;i<7;i++){String[] q=at.get(i).split(" ");int x0=Integer.parseInt(q[0]),y0=Integer.parseInt(q[1]),x1=Integer.parseInt(q[2]),y1=Integer.parseInt(q[3]);
            BufferedImage p=javax.imageio.ImageIO.read(car.resolve("r"+i+".png").toFile());check(p.getWidth()==x1-x0&&p.getHeight()==y1-y0&&x0>=0&&y0>=52&&x1<=268&&y1<=480,"r"+i+" fits "+at.get(i));
            check(phone.resolve("r"+i+".webp").toFile().length()>0,"phone r"+i);}
        // no assets at all: the drawn tree
        ClusterKit.ASSETS=null;PitRenderer r=open();String drawn=times(r);check(drawn.split(" ").length==4&&drawn.contains("2@"),"three ambers and the green: "+drawn);
        t+=60000;still();int old=px(frame(r),98,220);
        // with them: a bare ground at first, then the pictures; the same times
        ClusterKit.ASSETS=new android.content.res.AssetManager();r=open();check(times(r).equals(drawn),"the lamps' times while the pictures load");
        loaded(r.drag());check(times(r).equals(drawn),"and with them");
        t+=60000;still();BufferedImage idle=frame(r);check(px(idle,98,220)!=old&&px(idle,2,300)!=px(idle,134,300),"the baked tree is on");
        // another screen: gone; back: read again
        r.setPage(ClusterPicker.page(ClusterPicker.NIGHT));frame(r);
        java.lang.reflect.Field f=DragCluster.class.getDeclaredField("art");f.setAccessible(true);check(f.get(r.drag())==null,"left: the pictures go");
        r.setPage(ClusterPicker.page(ClusterPicker.DRAG));frame(r);loaded(r.drag());frame(r);check(f.get(r.drag())!=null,"back: read again");
        // unreadable: the drawn tree, not asked again every frame
        String keep=System.getProperty("vn.root");System.setProperty("vn.root","/nowhere");
        try{r=open();frame(r);loaded(r.drag());check(times(r).equals(drawn),"unreadable: same times");t+=60000;still();check(px(frame(r),98,220)==old,"unreadable: the drawn tree");}
        finally{if(keep==null)System.clearProperty("vn.root");else System.setProperty("vn.root",keep);ClusterKit.ASSETS=null;DragCluster.soundEnabled=sound;}
        System.out.println("PASS: baked start tree fits, loads off the draw, falls back, lamps at "+drawn);
    }
}
