import android.graphics.Bitmap;
import android.graphics.Canvas;
import com.veloster.vehicle.Crossfade;
import com.veloster.vehicle.Look;
import com.veloster.vehicle.DayNight;
import com.veloster.vehicle.Theme;

/** The theme / day-night crossfade: alpha 255 -> 0 in 0.5 s, the one bitmap kept, a frame wanted only while it runs. */
public final class CrossfadeTest {
    private static int checks;
    private static void check(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
    // what the old frame was drawn with, and how many times
    private static String oldTheme;private static int oldAccent,olds;private static boolean oldNight;
    private static final Crossfade.Old OLD=new Crossfade.Old(){public void draw(Canvas c){olds++;oldTheme=Theme.current().id;oldAccent=Theme.modeAccent();oldNight=DayNight.HOLD.night;}};
    /** Crossfade.look, the one place: 테마, 모드 색 (2026-12-07: a drive-mode change did not fade) and the day / night (B's night look, every window). */
    private static void lookChanges(){
        Theme.select("n");Theme.mode(-1);DayNight.HOLD.night=true;
        Crossfade dash=new Crossfade(),flt=new Crossfade();
        check(!dash.look(4,4,0,OLD)&&!flt.look(4,4,0,OLD)&&olds==0,"the first frame only remembers");
        check(!dash.look(4,4,16,OLD)&&!dash.running(16)&&olds==0,"no change: no old frame, no extra frames");
        Theme.mode(0);check(!dash.look(4,4,32,OLD)&&olds==0,"NORMAL after no mode yet: the same colours, no fade");
        Theme.mode(1);int sport=Theme.modeAccent();
        check(dash.look(4,4,1000,OLD)&&olds==1&&oldAccent==0&&"n".equals(oldTheme),"SPORT: the old frame drawn in the theme's own accent");
        check(Theme.modeAccent()==sport&&Theme.modeCode()==1,"then SPORT is back for the new frame");
        check(dash.running(1499)&&!dash.running(1500),"and the drive-mode change fades for 0.5 s");
        check(flt.look(4,4,1000,OLD)&&olds==2&&oldAccent==0,"the floating window fades the drive mode too");
        Theme.mode(3);check(dash.look(4,4,2000,OLD)&&oldAccent==sport&&Theme.modeAccent()!=sport&&Theme.modeAccent()!=0,"SPORT -> ECO: from SPORT's accent");
        Theme.mode(-1);check(dash.look(4,4,3000,OLD)&&Theme.modeAccent()==0,"모드 색 off / mode lost: fades back to the theme");
        String other=Theme.IDS[1];Theme.select(other);
        check(dash.look(4,4,4000,OLD)&&"n".equals(oldTheme)&&other.equals(Theme.current().id),"a theme pick: the old theme for the old frame, the new one after");
        DayNight.HOLD.night=false;
        check(dash.look(4,4,5000,OLD)&&oldNight&&!DayNight.HOLD.night,"day / night fades the dashboard too (B's night look on every window): the old frame at night");
        flt.look(4,4,4000,OLD);int before=olds;   // the floating window takes the theme change
        DayNight.HOLD.night=true;flt.look(4,4,4500,OLD);DayNight.HOLD.night=false;
        check(flt.look(4,4,6000,OLD)&&olds==before+2&&oldNight&&!DayNight.HOLD.night,"night -> day: the floating window's old frame at night, day after");
        Theme.mode(1);check(!flt.look(0,0,7000,OLD)&&!flt.look(4,4,7016,OLD),"no window: remembered without a fade (none when it comes back)");
        Theme.select("n");Theme.mode(-1);DayNight.HOLD.night=true;
        Look.sync(true);check(Look.night&&Look.TEXT!=0xfff3f1ec&&Look.S1!=0xff161618&&Look.map(0xffe1edf2)==Look.TEXT,"B 밤: text and faces a step down, map follows");
        Look.sync(false);check(!Look.night&&Look.TEXT==0xfff3f1ec&&Look.S1==0xff161618,"B 낮: the day tokens back");
        Theme.select("night");Look.sync(false);check(Look.night,"the 야간 theme: B's night look by day too");
        Theme.select("n");Look.sync(false);DayNight.HOLD.night=true;
    }
    /** 모드 테마 (owner 12-11): SPORT / ECO in their own theme over the chosen one, faded, the chosen one kept for settings. */
    private static void modeTheme(){
        Theme.select("n");Theme.mode(-1);Theme.show(null);Theme.modeThemeOn=false;
        check(Theme.forMode(1)==null&&Theme.forMode(3)==null,"off: no mode theme, as before");
        Theme.modeThemeOn=true;Theme.ecoTheme=Theme.ECO_DEFAULT;Theme.sportTheme=Theme.SPORT_DEFAULT;
        check(Theme.forMode(0)==null&&Theme.forMode(-1)==null&&Theme.forMode(2)==null,"NORMAL, no mode, an unknown code: the chosen theme");
        check("red".equals(Theme.forMode(1).id)&&"emerald".equals(Theme.forMode(3).id),"the suggested pair: SPORT red, ECO emerald");
        Crossfade dash=new Crossfade();dash.look(4,4,0,OLD);int before=olds;
        Theme.show(Theme.forMode(1));
        check("red".equals(Theme.current().id)&&"n".equals(Theme.chosen().id),"SPORT shows red, the chosen theme stays N");
        check(dash.look(4,4,1000,OLD)&&olds==before+1&&"n".equals(oldTheme)&&"red".equals(Theme.current().id)&&Theme.shown()!=null,"faded from N, red after (shown put back)");
        Theme.select("teal");check("red".equals(Theme.current().id)&&"teal".equals(Theme.chosen().id),"a pick while in SPORT changes the chosen theme only");
        Theme.show(Theme.forMode(0));check("teal".equals(Theme.current().id)&&dash.look(4,4,2000,OLD)&&"red".equals(oldTheme),"back to NORMAL: from red to the chosen theme");
        Theme.sportTheme="nope";check("n".equals(Theme.forMode(1).id),"an unknown saved id: N, never null");
        Theme.modeThemeOn=false;Theme.sportTheme=Theme.SPORT_DEFAULT;Theme.show(null);Theme.select("n");
    }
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
        lookChanges();
        modeTheme();
        System.out.println("PASS "+checks+" crossfade checks");
    }
}
