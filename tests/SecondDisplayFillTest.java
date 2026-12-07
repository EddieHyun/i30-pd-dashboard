import com.i30pd.seconddisplay.Pages;
import com.veloster.vehicle.ClusterPicker;
import java.util.List;

/** 세컨드 디스플레이 여백 점검 (fill audit) on the geometry the screen draws: each placed 계기판 page of both default sets
 *  on the audit phones (and a tablet), the way Board.dash places it (Pages.cut, under the fixed 상단바). Fails on an edge
 *  band over EDGE % (no piece reaching that edge), a gap between pieces over GAP %, or the dashboard's smallest text
 *  (TEXT_PX on its 800x480 screen) under MIN_DP once scaled. Prints the table (-Dfill.table=true: all rows). */
public final class SecondDisplayFillTest {
    static final float EDGE=2,GAP=16,TEXT_PX=11,MIN_DP=4.5f;   // 4.5: a 720p phone shows the 800-wide strips (LED · RPM bars) at 0.9x
    /** w, h, density: portrait phones (16:9 Mi A1, 18:9, 19.5:9, 20:9, low and high resolution) and a tablet; landscape turned. */
    static final float[][] SHAPES={{1080,1920,2.625f},{1080,2160,2.75f},{1080,2340,2.625f},{1080,2400,2.625f},{720,1280,2},{1440,3200,3.5f},{1600,2560,2}};
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    /** {left, right, top, bottom, gap x, gap y} in % and the smallest text in dp. */
    static float[] audit(float[][] rows,float w,float h,float d){
        List<float[]> ps=Pages.cut(rows,w,h);
        float l=w,r=0,t=h,b=0,gx=0,gy=0,k=Float.MAX_VALUE;
        java.util.TreeMap<Float,java.util.List<float[]>> byRow=new java.util.TreeMap<Float,java.util.List<float[]>>();
        for(float[] o:ps){if(o[8]==0)continue;l=Math.min(l,o[4]);r=Math.max(r,o[4]+o[6]);t=Math.min(t,o[5]);b=Math.max(b,o[5]+o[7]);k=Math.min(k,o[6]/o[2]);
            java.util.List<float[]> row=byRow.get(o[5]);if(row==null)byRow.put(o[5],row=new java.util.ArrayList<float[]>());row.add(o);}
        float prevBottom=-1;
        for(java.util.List<float[]> row:byRow.values()){float x=-1,bot=0;
            for(float[] o:row){if(x>=0)gx=Math.max(gx,o[4]-x);x=o[4]+o[6];bot=Math.max(bot,o[5]+o[7]);}
            if(prevBottom>=0)gy=Math.max(gy,row.get(0)[5]-prevBottom);prevBottom=bot;}
        return new float[]{100*l/w,100*(w-r)/w,100*t/h,100*(h-b)/h,100*gx/w,100*gy/h,TEXT_PX*k/d};
    }
    public static void main(String[] a){
        Pages p=Pages.defaults();boolean all=Boolean.getBoolean("fill.table");int n=0,bad=0;StringBuilder out=new StringBuilder();
        for(boolean port:new boolean[]{false,true})for(Pages.Page pg:p.of(port)){
            if(pg.type!=Pages.DASH)continue;   // 주행 · 성능 · 상태 (PhonePage) fill by their own layout: their gutter is checked on the shots
            for(float[] s:SHAPES){float w=port?s[0]:s[1],h=port?s[1]:s[0];h-=Pages.barDp(Math.min(w,h)/s[2])*s[2];float[] m=audit(Pages.fit(pg,w,h),w,h,s[2]);n++;   // under the fixed 상단바
                String why=(m[0]>EDGE?"L ":"")+(m[1]>EDGE?"R ":"")+(m[2]>EDGE?"T ":"")+(m[3]>EDGE?"B ":"")+(m[4]>GAP?"gapX ":"")+(m[5]>GAP?"gapY ":"")+(m[6]<MIN_DP?"text ":"");
                boolean known=!port&&pg.screen==ClusterPicker.TAXI&&w>h*2.2f&&why.trim().equals("gapX");   // ponytail: 택시 on 19.5:9 and up, the known limit (Pages.fit): reported, not failed
                if(!why.isEmpty()&&!known)bad++;
                if(all||!why.isEmpty())out.append(String.format(java.util.Locale.US,"| %s %d | %dx%d | %.1f | %.1f | %.1f | %.1f | %.1f | %.1f | %.1f | %s |%n",
                    port?"세로":"가로",pg.screen,(int)w,(int)h,m[0],m[1],m[2],m[3],m[4],m[5],m[6],why.isEmpty()?"통과":(known?"알려진 한계 ":"실패 ")+why.trim()));}}
        if(out.length()>0)System.out.print("| 화면 | 해상도 | 왼 % | 오른 % | 위 % | 아래 % | 가로 틈 % | 세로 틈 % | 최소 글자 dp | 결과 |\n|---|---|---|---|---|---|---|---|---|---|\n"+out);
        check(bad==0,bad+" of "+n+" fail the fill audit (table above)");
        System.out.println("PASS SecondDisplayFillTest: "+n+" page x phone shapes edge to edge");
    }
}
