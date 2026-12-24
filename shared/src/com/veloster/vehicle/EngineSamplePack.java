package com.veloster.vehicle;

import java.io.*;
import java.security.MessageDigest;
import java.util.Properties;

/** Bounded, integrity-checked PCM data loader. External recordings keep their own license and provenance.
 *  Reads a folder (the NEMESIS pack the phone brings) or any other Files (LoopEngine's pack in the APK's assets). */
public final class EngineSamplePack {
    private EngineSamplePack(){}
    /** Where a pack's files come from; names are checked before they get here. */
    public interface Files{InputStream open(String name)throws IOException;}
    public static Files in(final File folder){return new Files(){public InputStream open(String name)throws IOException{return new FileInputStream(new File(folder,name));}};}
    public static File folder(File files){return new File(files,"engine-packs/nemesis-v1");}
    public static boolean installed(File folder){return new File(folder,"bank.properties").isFile();}
    public static RecordedEngine open(File folder,int profile)throws IOException{
        if(profile<0||profile>=RecordedEngine.IDS.length)throw new IOException("Unknown recording profile");
        Files files=in(folder);Properties p=manifest(files);
        String id=RecordedEngine.IDS[profile];
        RecordedEngine.Layer[] on=layers(files,p,p.getProperty(id+".on")),off=layers(files,p,p.getProperty(id+".off"));
        String limit=p.getProperty(id+".limit");RecordedEngine.Layer limiter=limit==null?null:layers(files,p,limit)[0];
        return new RecordedEngine(on,off,limiter);
    }
    /** bank.properties, version 1 at 11025 Hz. */
    static Properties manifest(Files files)throws IOException{
        byte[] m=read(files,"bank.properties",16384);if(m==null)throw new IOException("Recording manifest too large");
        Properties p=new Properties();p.load(new ByteArrayInputStream(m));
        if(!"1".equals(p.getProperty("version"))||!"11025".equals(p.getProperty("rate")))throw new IOException("Unsupported recording pack");
        return p;
    }
    /** The whole file, or null when it holds more than max bytes. */
    private static byte[] read(Files files,String name,int max)throws IOException{
        InputStream in=files.open(name);
        try{ByteArrayOutputStream out=new ByteArrayOutputStream(Math.min(max,65536));byte[] b=new byte[8192];int n,total=0;
            while((n=in.read(b))>0){total+=n;if(total>max)return null;out.write(b,0,n);}
            return out.toByteArray();}
        finally{in.close();}
    }
    static RecordedEngine.Layer[] layers(Files files,Properties p,String list)throws IOException{
        if(list==null)throw new IOException("Missing recording layers");String[] entries=list.split(",");
        if(entries.length<1||entries.length>20)throw new IOException("Invalid recording layers");
        RecordedEngine.Layer[] result=new RecordedEngine.Layer[entries.length];double previous=0;
        for(int i=0;i<entries.length;i++){
            String[] fields=entries[i].split(":");if(fields.length!=3||!fields[0].matches("[a-z0-9_]+\\.pcm"))throw new IOException("Invalid recording path");
            double rpm,band;
            try{rpm=Double.parseDouble(fields[1]);band=Double.parseDouble(fields[2]);}catch(NumberFormatException bad){throw new IOException("Invalid recording RPM",bad);}
            if(!(rpm>=100&&rpm<=20000&&band>previous&&band<=20000))throw new IOException("Invalid recording RPM order");previous=band;
            byte[] bytes=read(files,fields[0],2*1024*1024);
            if(bytes==null||bytes.length<256||(bytes.length&1)!=0)throw new IOException("Invalid recording length");
            try{
                byte[] hash=MessageDigest.getInstance("SHA-256").digest(bytes);StringBuilder hex=new StringBuilder();
                for(byte v:hash){hex.append(Character.forDigit((v>>4)&15,16));hex.append(Character.forDigit(v&15,16));}
                if(!hex.toString().equals(p.getProperty(fields[0]+".sha256")))throw new IOException("Recording checksum mismatch");
            }catch(java.security.NoSuchAlgorithmException impossible){throw new IOException(impossible);}
            short[] pcm=new short[bytes.length/2];java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(pcm);   // in one call: a loop over 1.2 MB is slow on Dalvik
            result[i]=new RecordedEngine.Layer(pcm,rpm,band);
        }
        return result;
    }
}
