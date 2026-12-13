package com.veloster.diagnostics;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.Arrays;
import java.util.Comparator;

/** 문제 알리기 · 기록 보내기, one place for the phone app (seconddisplay) and the phone installer: the crash record kept on the
 *  phone, the masking, the report's shape, the Google Form POST and the kept-for-later queue. Plain Java (host-tested:
 *  tests/ReportTest.java), Java 7 syntax (the phone app runs from Android 4.2).
 *  Folder layout under one directory (files/report): crash-<ms>.txt (records), send-<ms>.t<tries> (form bodies waiting). */
public final class Report {
    private Report(){}

    // ---- where it goes: the owner's Google Form (anyone with the link answers, no sign-in, no mail address collected;
    //      the answers land in the owner's sheet). Emptied, 보내기 is the share sheet. Another way of sending later: here. ----
    /** The form's id (the long one in https://docs.google.com/forms/d/e/<id>/viewform). */
    public static final String FORM_ID="1FAIpQLSfh_wdzi5BnJwM95fYZ31K7xyMc_dbSt_hJFApyhgoX74KfBQ";
    /** The five fields' entry numbers ("entry.123456"), in this order: 앱, 앱 판, 기기·Android, 설명, 기록. */
    public static final String[] ENTRY={"entry.608256431","entry.982317182","entry.1982121629","entry.480437140","entry.2115638557"};
    public static boolean formReady(){if(FORM_ID.isEmpty())return false;for(String e:ENTRY)if(e.isEmpty())return false;return true;}
    public static String formUrl(){return "https://docs.google.com/forms/d/e/"+FORM_ID+"/formResponse";}

    /** One Google Sheets cell holds 50,000 characters: the record goes at about this, the newest lines kept. */
    public static final int MAX_CHARS=45000;
    /** Crash records kept on the phone: the oldest go first past this. */
    public static final long KEEP_BYTES=256*1024;
    /** One crash record's size. */
    public static final int CRASH_CHARS=8000;
    /** Tries with a network up before a kept report is dropped. */
    public static final int TRIES=5;
    /** A crash this soon after the start is a start crash: the next start opens the report before anything else. */
    public static final long START_MS=15000;

    // ---- masking ----
    /** What could identify a person or a device: MAC addresses, Korean mobile numbers, mail addresses, 15-digit device
     *  numbers (IMEI), 16-hex Android ids. Applied to everything kept and everything sent. */
    public static String mask(String t){
        if(t==null)return "";
        return t.replaceAll("\\b(?:[0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}\\b","<MAC>")
                .replaceAll("[\\w.+-]+@[\\w-]+(?:\\.[\\w-]+)+","<메일>")
                .replaceAll("(?<![\\d.])(?:\\+?82[-. ]?1|01)[016789][-. ]?\\d{3,4}[-. ]?\\d{4}(?![\\d.])","<전화번호>")
                .replaceAll("(?<![\\dA-Fa-f])\\d{15}(?![\\dA-Fa-f])","<기기번호>")
                .replaceAll("(?<![\\dA-Fa-f])(?=[0-9a-f]*[a-f])(?=[0-9a-f]*\\d)[0-9a-f]{16}(?![\\dA-Fa-f])","<기기번호>");
    }

    /** The end of the text, max characters at most, cut at a line start, with one line saying how much went. */
    public static String clip(String t,int max){
        if(t.length()<=max)return t;
        int from=t.length()-(max-40),nl=t.indexOf('\n',from);
        if(nl>=0&&nl<t.length()-1)from=nl+1;
        return "… 앞 "+from+"자 생략\n"+t.substring(from);
    }

    /** 신고 뒤 삭제: logcat -v time's lines from the first one stamped after cut ("MM-dd HH:mm:ss.SSS"), "" when none; cut
     *  null: all. The lines a report already took stay out of the next. */
    public static String since(String log,String cut){
        if(cut==null)return log;
        for(int i=0;i<log.length();){int e=log.indexOf('\n',i);if(e<0)e=log.length();
            if(e-i>=18&&Character.isDigit(log.charAt(i))&&log.substring(i,i+18).compareTo(cut)>0)return log.substring(i);
            i=e+1;}
        return "";
    }

    // ---- the report ----
    /** The report both apps send, masked and within MAX_CHARS: the head lines, then the app's own sections (title, text),
     *  the crash records before the last section (the log, which gives way first). */
    public static String text(String app,String version,String device,String[] state,String crashes,String logTitle,String log){
        return text(app,version,device,state,crashes==null?"":crashes,null,logTitle,log);
    }
    /** The same with the picks of 문제 신고 (ReportUi): crashes null leaves out [최근 오류], car null or empty leaves out
     *  [차 오류] (the car app's records, CarCrash: a third of the room, the newest kept), logTitle null leaves out the log. */
    public static String text(String app,String version,String device,String[] state,String crashes,String car,String logTitle,String log){
        StringBuilder b=new StringBuilder();
        b.append("앱: ").append(app).append('\n').append("앱 버전: ").append(version).append('\n').append("기기: ").append(device).append('\n');
        if(state!=null)for(String s:state)if(s!=null)b.append(s).append('\n');
        if(crashes!=null)b.append("\n[최근 오류]\n").append(crashes.isEmpty()?"없음\n":clip(mask(crashes),MAX_CHARS/3));
        if(car!=null&&!car.isEmpty())b.append("\n[차 오류]\n").append(clip(mask(car),MAX_CHARS/3));
        if(logTitle==null)return mask(b.toString());
        b.append("\n[").append(logTitle).append("]\n");
        String head=mask(b.toString());
        return head+clip(mask(log==null?"":log),Math.max(1000,MAX_CHARS-head.length()));
    }

    /** 기기 · Android: the same line in both apps. */
    public static String device(String maker,String model,String release,int sdk){
        return (maker==null?"":maker+" ")+model+" · Android "+release+" (API "+sdk+")";
    }

    // ---- crash records ----
    /** One record: when, how long the app had lived, the thread, the stack with its messages (masked, bounded). */
    public static String crash(long wall,long livedMs,String version,String thread,Throwable e){
        StringWriter w=new StringWriter();
        try{e.printStackTrace(new PrintWriter(w,true));}catch(RuntimeException x){w.write(String.valueOf(e.getClass()));}
        String s="오류 "+new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss",java.util.Locale.US).format(new java.util.Date(wall))
                +" · 버전 "+version+" · 시작 후 "+livedMs/1000+"초 · "+thread+"\n"+mask(w.toString());
        return s.length()>CRASH_CHARS?s.substring(0,CRASH_CHARS)+"\n…\n":s;
    }
    /** Writes the record and trims the folder; never throws (the app is going down). The file name carries the time and
     *  the time lived: crash-<wall ms>-<lived ms>.txt. */
    public static File keepCrash(File dir,long wall,long livedMs,String text){
        try{if(!dir.isDirectory()&&!dir.mkdirs())return null;
            File f=new File(dir,"crash-"+wall+"-"+livedMs+".txt");write(f,text);prune(dir,KEEP_BYTES);return f;}
        catch(Throwable x){return null;}
    }
    private static volatile boolean installed;
    /** Every uncaught exception leaves a record in dir, then goes on to the system's handler (the app still stops). */
    public static synchronized void install(final File dir,final String version){
        if(installed)return;installed=true;
        final long born=System.currentTimeMillis();
        final Thread.UncaughtExceptionHandler prev=Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler(){public void uncaughtException(Thread t,Throwable e){
            try{long now=System.currentTimeMillis();keepCrash(dir,now,Math.max(0,now-born),crash(now,Math.max(0,now-born),version,t.getName(),e));}
            catch(Throwable x){/* the record is best effort */}
            finally{if(prev!=null)prev.uncaughtException(t,e);}}});
    }
    private static final Comparator<File> BY_NAME=new Comparator<File>(){public int compare(File a,File b){return a.getName().compareTo(b.getName());}};
    private static File[] named(File dir,final String prefix){
        File[] l=dir.listFiles(new java.io.FilenameFilter(){public boolean accept(File d,String n){return n.startsWith(prefix);}});
        if(l==null)return new File[0];Arrays.sort(l,BY_NAME);return l;
    }
    /** The crash records, oldest first. */
    public static File[] crashes(File dir){return named(dir,"crash-");}
    /** The records this version left (" · 버전 <version> · " in the first line), oldest first: an older build's are not shown
     *  (owner 12-12: a 0.72 crash stayed as 오류 기록 1 for good); they stay in the folder until prune. */
    public static File[] crashes(File dir,String version){
        String mark=" · 버전 "+version+" · ";java.util.List<File> out=new java.util.ArrayList<File>();
        for(File f:crashes(dir))try{String t=read(f);int n=t.indexOf('\n');if((n<0?t:t.substring(0,n)).contains(mark))out.add(f);}catch(IOException e){/* gone */}
        return out.toArray(new File[0]);
    }
    /** All records as one text, newest first. */
    public static String crashText(File dir){return crashText(crashes(dir));}
    /** These records (oldest first) as one text, newest first. */
    public static String crashText(File[] l){
        StringBuilder b=new StringBuilder();
        for(int i=l.length-1;i>=0;i--)try{b.append(read(l[i])).append('\n');}catch(IOException e){/* gone */}
        return b.toString();
    }
    /** The newest record when it is newer than the last one seen (the wall time in its name), else null. */
    public static File unseen(File dir,long seen){File[] l=crashes(dir);if(l.length==0)return null;File f=l[l.length-1];return when(f)>seen?f:null;}
    /** The wall time in a record's name (0: not one). */
    public static long when(File f){return part(f,1);}
    /** That record came within START_MS of the app's start. */
    public static boolean atStart(File f){long l=part(f,2);return l>=0&&l<START_MS;}
    private static long part(File f,int i){String[] p=f.getName().replace(".txt","").split("-");try{return p.length>i?Long.parseLong(p[i]):0;}catch(NumberFormatException e){return 0;}}
    /** Oldest crash records out until the folder's records fit in max bytes (the newest one always stays). */
    public static void prune(File dir,long max){
        File[] l=crashes(dir);long sum=0;for(File f:l)sum+=f.length();
        for(int i=0;i<l.length-1&&sum>max;i++){long n=l[i].length();if(l[i].delete())sum-=n;}
    }

    // ---- the form ----
    /** application/x-www-form-urlencoded: the five fields under the given entry names (ENTRY's order). */
    public static String body(String[] entry,String app,String version,String device,String note,String log){
        String[] v={app,version,device,note==null?"":mask(note),clip(log,MAX_CHARS)};StringBuilder b=new StringBuilder();
        try{for(int i=0;i<v.length;i++){if(i>0)b.append('&');b.append(URLEncoder.encode(entry[i],"UTF-8")).append('=').append(URLEncoder.encode(v[i],"UTF-8"));}}
        catch(java.io.UnsupportedEncodingException e){throw new IllegalStateException(e);}
        return b.toString();
    }
    /** One POST, the body percent-encoded UTF-8 (body()); anything but 200 is an IOException. */
    public static void post(String url,String body)throws IOException{
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
        try{byte[] out=body.getBytes("UTF-8");
            c.setConnectTimeout(15000);c.setReadTimeout(20000);c.setRequestMethod("POST");c.setDoOutput(true);c.setInstanceFollowRedirects(false);
            c.setRequestProperty("Content-Type","application/x-www-form-urlencoded; charset=UTF-8");c.setFixedLengthStreamingMode(out.length);
            OutputStream o=c.getOutputStream();try{o.write(out);}finally{o.close();}
            int code=c.getResponseCode();if(code!=200)throw new IOException("HTTP "+code);}
        finally{c.disconnect();}
    }
    /** Sends now, or keeps the body for flush(): true when it went. */
    public static boolean send(File dir,String url,String body){
        try{post(url,body);return true;}
        catch(IOException|RuntimeException e){keep(dir,body,System.currentTimeMillis());return false;}
    }
    /** A body that did not go, waiting for a network: send-<ms>.t<tries made>. At most 10 wait (the oldest goes). */
    public static File keep(File dir,String body,long now){
        try{if(!dir.isDirectory()&&!dir.mkdirs())return null;
            File f=new File(dir,"send-"+now+".t1");write(f,body);
            File[] l=named(dir,"send-");for(int i=0;i<l.length-10;i++)l[i].delete();
            return f;}
        catch(IOException e){return null;}
    }
    public static int waiting(File dir){return named(dir,"send-").length;}
    /** Call with a network up: each kept body is tried once; sent ones are deleted, a failed one counts a try and is
     *  dropped after TRIES. Returns how many went. */
    public static int flush(File dir,String url){
        int sent=0;
        for(File f:named(dir,"send-")){
            try{post(url,read(f));f.delete();sent++;}
            catch(IOException|RuntimeException e){
                String n=f.getName();int at=n.lastIndexOf(".t"),tries=1;
                try{tries=Integer.parseInt(n.substring(at+2))+1;}catch(RuntimeException x){/* an odd name: counted as the first */}
                if(tries>=TRIES||at<0||!f.renameTo(new File(dir,n.substring(0,at)+".t"+tries)))f.delete();
                break;   // the network or the form is not answering: the rest wait for the next call
            }
        }
        return sent;
    }

    // ---- GitHub 이슈 (owner 12-14: an extra way beside the form, for those with an account): the issue page filled in, opened
    //      in the browser; the user posts it from their own account. No token in the app. ----
    public static final String ISSUES="https://github.com/sung9155/i30-pd-dashboard/issues/new";
    /** The whole address at most this long (browsers and GitHub take about 8 KB): past it the record is cut. */
    public static final int URL_MAX=8000;
    public static final String CUT="앞부분만 · 전체는 클립보드에 복사됨";
    private static final java.util.regex.Pattern ERR=java.util.regex.Pattern.compile("(?m)^\\s*(?:Caused by: )?(?:[\\w$]+\\.)*([\\w$]*(?:Exception|Error))\\b");
    /** "[차 오류] 1.34.1 NullPointerException": kind, the version in the record's first line (" · " parts: "버전 0.16 (16)" or
     *  "1.34.1") or the given one, the first exception's short name (none: the record's kind, e.g. 앱 멈춤). */
    public static String issueTitle(String kind,String version,String record){
        String v=version,err="";
        if(record!=null&&!record.isEmpty()){int n=record.indexOf('\n');String[] h=(n<0?record:record.substring(0,n)).split(" · ");
            if(h.length>1)v=h[1].replace("버전 ","");
            java.util.regex.Matcher m=ERR.matcher(record);
            if(m.find())err=m.group(1);else if(h[0].startsWith("앱 멈춤"))err="앱 멈춤";}   // CarCrash.STALL: the installer builds Report without CarCrash
        return mask("["+kind+"] "+v+(err.isEmpty()?"":" "+err));
    }
    /** The body: the note, then the report (already masked: text()) in a code block. */
    public static String issueBody(String note,String text){return lead(note)+text+(text.endsWith("\n")?"":"\n")+"```\n";}
    private static String lead(String note){return (note==null||note.isEmpty()?"":"설명: "+mask(note)+"\n\n")+"```\n";}
    /** The new-issue page with title, body and the bug label filled in, within URL_MAX: a longer report keeps its head (the
     *  app lines, the records) cut at a line end, then … and CUT (the caller copies issueBody whole to the clipboard). */
    public static String issueUrl(String title,String note,String text){
        String head=ISSUES+"?labels=bug&title="+enc(title)+"&body=",all=enc(issueBody(note,text));
        if(head.length()+all.length()<=URL_MAX)return head+all;
        String pre=lead(note),post="…\n```\n"+CUT+"\n";
        int room=URL_MAX-head.length()-enc(pre).length()-enc(post).length(),lo=0,hi=text.length();
        while(lo<hi){int mid=(lo+hi+1)>>>1;if(enc(text.substring(0,mid)).length()<=room)lo=mid;else hi=mid-1;}   // the longest head that fits
        if(lo>0&&Character.isHighSurrogate(text.charAt(lo-1)))lo--;
        int nl=text.lastIndexOf('\n',lo-1);
        return head+enc(pre+(nl>=0?text.substring(0,nl+1):text.substring(0,lo))+post);
    }
    public static boolean cut(String url){return url.endsWith(enc(CUT+"\n"));}
    static String enc(String s){
        try{return URLEncoder.encode(s,"UTF-8").replace("+","%20");}   // %20: a + in a query is not a space everywhere
        catch(java.io.UnsupportedEncodingException e){throw new IllegalStateException(e);}
    }

    // ---- files ----
    public static void write(File f,String s)throws IOException{FileOutputStream o=new FileOutputStream(f);try{o.write(s.getBytes("UTF-8"));}finally{o.close();}}
    public static String read(File f)throws IOException{
        InputStream in=new FileInputStream(f);
        try{ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[8192];for(int n;(n=in.read(buf))>0;)b.write(buf,0,n);return b.toString("UTF-8");}
        finally{in.close();}
    }
}
