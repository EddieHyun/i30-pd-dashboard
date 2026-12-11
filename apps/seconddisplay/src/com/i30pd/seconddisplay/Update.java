package com.i30pd.seconddisplay;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 폰 앱 업데이트: phone.json (versionCode, versionName, sha256, apk) and the APK beside it, from the channel's release:
 *  정식 = the latest release, 테스트 = phone-test (docs/PHONE_RELEASE.md). Plain Java: host-tested (PhoneUpdateTest). The APK is kept only when its sha256 matches the
 *  json's; Android itself refuses one signed with another key. */
final class Update {
    private Update(){}
    static final String TEST="https://github.com/sung9155/i30-pd-dashboard/releases/download/phone-test/",
        STABLE="https://github.com/sung9155/i30-pd-dashboard/releases/latest/download/";
    /** The channel's release folder: 테스트 = phone-test, 정식 = the latest release. */
    static String base(boolean test){return test?TEST:STABLE;}

    static final class Info {
        final int code;final String name,sha,apk,base;
        Info(int code,String name,String sha,String apk,String base){this.code=code;this.name=name;this.sha=sha;this.apk=apk;this.base=base;}
        /** Only a file of the same release: phone.json names the asset, never a host. */
        String url(){return base+apk;}
    }
    /** phone.json, flat: {"versionCode":3,"versionName":"0.3","sha256":"<64 hex>","apk":"seconddisplay.apk"}. null: not that. */
    static Info parse(String json,String base){
        if(json==null)return null;
        String code=field(json,"versionCode","(\\d{1,9})"),sha=field(json,"sha256","\"([0-9a-fA-F]{64})\""),
            apk=field(json,"apk","\"([A-Za-z0-9._-]{1,80}\\.apk)\""),name=field(json,"versionName","\"([^\"\\\\]{0,40})\"");
        if(code==null||sha==null||apk==null)return null;
        return new Info(Integer.parseInt(code),name==null?code:name,sha.toLowerCase(Locale.US),apk,base);
    }
    private static String field(String json,String key,String value){
        Matcher m=Pattern.compile("\""+key+"\"\\s*:\\s*"+value).matcher(json);return m.find()?m.group(1):null;}
    /** A newer build than this one: only a higher versionCode (Android refuses a lower one anyway). */
    static boolean newer(int have,Info in){return in!=null&&in.code>have;}
    /** The install screen waits while the car moves: speed > 0 from a live link (stale or no car: not driving). */
    static boolean driving(boolean fresh,Double speed){return fresh&&speed!=null&&speed>0;}
    /** The same from the car's own lines only (MainActivity.liveKmh, owner 12-10): a replay's speed (a recording at 100 km/h
     *  on a parked phone) never locks anything; the car's line older than 2 s: not driving. */
    static boolean driving(long liveAt,double liveKmh,long now){return driving(liveAt>0&&now-liveAt<2000,Double.isNaN(liveKmh)?null:liveKmh);}

    interface Progress{void at(int percent);}
    /** GET into memory, at most max bytes (phone.json). */
    static String get(String url,int max)throws IOException{return new String(bytes(url,max),"UTF-8");}
    /** GET into memory, at most max bytes (둘러보기's previews too). */
    static byte[] bytes(String url,int max)throws IOException{
        HttpURLConnection c=open(url);
        try{InputStream in=c.getInputStream();java.io.ByteArrayOutputStream b=new java.io.ByteArrayOutputStream();byte[] buf=new byte[4096];int n;
            try{while((n=in.read(buf))>0){b.write(buf,0,n);if(b.size()>max)throw new IOException("too big");}}finally{in.close();}
            return b.toByteArray();}
        finally{c.disconnect();}
    }
    /** The APK into to, kept only when its sha256 is the json's (else deleted, false). */
    static boolean download(Info in,File to,Progress p)throws IOException{
        HttpURLConnection c=open(in.url());
        try{long total=c.getContentLength();InputStream s=c.getInputStream();OutputStream o=new FileOutputStream(to);
            try{byte[] buf=new byte[16384];long got=0;int n,last=-1;
                while((n=s.read(buf))>0){o.write(buf,0,n);got+=n;int pc=total>0?(int)(got*100/total):-1;if(pc!=last&&p!=null){last=pc;p.at(pc);}}}
            finally{o.close();s.close();}}
        finally{c.disconnect();}
        return keep(to,in.sha);
    }
    /** A downloaded file stays only when it is the one the json names; otherwise it is deleted (false). */
    static boolean keep(File f,String sha)throws IOException{
        if(sha!=null&&sha.equalsIgnoreCase(sha256(f)))return true;
        f.delete();return false;
    }
    static String sha256(File f)throws IOException{
        try{MessageDigest d=MessageDigest.getInstance("SHA-256");InputStream in=new java.io.FileInputStream(f);
            try{byte[] buf=new byte[16384];int n;while((n=in.read(buf))>0)d.update(buf,0,n);}finally{in.close();}
            StringBuilder b=new StringBuilder();for(byte x:d.digest())b.append(String.format(Locale.US,"%02x",x&255));return b.toString();}
        catch(NoSuchAlgorithmException e){throw new IOException(e);}
    }
    static HttpURLConnection open(String url)throws IOException{
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();   // github.com → its file host: https to https, followed
        c.setConnectTimeout(15000);c.setReadTimeout(30000);c.setUseCaches(false);
        int code=c.getResponseCode();if(code!=200){c.disconnect();throw new IOException("HTTP "+code);}
        return c;
    }
}
