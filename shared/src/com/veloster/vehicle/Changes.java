package com.veloster.vehicle;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** 업데이트 내역 (owner 12-09): the per-build summaries of docs/changes.txt, which scripts/build.py puts into the dashboard's and
 *  the phone app's APK as assets/changes.txt (no internet in the car, none needed on the phone). Each app shows what is new
 *  once after an update (fresh) and the last RECENT builds in its settings (recent). Read only when a screen asks: nothing
 *  at boot. Plain Java: host-tested (ChangesTest).
 *
 *  The file: "[car v1.29.7] 2026-12-09" or "[phone 0.21] 2026-12-09" opens a build (newest first within an app), each line
 *  under it is "한국어 | English"; "#" lines and blank lines are skipped. */
public final class Changes {
    private Changes(){}
    public static final String ASSET="changes.txt",CAR="car",PHONE="phone";
    public static final int RECENT=5;

    public static final class Entry{
        public final String id,date;public final List<String> ko=new ArrayList<String>(),en=new ArrayList<String>();
        Entry(String id,String date){this.id=id;this.date=date;}
        public List<String> lines(boolean korean){return korean?ko:en;}
    }

    /** The app's builds in file order (newest first). A line that is not of the format is skipped, never guessed. */
    public static List<Entry> parse(String text,String app){
        List<Entry> out=new ArrayList<Entry>();if(text==null)return out;
        Entry cur=null;
        for(String raw:text.split("\n")){String l=raw.trim();
            if(l.isEmpty()||l.startsWith("#"))continue;
            if(l.startsWith("[")){cur=null;int e=l.indexOf(']'),s=l.indexOf(' ');
                if(e<0||s<0||s>e||!l.substring(1,s).equals(app))continue;
                String id=l.substring(s+1,e).trim();if(id.isEmpty())continue;
                out.add(cur=new Entry(id,l.substring(e+1).trim()));continue;}
            int bar=l.indexOf(" | ");if(cur==null||bar<=0)continue;
            cur.ko.add(l.substring(0,bar).trim());cur.en.add(l.substring(bar+3).trim());}
        return out;
    }
    /** The newest build's name; null when there is none. */
    public static String top(List<Entry> all){return all.isEmpty()?null:all.get(0).id;}
    /** What to show once after an update. seen: the newest build's name when this app last looked (null: it never did);
     *  updated: the app was installed over an older one (not a first install).
     *  - a first install, or the same build put on again: nothing;
     *  - the builds above the one seen, at most RECENT;
     *  - seen unknown (an app from before 업데이트 내역, or the other channel's build): the newest one only. */
    public static List<Entry> fresh(List<Entry> all,String seen,boolean updated){
        List<Entry> none=new ArrayList<Entry>();
        if(all.isEmpty()||seen==null&&!updated||all.get(0).id.equals(seen))return none;
        for(int i=1;i<all.size();i++)if(all.get(i).id.equals(seen))return new ArrayList<Entry>(all.subList(0,Math.min(i,RECENT)));
        return new ArrayList<Entry>(all.subList(0,1));
    }
    /** 설정 → 업데이트 내역: the last RECENT builds. */
    public static List<Entry> recent(List<Entry> all){return new ArrayList<Entry>(all.subList(0,Math.min(RECENT,all.size())));}
    /** One line for a row: the newest build's first line and how many more lines it has. */
    public static String brief(List<Entry> all,boolean korean){
        if(all.isEmpty()||all.get(0).lines(korean).isEmpty())return null;
        List<String> l=all.get(0).lines(korean);return l.get(0)+(l.size()>1?" +"+(l.size()-1):"");
    }

    /** At most this much is read (build.py trims the asset per app well under it: scripts/changes.py KEEP). */
    public static final int LIMIT=65536;
    /** The file from a stream (an asset), closed here. Past LIMIT only its head, cut before the last build line that starts in
     *  it: the newest builds (the file is newest first), never half a build (12-17: beta's 78 KB file was refused whole, so
     *  every test build showed no 업데이트 내역). */
    public static String read(InputStream in)throws IOException{
        try{ByteArrayOutputStream o=new ByteArrayOutputStream();byte[] b=new byte[4096];boolean more=false;
            for(int n;(n=in.read(b))>0;){o.write(b,0,n);if(o.size()>LIMIT){more=true;break;}}
            if(!more)return o.toString("UTF-8");
            byte[] all=o.toByteArray();int end=0;
            for(int i=Math.min(all.length,LIMIT)-1;i>0;i--)if(all[i]=='['&&all[i-1]=='\n'){end=i;break;}   // ASCII: never inside a UTF-8 letter
            return new String(all,0,end,"UTF-8");}
        finally{in.close();}
    }
    /** An APK's own summaries (the dashboard inside an update bundle, before the phone sends it); null: a build before 업데이트 내역,
     *  or not readable. */
    public static String fromApk(File apk){
        try{ZipFile z=new ZipFile(apk);
            try{ZipEntry e=z.getEntry("assets/"+ASSET);return e==null?null:read(z.getInputStream(e));}
            finally{z.close();}}
        catch(IOException e){return null;}catch(RuntimeException e){return null;}
    }
}
