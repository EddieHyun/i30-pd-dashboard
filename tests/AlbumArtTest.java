package com.i30pd.seconddisplay;

import com.veloster.vehicle.ArtCache;
import com.veloster.vehicle.CarOutlet;
import com.veloster.vehicle.MediaLine;
import com.veloster.vehicle.MediaState;
import java.io.File;
import java.nio.file.Files;
import java.util.List;

/** 앨범 아트: the cache key and its tag stripping, the cache's limits, the phone's iTunes pick, the parts through the car's
 *  outlet command (in order, out of order, not an image), the media line only on change, and the MyMusic mode learnt. */
public final class AlbumArtTest {
    static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static byte[] jpeg(int n,int seed){byte[] b=new byte[n];for(int i=0;i<n;i++)b[i]=(byte)(i*31+seed);b[0]=(byte)0xff;b[1]=(byte)0xd8;b[2]=(byte)0xff;return b;}

    public static void main(String[] a)throws Exception{
        // key and tags
        check(ArtCache.strip("Cafeteria (feat. Gunna) - Single").equals("Cafeteria"),"single+feat");
        check(ArtCache.strip("Get Up - EP").equals("Get Up"),"ep");
        check(ArtCache.strip("Hey Jude [Remastered 2015]").equals("Hey Jude"),"remaster");
        check(ArtCache.key("Gunna feat. Future","Cafeteria (feat. Gunna)").equals("gunna\ncafeteria"),ArtCache.key("Gunna feat. Future","Cafeteria (feat. Gunna)"));
        check(ArtCache.key("NewJeans","  Super  Shy ").equals(ArtCache.key("newjeans","Super Shy")),"case/space");
        check(ArtCache.key("x","").isEmpty(),"no title");

        // cache: put/get, not an image, LRU over the file limit
        File dir=Files.createTempDirectory("art").toFile();ArtCache c=new ArtCache(dir,3,1<<20);
        check(!c.put("k",new byte[]{1,2,3,4,5,6,7,8,9,10}),"not an image");
        for(int i=0;i<3;i++){check(c.put("k"+i,jpeg(100+i,i)),"put "+i);new File(dir,"x").setLastModified(0);}
        File[] fs=dir.listFiles();for(File f:fs)f.setLastModified(1000);
        c.get("k0");   // a use: k1 is now the oldest
        for(File f:dir.listFiles())if(f.lastModified()==1000)f.setLastModified(500);
        c.put("k3",jpeg(200,3));
        check(c.count()==3&&c.has("k0")&&c.has("k3"),"lru keeps the used one, count "+c.count());
        check(java.util.Arrays.equals(c.get("k3"),jpeg(200,3)),"bytes back");

        // iTunes pick: the title must match, the artist ranks, the size is 300
        String json="{\"results\":[{\"artistName\":\"Other\",\"trackName\":\"Cafeteria\",\"artworkUrl100\":\"https://is1.mzstatic.com/a/100x100bb.jpg\"},"
            +"{\"artistName\":\"Gunna\",\"trackName\":\"Cafeteria (feat. Gunna)\",\"artworkUrl100\":\"https://is1.mzstatic.com/b/100x100bb.jpg\"},"
            +"{\"artistName\":\"Gunna\",\"trackName\":\"Other Song\",\"artworkUrl100\":\"https://is1.mzstatic.com/c/100x100bb.jpg\"}]}";
        check("https://is1.mzstatic.com/b/300x300bb.jpg".equals(ArtFind.pick(json,"Gunna","Cafeteria")),ArtFind.pick(json,"Gunna","Cafeteria"));
        check(ArtFind.pick(json,"Gunna","Nothing")==null,"no title match");
        check(ArtFind.pick("{\"results\":[{\"artistName\":\"A\",\"trackName\":\"T\",\"artworkUrl100\":\"http://x/100x100bb.jpg\"}]}","A","T")==null,"https only");

        // parts through the car's command path
        byte[] img=jpeg(15000,7);List<String> ps=ArtFind.parts("gunna\ncafeteria",img);
        check(ps.size()==3,"3 parts");for(String p:ps)check(p.length()<16384,"line size");
        String r=null;for(String p:ps)r=CarOutlet.command(p);
        check(r.contains("\"ok\":true")&&r.contains("\"have\":15000"),r);
        Object[] got=CarOutlet.artIn.poll();check(got!=null&&"gunna\ncafeteria".equals(got[0])&&java.util.Arrays.equals((byte[])got[1],img),"assembled");
        r=CarOutlet.command(ps.get(1));check(r.contains("\"ok\":false"),"out of order: "+r);
        List<String> bad=ArtFind.parts("k",new byte[20]);check(CarOutlet.command(bad.get(0)).contains("\"ok\":false")&&CarOutlet.artIn.isEmpty(),"not an image");

        // media line: on change only
        MediaState m=new MediaState();m.mode(0x36);
        m.update(1,true,"Super Shy",true,"NewJeans",true,1000,true,200000,false,0);
        MediaLine ml=new MediaLine();
        String l=ml.next(m.snapshot(0),false,0);check(l!=null&&l.contains("\"art\":false")&&l.contains("\"k\":\"newjeans\\nsuper shy\""),l);
        check(ml.next(m.snapshot(500),false,500)==null,"same");
        check(ml.next(m.snapshot(600),true,600).contains("\"art\":true"),"art changed");
        m.update(1,true,"Love wins all",true,"IU",false,0,false,0,false,700);check(ml.next(m.snapshot(700),false,700).contains("Love wins all"),"new track");

        // MyMusic: an unknown mode, then a titled MyMusic update, learns it
        MediaState mm=new MediaState();mm.mode(0x99);
        mm.update(MediaState.MY_MUSIC,true,"Song",true,"Me",false,0,false,0,false,0);
        check("My Music".equals(mm.snapshot(0).source),"switched");
        mm.mode(0x31);mm.mode(0x99);mm.update(MediaState.MY_MUSIC,true,"Song 2",true,"Me",false,0,false,0,false,10);
        check("My Music".equals(mm.snapshot(10).source),"the learnt mode maps to My Music");
        System.out.println("AlbumArtTest ok");
    }
}
