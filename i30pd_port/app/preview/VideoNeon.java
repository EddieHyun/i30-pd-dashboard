package com.veloster.vehicle;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import com.veloster.neondrive.*;
import java.awt.image.BufferedImage;

/** VideoPreview's 네온 드라이브, moved on as NeonView does. */
final class VideoNeon implements VideoPreview.Page {
    private final NeonRenderer r=new NeonRenderer();private final DriveModel model=new DriveModel();private PdSignals signals;
    private final TripSummary trip=new TripSummary();   // TIME and DIST, counted from the first block fed
    VideoNeon(String page){
        r.setCar(CarSprite.i30(CarPaint.body(0)));r.setTheme(com.veloster.neondrive.Theme.NIGHT);r.setClock(true,"12:00","","");
        r.setGearMode(NeonRenderer.GEARS_DCT);model.setEightSpeed(true);
    }
    public void block(Telemetry m,long t){trip.feed(m.snapshot(t),t,t);trip.publish();}
    public void frame(BufferedImage img,Telemetry m,long t,boolean before){
        if(signals==null)signals=new PdSignals(m);
        float dt=1f/VideoPreview.FPS;DriveModel.State s=model.update(signals,t,dt);
        r.setMode(ModeLook.of(s.driveMode),s.driveMode>=0,t,dt);model.setPace(r.modePace());if(before)return;
        Bitmap b=Bitmap.createBitmap(img.getWidth(),img.getHeight(),Bitmap.Config.ARGB_8888);r.draw(new Canvas(b),b.getWidth(),b.getHeight(),s);
        img.createGraphics().drawImage(b.image(),0,0,null);
    }
}
