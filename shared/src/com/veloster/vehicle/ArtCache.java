package com.veloster.vehicle;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;

/** Album art kept on the head unit (and on the phone, the same class): one file per track, keyed by artist + title, so a track
 *  heard once has its art again when the stock app sends none (BT: its Melon search failed, or the dashboard opened mid-track).
 *  At most MAX_FILES files and MAX_BYTES bytes, the least recently used go first. Plain Java: host-tested. */
public final class ArtCache {
    public static final int MAX_FILES=300;public static final long MAX_BYTES=30L<<20;public static final int MAX_ART=512*1024;
    private final File dir;private final int maxFiles;private final long maxBytes;private final boolean text;
    public ArtCache(File dir){this(dir,MAX_FILES,MAX_BYTES);}
    public ArtCache(File dir,int maxFiles,long maxBytes){this(dir,maxFiles,maxBytes,false);}
    /** text: any bytes (the phone's lyrics, the same keys and limits), not only images. */
    public ArtCache(File dir,int maxFiles,long maxBytes,boolean text){this.dir=dir;this.maxFiles=maxFiles;this.maxBytes=maxBytes;this.text=text;}

    /** The head unit's one cache (VehicleDash.engine sets it: files/art). null until then. */
    public static volatile ArtCache shared;

    /** Apple Music's album and title tags that other catalogues do not carry: " - Single", " - EP", "(feat. X)", "[Remastered 2011]". */
    public static String strip(String s){
        if(s==null)return "";
        String t=s.replaceAll("(?i)\\s+-\\s+(single|ep)$","")
            .replaceAll("(?i)\\s*[(\\[](feat\\.?|ft\\.?|with|prod\\.?)\\s[^)\\]]*[)\\]]","")
            .replaceAll("(?i)\\s*[(\\[][^)\\]]*(remaster(ed)?|live|version|edit|mix)[^)\\]]*[)\\]]","");
        return t.replaceAll("\\s+"," ").trim();
    }
    /** The track's key: artist and title, tags stripped, case and spacing folded. "" when the title is empty. */
    public static String key(String artist,String title){
        String t=strip(title).toLowerCase(java.util.Locale.ROOT);if(t.isEmpty())return "";
        String a=strip(artist).toLowerCase(java.util.Locale.ROOT);
        int f=a.indexOf(" feat");if(f>0)a=a.substring(0,f).trim();   // "A feat. B" on the artist line too
        return a+"\n"+t;
    }
    private File file(String key){
        try{byte[] d=java.security.MessageDigest.getInstance("SHA-1").digest(key.getBytes("UTF-8"));
            StringBuilder b=new StringBuilder(44);for(int i=0;i<12;i++)b.append(String.format("%02x",d[i]&0xff));
            return new File(dir,b.append(".img").toString());}
        catch(Exception e){throw new IllegalStateException(e);}
    }
    public synchronized boolean has(String key){return key!=null&&!key.isEmpty()&&file(key).isFile();}
    /** The kept art, null when none; a hit counts as a use (kept longer). */
    public synchronized byte[] get(String key){
        if(key==null||key.isEmpty())return null;File f=file(key);long n=f.length();
        if(!f.isFile()||n<=0||n>MAX_ART)return null;
        byte[] b=new byte[(int)n];
        try{FileInputStream in=new FileInputStream(f);try{int o=0;while(o<b.length){int r=in.read(b,o,b.length-o);if(r<0)return null;o+=r;}}finally{in.close();}}
        catch(IOException e){return null;}
        f.setLastModified(System.currentTimeMillis());return b;
    }
    /** Keeps an image (JPEG, PNG; at most MAX_ART), unless the same bytes are there; then trims to the limits. */
    public synchronized boolean put(String key,byte[] img){
        if(key==null||key.isEmpty()||img==null||img.length==0||!text&&!image(img)||img.length>MAX_ART)return false;
        File f=file(key);if(!text&&f.isFile()&&f.length()==img.length)return true;
        dir.mkdirs();File tmp=new File(dir,f.getName()+".tmp");
        try{FileOutputStream o=new FileOutputStream(tmp);try{o.write(img);}finally{o.close();}
            if(!tmp.renameTo(f)){f.delete();if(!tmp.renameTo(f))return false;}}
        catch(IOException e){tmp.delete();return false;}
        trim();return true;
    }
    /** JPEG (FF D8 FF) or PNG (89 'PNG'). */
    public static boolean image(byte[] b){
        return b!=null&&b.length>8&&(b[0]==(byte)0xff&&b[1]==(byte)0xd8&&b[2]==(byte)0xff||b[0]==(byte)0x89&&b[1]=='P'&&b[2]=='N'&&b[3]=='G');
    }
    private void trim(){
        File[] fs=dir.listFiles();if(fs==null)return;
        long total=0;int n=0;for(File f:fs)if(f.getName().endsWith(".img")){total+=f.length();n++;}
        if(n<=maxFiles&&total<=maxBytes)return;
        java.util.Arrays.sort(fs,new java.util.Comparator<File>(){public int compare(File a,File b){return Long.compare(a.lastModified(),b.lastModified());}});
        for(File f:fs){if(n<=maxFiles&&total<=maxBytes)break;if(!f.getName().endsWith(".img"))continue;long l=f.length();if(f.delete()){n--;total-=l;}}
    }
    public synchronized int count(){File[] fs=dir.listFiles();int n=0;if(fs!=null)for(File f:fs)if(f.getName().endsWith(".img"))n++;return n;}

    /** Art from the phone in parts ({"cmd":"art","k":key,"o":offset,"n":total,"d":base64}), one image at a time; null until the
     *  last part is in, then the bytes. A part out of order, too big or for another key starts over. */
    public static final class Parts{
        private String key;private byte[] buf;private int have;
        public synchronized byte[] add(String k,int o,int n,byte[] d){
            if(k==null||k.isEmpty()||d==null||n<=0||n>MAX_ART||o<0||o+d.length>n)throw new IllegalArgumentException("bad part");
            if(o==0||!k.equals(key)||buf==null||buf.length!=n){key=k;buf=new byte[n];have=0;}
            if(o!=have)throw new IllegalArgumentException("expected "+have);
            System.arraycopy(d,0,buf,o,d.length);have+=d.length;
            if(have<n)return null;
            byte[] out=buf;buf=null;key=null;have=0;return out;
        }
        public synchronized int have(){return have;}
    }
}
