package com.veloster.vehicle;

import android.graphics.Bitmap;

/** N앰프's picture of the moment: AmpScenes computed on one worker (a maze frame would hold the UI thread), its pixels put
 *  into the one bitmap by next(), on the UI thread, while the worker waits. The worker ends itself a second after the last
 *  request, whatever way the screen went; release() lets go of the pixels and the bitmap too. */
final class AmpFilm implements Runnable {
    private AmpScenes scenes;
    private Bitmap picture;
    private Thread worker;
    private boolean busy,ready;
    private int id,w,h;
    /** Three frames in a row over this (of the 50 a frame has): from then on the maze is computed at half the resolution. */
    static final float SLOW_MS=20;
    private int slow;
    private long at;
    private float speed,rpm,low;
    /** The last frame's time on the worker, ms ("dump", AmpFacesTest). */
    volatile float took;

    synchronized Bitmap next(int id,long now,float speed,float rpm,float low,int w,int h){
        if(scenes==null){   // the first frame here: a new picture (or the list's preview) is never blank
            scenes=new AmpScenes();picture=Bitmap.createBitmap(AmpScenes.W,AmpScenes.H,Bitmap.Config.ARGB_8888);
            busy=false;scenes.view(w,h);ready=scenes.render(id,now,speed,rpm,low);
        }
        if(ready){ready=false;picture.setPixels(scenes.pixels,0,AmpScenes.W,0,0,AmpScenes.W,AmpScenes.H);}
        if(!busy){
            this.id=id;at=now;this.speed=speed;this.rpm=rpm;this.low=low;this.w=w;this.h=h;busy=true;
            if(worker==null){worker=new Thread(this,"N-Amp scene");worker.start();}else notifyAll();
        }
        return picture;
    }
    synchronized void release(){scenes=null;picture=ClusterKit.recycle(picture);busy=ready=false;notifyAll();}
    synchronized boolean idle(){return worker==null;}
    /** The worker is done with what was asked (AmpFacesTest). */
    synchronized boolean settled(){return !busy;}

    // No thread priority below normal: 4.2 gives the background group 5 % of the CPU.
    public void run(){
        for(;;){
            AmpScenes s;int id,w,h;long at;float speed,rpm,low;
            synchronized(this){
                if(!busy&&scenes!=null)try{wait(1000);}catch(InterruptedException ignored){}
                if(!busy){worker=null;return;}
                s=scenes;id=this.id;w=this.w;h=this.h;at=this.at;speed=this.speed;rpm=this.rpm;low=this.low;
            }
            long t=System.nanoTime();
            s.view(w,h);boolean drawn=s.render(id,at,speed,rpm,low);
            if(drawn){took=(System.nanoTime()-t)/1e6f;slow=took>SLOW_MS?slow+1:0;if(slow>=3)s.coarse=true;}
            synchronized(this){if(scenes==s){busy=false;ready=drawn;}}
        }
    }
}
