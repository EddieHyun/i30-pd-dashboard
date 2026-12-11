package com.i30pd.seconddisplay;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.hardware.Camera;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.view.Gravity;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.ReaderException;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import java.util.EnumMap;
import java.util.Map;

/**
 * QR로 가져오기 (커스텀 화면 2단계, owner 12-11): the web editor's QR code read with the phone's camera, in the app, without
 * the internet: the camera's preview (android.hardware.Camera, every Android the app runs on), each frame's brightness to
 * ZXing's QR reader (third_party/zxing: its QR reading part only, Apache 2.0) on a thread of its own, the first text read
 * returned to MainActivity (EXTRA_TEXT). The camera permission is asked here, when the scan is opened, not at the start.
 */
public final class QrScan extends Activity implements SurfaceHolder.Callback {
    static final String EXTRA_TEXT="qr";
    private static final int REQ_CAMERA=1;
    private SurfaceView view;private Camera cam;private boolean surface,done;
    private HandlerThread work;private Handler worker;
    private final QRCodeReader reader=new QRCodeReader();
    private final Map<DecodeHintType,Object> hints=new EnumMap<DecodeHintType,Object>(DecodeHintType.class);
    private int pw,ph;

    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        hints.put(DecodeHintType.TRY_HARDER,Boolean.TRUE);hints.put(DecodeHintType.CHARACTER_SET,"UTF-8");
        FrameLayout f=new FrameLayout(this);view=new SurfaceView(this);f.addView(view);
        f.addView(new Frame(this));
        TextView t=new TextView(this);t.setText(com.veloster.vehicle.PhoneText.tr("QR을 네모 안에"));t.setTextColor(Color.WHITE);t.setTextSize(18);t.setShadowLayer(4,0,0,Color.BLACK);
        f.addView(t,new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL));((FrameLayout.LayoutParams)t.getLayoutParams()).bottomMargin=(int)(32*getResources().getDisplayMetrics().density);
        setContentView(f);view.getHolder().addCallback(this);
        if(Build.VERSION.SDK_INT>=23&&checkSelfPermission("android.permission.CAMERA")!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{"android.permission.CAMERA"},REQ_CAMERA);
    }
    @Override public void onRequestPermissionsResult(int req,String[] p,int[] r){
        if(req!=REQ_CAMERA)return;
        if(r.length>0&&r[0]==PackageManager.PERMISSION_GRANTED)open();else fail("카메라 권한 필요");
    }
    @Override protected void onResume(){super.onResume();work=new HandlerThread("qr");work.start();worker=new Handler(work.getLooper());open();}
    @Override protected void onPause(){super.onPause();close();work.quit();}
    public void surfaceCreated(SurfaceHolder h){surface=true;open();}
    public void surfaceChanged(SurfaceHolder h,int fmt,int w,int hh){}
    public void surfaceDestroyed(SurfaceHolder h){surface=false;close();}

    private void open(){
        if(cam!=null||!surface||worker==null||Build.VERSION.SDK_INT>=23&&checkSelfPermission("android.permission.CAMERA")!=PackageManager.PERMISSION_GRANTED)return;
        int id=-1;Camera.CameraInfo info=new Camera.CameraInfo();
        for(int i=0;i<Camera.getNumberOfCameras();i++){Camera.getCameraInfo(i,info);if(info.facing==Camera.CameraInfo.CAMERA_FACING_BACK){id=i;break;}}
        if(id<0&&Camera.getNumberOfCameras()>0)id=0;
        if(id<0){fail("카메라 없음");return;}
        try{cam=Camera.open(id);Camera.getCameraInfo(id,info);
            Camera.Parameters ps=cam.getParameters();
            Camera.Size best=null;   // the largest preview up to 1920 wide: a dense code needs the pixels, more is only slower
            for(Camera.Size s:ps.getSupportedPreviewSizes())if(s.width<=1920&&(best==null||s.width*s.height>best.width*best.height))best=s;
            if(best!=null){ps.setPreviewSize(best.width,best.height);pw=best.width;ph=best.height;}else{Camera.Size s=ps.getPreviewSize();pw=s.width;ph=s.height;}
            if(ps.getSupportedFocusModes().contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE))ps.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
            else if(ps.getSupportedFocusModes().contains(Camera.Parameters.FOCUS_MODE_AUTO))ps.setFocusMode(Camera.Parameters.FOCUS_MODE_AUTO);
            cam.setParameters(ps);
            int deg=new int[]{0,90,180,270}[getWindowManager().getDefaultDisplay().getRotation()&3];
            cam.setDisplayOrientation(info.facing==Camera.CameraInfo.CAMERA_FACING_FRONT?(360-(info.orientation+deg)%360)%360:(info.orientation-deg+360)%360);
            cam.setPreviewDisplay(view.getHolder());cam.startPreview();
            if(Camera.Parameters.FOCUS_MODE_AUTO.equals(ps.getFocusMode()))focus();
            next();
        }catch(Exception e){close();fail("카메라 열기 실패");}
    }
    /** Auto focus every 2 s on a camera without the continuous mode. */
    private void focus(){
        final Camera c=cam;if(c==null)return;
        try{c.autoFocus(null);}catch(RuntimeException e){/* busy */}
        view.postDelayed(new Runnable(){public void run(){if(cam==c&&!done)focus();}},2000);
    }
    /** One frame at a time: the next is asked when this one is read (or not). */
    private void next(){
        final Camera c=cam;if(c==null||done)return;
        c.setOneShotPreviewCallback(new Camera.PreviewCallback(){public void onPreviewFrame(final byte[] data,Camera cc){
            if(data==null||worker==null){next();return;}
            final int w=pw,h=ph;
            worker.post(new Runnable(){public void run(){
                String text=null;
                try{text=reader.decode(new BinaryBitmap(new HybridBinarizer(new PlanarYUVLuminanceSource(data,w,h,0,0,w,h,false))),hints).getText();}
                catch(ReaderException|RuntimeException e){/* no code in this frame */}
                finally{reader.reset();}
                final String got=text;
                runOnUiThread(new Runnable(){public void run(){if(got!=null)found(got);else next();}});
            }});}});
    }
    private void found(String text){
        if(done)return;done=true;close();
        setResult(RESULT_OK,new Intent().putExtra(EXTRA_TEXT,text));finish();
    }
    private void fail(String why){Toast.makeText(this,com.veloster.vehicle.PhoneText.tr(why),Toast.LENGTH_LONG).show();done=true;finish();}
    private void close(){Camera c=cam;cam=null;if(c==null)return;try{c.setOneShotPreviewCallback(null);c.stopPreview();}catch(RuntimeException e){/* gone */}c.release();}

    /** The aiming square: dim around it, a white edge. */
    private static final class Frame extends View {
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Frame(Activity a){super(a);}
        @Override protected void onDraw(Canvas c){
            float w=getWidth(),h=getHeight(),s=Math.min(w,h)*0.7f,l=(w-s)/2,t=(h-s)/2;
            p.setStyle(Paint.Style.FILL);p.setColor(0x80000000);
            c.drawRect(0,0,w,t,p);c.drawRect(0,t+s,w,h,p);c.drawRect(0,t,l,t+s,p);c.drawRect(l+s,t,w,t+s,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3*getResources().getDisplayMetrics().density);p.setColor(Color.WHITE);c.drawRect(l,t,l+s,t+s,p);
        }
    }
}
