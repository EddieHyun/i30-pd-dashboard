import com.veloster.vehicle.Look;
import com.veloster.vehicle.Theme;

/** B tokens (Look, owner 12-19): faces and text are the same warm greys in every theme, only the accent follows it. */
public final class LookTest {
    private static int checks;
    private static void check(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
    public static void main(String[] a){
        for(String id:Theme.IDS){Theme.select(id);Theme.mode(-1);Theme th=Theme.current();
            check(Look.map(0xff101315)==Look.S1&&Look.map(0xff040506)==Look.BG&&Look.map(0xff090b0c)==Look.BG,id+": panel S1, bg and header BG");
            check(Look.map(0xffe1edf2)==Look.TEXT&&Look.map(0xff91a5ae)==Look.TEXT2,id+": text and muted are B's");
            check(Look.map(0xffa4d9ef)==(0xff000000|th.map(0xffa4d9ef)),id+": the accent is the theme's");
            check(Look.map(0xffff4059)==th.map(0xffff4059),id+": warnings stay the theme's");
            check((Look.map(0x80101315)>>>24)==0x80,id+": alpha kept");
            check(Theme.contrast(Look.map(0xff04121a),Look.accent())>=3,id+": ink on the accent reads");
            for(int k:new int[]{Look.BG,Look.S1,Look.S2,Look.S3,Look.LINE,Look.TEXT,Look.TEXT2,Look.TEXT3})check(Look.map(k)==k,id+": a B step maps to itself");
            check(Look.neutral(0xff101315)&&Look.neutral(0xffa4d9ef)&&!Look.neutral(0xffffd21a)&&!Look.neutral(0xff2cd4e8)&&!Look.neutral(0xff261b09),id+": greys and N roles neutral, a lamp hue or a dark amber ink not");}
        Theme.select("n");Theme.mode(1);check(Look.accent()!=(0xff000000|Theme.current().own(0xffa4d9ef)),"모드 색 SPORT: the accent follows the drive mode");Theme.mode(-1);
        System.out.println("PASS LookTest "+checks+" checks");
    }
}
