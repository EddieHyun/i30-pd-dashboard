import android.graphics.Bitmap;
import android.graphics.Canvas;
import com.veloster.vehicle.Crossfade;

/** The theme / day-night crossfade: alpha 255 -> 0 in 0.5 s, the one bitmap kept, a frame wanted only while it runs. */
public final class CrossfadeTest {
    private static int checks;
    private static void check(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
    public static void main(String[] args){
        check(Crossfade.alpha(0)==255&&Crossfade.alpha(250)==128&&Crossfade.alpha(499)>0,"255 at the change, half way at 250 ms");
        check(Crossfade.alpha(500)==0&&Crossfade.alpha(10000)==0&&Crossfade.alpha(-5)==0,"gone from 0.5 s on, and for a clock step back");
        for(long t=0,a=256;t<500;t+=16){int v=Crossfade.alpha(t);check(v<a,"falls every frame");a=v;}
        Crossfade f=new Crossfade();Canvas screen=new Canvas(Bitmap.createBitmap(4,4,Bitmap.Config.ARGB_8888));
        check(!f.running(0)&&!f.draw(screen,0),"nothing before a change: no extra frames");
        check(f.begin(0,4)==null,"no size: no fade");
        Canvas a=f.begin(4,4);f.start(1000);
        check(a!=null&&f.running(1000)&&f.draw(screen,1000)&&f.draw(screen,1499),"runs for 0.5 s");
        check(!f.draw(screen,1500)&&!f.running(1500)&&!f.draw(screen,1600),"then stops by itself");
        check(f.begin(4,4)==a,"the same bitmap next time (no allocation per change)");
        check(f.begin(8,4)!=a,"a new one only when the size changes");
        System.out.println("PASS "+checks+" crossfade checks");
    }
}
