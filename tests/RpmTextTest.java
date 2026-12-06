import com.veloster.vehicle.RpmText;
import com.veloster.vehicle.Tiles;

/** 설정 → 언어 · 단위 → RPM 숫자 단위: nearest multiple of 1 / 5 / 10 / 50, default 10, a bad saved value back to 10. */
public final class RpmTextTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args){
        check(RpmText.step==10,"default 10");
        check(RpmText.step(3524)==3520&&RpmText.step(3525)==3530&&RpmText.step(3526)==3530,"10: nearest, halves up");
        check(Float.isNaN(RpmText.step(Float.NaN)),"NaN stays");
        check("3,530".equals(com.veloster.vehicle.Fmt.f("%,d",RpmText.step(3527.4f))),"prints as an integer");
        check("3530".equals(Tiles.text(0,3527))&&Tiles.textKey(0,3527)==Tiles.textKey(0,3532),"tiles follow, change key matches the text");
        RpmText.set(1);check(RpmText.step(3527.4f)==3527&&"3527".equals(Tiles.text(0,3527.4f)),"1: every rpm");
        RpmText.set(5);check(RpmText.step(3527)==3525&&RpmText.step(3528)==3530,"5");
        RpmText.set(50);check(RpmText.step(3524)==3500&&RpmText.step(3525)==3550&&RpmText.step(780)==800,"50");
        check(RpmText.next()==1,"the row cycles 50 -> 1");
        for(int bad:new int[]{0,-10,2,100,7000}){RpmText.set(bad);check(RpmText.step==10,"bad saved value "+bad+" -> 10");}
        check(RpmText.valid(5)==5&&RpmText.valid(3)==10,"valid");
        check(Tiles.text(7,57.4f).equals("57"),"other signals untouched");
        System.out.println("PASS rpm text checks");
    }
}
