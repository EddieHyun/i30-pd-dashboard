package android.graphics;

import java.io.IOException;
import java.io.InputStream;

/** Preview-only android.graphics.BitmapFactory: decodes through ImageIO. */
public class BitmapFactory {
    public static class Options{public boolean inMutable,inScaled=true,inPurgeable,inInputShareable,inDither;public Bitmap.Config inPreferredConfig;public int inSampleSize=1;}
    public static Bitmap decodeStream(InputStream in){return decodeStream(in,null,null);}
    public static Bitmap decodeStream(InputStream in,Rect pad,Options o){
        try{java.awt.image.BufferedImage i=javax.imageio.ImageIO.read(in);if(i==null)return null;
            if(o!=null&&o.inPreferredConfig==Bitmap.Config.RGB_565){Bitmap b=Bitmap.createBitmap(i.getWidth(),i.getHeight(),Bitmap.Config.RGB_565);b.img.getGraphics().drawImage(i,0,0,null);return b;}
            return Bitmap.of(i);}catch(IOException e){return null;}}
}
