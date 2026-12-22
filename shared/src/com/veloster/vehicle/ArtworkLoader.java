package com.veloster.vehicle;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.view.View;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.lang.ref.WeakReference;

/** One background decoder with a replaceable pending job; never fetches artwork from a network. */
public final class ArtworkLoader {
    // A provider can keep a read blocked after close(): the worker never pins the page or its Activity (from upstream ee728de7).
    private final Context context;
    private final WeakReference<View> view;
    private long revision=-1,generation;
    private String trackKey="";
    private MediaState.Snapshot pending;
    private boolean running,closed;
    private volatile Bitmap bitmap;
    public ArtworkLoader(Context c,View v){context=c.getApplicationContext();view=new WeakReference<View>(v);}
    public Bitmap bitmap(){return bitmap;}
    public synchronized void request(MediaState.Snapshot track){
        if(closed)return;
        if(track==null){clear();return;}   // null: the screen no longer shows a cover
        if(track.artworkRevision==revision)return;
        generation++;
        revision=track.artworkRevision;
        String nextKey=track.source+"\n"+track.title;
        if(!trackKey.equals(nextKey))bitmap=null;   // the same track keeps what it shows until the decoder has the next (its own art, or the kept one)
        trackKey=nextKey;pending=track;
        if(running)return;
        running=true;
        new Thread(new Runnable(){public void run(){decodePending();}},"NMode-artwork").start();
    }
    public synchronized void open(){closed=false;revision=-1;}
    public synchronized void close(){closed=true;clear();}
    /** A return to the same track can reuse its revision while the old read is still in flight: a new generation drops it. */
    private void clear(){generation++;revision=-1;pending=null;bitmap=null;trackKey="";}
    private synchronized boolean current(long job){return generation==job;}
    private void decodePending(){
        while(true){
            final MediaState.Snapshot track;
            final long job;
            synchronized(this){
                if(closed||pending==null){running=false;return;}
                track=pending;pending=null;job=generation;
            }
            Bitmap decoded=null;
            try{
                byte[] bytes=track.artworkBytes;String key=ArtCache.key(track.artist,track.title);ArtCache cache=ArtCache.shared;
                if(bytes==null && track.artworkUri.length()>0)try{bytes=read(context,track.artworkUri);}catch(Exception e){android.util.Log.i("VehicleDash","Album artwork unavailable: "+e);}
                if(!current(job))continue;
                decoded=decode(bytes);
                if(decoded!=null&&track.artworkBytes==null&&cache!=null)cache.put(key,bytes);   // a file the stock app may overwrite (iPod, CarPlay, USB): kept by track
                if(decoded==null&&cache!=null)decoded=decode(cache.get(key));   // none from the stock app (or unreadable): the one kept for this track
            }catch(Exception e){android.util.Log.i("VehicleDash","Album artwork unavailable");}
            catch(OutOfMemoryError e){android.util.Log.i("VehicleDash","Album artwork exceeds decoder memory");}
            synchronized(this){if(generation!=job)continue;bitmap=decoded;}
            postRedraw(job);   // the floating window's has no view: its tick sees the new art
        }
    }
    private void postRedraw(final long job){
        View owner=view.get();
        if(owner==null)return;
        owner.post(new Runnable(){public void run(){View target=view.get();if(target!=null&&current(job))target.invalidate();}});
    }
    private Bitmap decode(byte[] bytes){
        if(bytes==null || bytes.length==0 || bytes.length>2*1024*1024)return null;
        BitmapFactory.Options options=new BitmapFactory.Options();options.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(bytes,0,bytes.length,options);
        if(options.outWidth<=0 || options.outHeight<=0 || options.outWidth>8192 || options.outHeight>8192)return null;
        options.inSampleSize=1;
        while(Math.max(options.outWidth,options.outHeight)/options.inSampleSize>512)options.inSampleSize*=2;
        options.inJustDecodeBounds=false;
        return BitmapFactory.decodeByteArray(bytes,0,bytes.length,options);
    }
    /** The art for the phone (CarOutlet.artSource, its own thread; issue #11): the kept one for the track (ArtCache), else
     *  the playing track's own (its bytes, or the stock app's file) when it is that track; as a JPEG of at most PHONE_PX a
     *  side (85 %), or the kept bytes as they are when they are a JPEG that small already (the phone's own iTunes cover
     *  comes back the same, so its "len" matches: nothing sent). Null: none. */
    public static final int PHONE_PX=300;
    public static byte[] forPhone(Context c,String key,MediaState.Snapshot t){
        long t0=android.os.SystemClock.uptimeMillis();ArtCache cache=ArtCache.shared;byte[] b=cache==null?null:cache.get(key);String from="kept";
        if(b==null&&t!=null&&key.equals(ArtCache.key(t.artist,t.title))){from="track";b=t.artworkBytes;
            if(b==null&&t.artworkUri.length()>0)try{b=read(c,t.artworkUri);}catch(Exception e){b=null;}}
        byte[] out=null;
        try{out=small(b);}catch(OutOfMemoryError e){out=null;}
        android.util.Log.i("VehicleDash","Media art for the phone: "+(out==null?"none":out.length+" B from "+from)+" in "+(android.os.SystemClock.uptimeMillis()-t0)+" ms");
        return out;
    }
    private static byte[] small(byte[] b){
        if(b==null||b.length==0||b.length>2*1024*1024)return null;
        BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(b,0,b.length,o);
        int w=o.outWidth,h=o.outHeight;if(w<=0||h<=0||w>8192||h>8192)return null;
        if(Math.max(w,h)<=PHONE_PX&&b[0]==(byte)0xff&&b[1]==(byte)0xd8)return b;   // a small JPEG: as it is
        o.inJustDecodeBounds=false;o.inSampleSize=1;while(Math.max(w,h)/(o.inSampleSize*2)>=PHONE_PX)o.inSampleSize*=2;
        Bitmap d=BitmapFactory.decodeByteArray(b,0,b.length,o);if(d==null)return null;
        float k=Math.min(1f,PHONE_PX/(float)Math.max(d.getWidth(),d.getHeight()));
        Bitmap s=k<1f?Bitmap.createScaledBitmap(d,Math.max(1,Math.round(d.getWidth()*k)),Math.max(1,Math.round(d.getHeight()*k)),true):d;
        try{ByteArrayOutputStream out=new ByteArrayOutputStream(32*1024);if(!s.compress(Bitmap.CompressFormat.JPEG,85,out))return null;return out.toByteArray();}
        finally{if(s!=d)s.recycle();d.recycle();}
    }
    private static byte[] read(Context context,String value)throws Exception{
        Uri uri=Uri.parse(value);
        if(uri.getScheme()==null)uri=Uri.fromFile(new File(value));
        String scheme=uri.getScheme();
        if(!"file".equals(scheme)&&!"content".equals(scheme))return null;
        InputStream in=context.getContentResolver().openInputStream(uri);
        if(in==null)return null;
        try{
            ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] block=new byte[8192];int count;
            while((count=in.read(block))!=-1){if(out.size()+count>2*1024*1024)return null;out.write(block,0,count);}
            return out.toByteArray();
        }finally{in.close();}
    }
}
