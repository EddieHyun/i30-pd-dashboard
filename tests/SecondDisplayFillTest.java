import com.i30pd.seconddisplay.Pages;
import com.veloster.vehicle.ClusterPicker;
import java.util.List;

/** 세컨드 디스플레이 여백 점검 (fill audit) on the geometry the screen draws: each placed 계기판 page of both default sets
 *  on the audit phones (and a tablet), the way Board.dash places it (Pages.cut, under the fixed 상단바). Fails on an edge
 *  band over EDGE % (no piece reaching that edge), a gap between pieces over GAP %, or the dashboard's smallest text
 *  (TEXT_PX on its 800x480 screen) under MIN_DP once scaled. Prints the table (-Dfill.table=true: all rows). */
public final class SecondDisplayFillTest {
    static final float EDGE=2,GAP=16,TEXT_PX=11,MIN_DP=4.5f,TILE_DP=72,STRETCH=0.5f;   // TILE_DP: the narrowest readable spare tile; STRETCH: % a row's cells may widen   // 4.5: a 720p phone shows the 800-wide strips (LED · RPM bars) at 0.9x
    /* side: each row's own empty side band or gap that no spare tile takes; one a tile fits in (Pages.SPARE_MIN_DP) fails.
     * narrow: a spare tile under TILE_DP wide; wide: a row's cells widened over STRETCH % (a leftover too narrow for a tile). */
    /** w, h, density: portrait phones (16:9 Mi A1, 18:9, 19.5:9, 20:9, low and high resolution) and a tablet; landscape turned. */
    static final float[][] SHAPES={{1080,1920,2.625f},{1080,2160,2.75f},{1080,2340,2.625f},{1080,2400,2.625f},{720,1280,2},{1440,3200,3.5f},{1600,2560,2},{1080,2520,2.625f}};   // 21:9 last; a big 화면 배율 only in the round check below (its dp text is the same px)
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    /** {left, right, top, bottom, gap x, gap y} in % and the smallest text in dp. */
    static float[] audit(Pages.Page pg,float[][] rows,int screen,float w,float h,float d){
        float spareMin=Pages.SPARE_MIN_DP*d;List<float[]> ps=pg.screen==0?Pages.placeOwn(pg,w,h,0):Pages.cut(rows,w,h,spareMin,Pages.tileSize(Pages.tileLayout(screen)));   // as Board.dash: wide leftovers into one band for spare tiles
        float l=w,r=0,t=h,b=0,gx=0,gy=0,k=Float.MAX_VALUE;
        java.util.TreeMap<Float,java.util.List<float[]>> byRow=new java.util.TreeMap<Float,java.util.List<float[]>>();
        for(float[] o:ps){if(o[8]==0)continue;l=Math.min(l,o[4]);r=Math.max(r,o[4]+o[6]);t=Math.min(t,o[5]);b=Math.max(b,o[5]+o[7]);k=Math.min(k,o[6]/o[2]);
            java.util.List<float[]> row=byRow.get(o[5]);if(row==null)byRow.put(o[5],row=new java.util.ArrayList<float[]>());row.add(o);}
        if(h-b<spareMin)b=h;   // under a tile row left below (one row at the top, or the height noStretch freed): the last row's own band reaches the edge (Pages.cut)   // one row at the top, under a tile left below: its own band reaches the edge (Pages.cut)
        float prevBottom=-1;
        for(java.util.List<float[]> row:byRow.values()){float x=-1,bot=0;
            for(float[] o:row){if(x>=0)gx=Math.max(gx,o[4]-x);x=o[4]+o[6];bot=Math.max(bot,o[5]+o[7]);}
            if(prevBottom>=0)gy=Math.max(gy,row.get(0)[5]-prevBottom);prevBottom=bot;}
        // each row on its own: its empty spans (sides, between pieces) that Board's spare tiles do not take (under SPARE_MIN_DP)
        float side=0;java.util.List<float[]> spare=Pages.spare(ps,w,spareMin);
        float tile=Float.MAX_VALUE,wide=0;int lay=Pages.spareLayout(screen,spare,d);float[] ts=Pages.tileSize(lay);   // as Board.spareTiles
        for(float[] q:spare){l=Math.min(l,q[0]);r=Math.max(r,q[0]+q[2]);b=Math.max(b,q[1]+q[3]);   // a spare band holds value tiles: it reaches the edge
            if(!Pages.faced(screen))for(float[] o:Pages.spareGrid(q,ts[0],ts[1],Pages.TILE_MIN_DP*d,lay<0&&screen!=ClusterPicker.TAXI)){tile=Math.min(tile,ts[0]*o[2]/d);k=Math.min(k,o[2]);}}   // and their text counts in the smallest
        if(Pages.faced(screen)&&!spare.isEmpty()){List<float[]> fs=Pages.sideFaces(screen,spare,d);check(!fs.isEmpty(),screen+": faces in its bands");   // 퍼포먼스 · 기록: more of their own cards
            for(float[] o:fs){boolean dial=Pages.dial(o,d);tile=Math.min(tile,o[2]/d);k=Math.min(k,Math.min(o[2]/(dial?252:Pages.CARD_W),o[3]/(dial?190:Pages.CARD_H)));
                check(o[0]>=0&&o[1]>=0&&o[0]+o[2]<=w&&o[1]+o[3]<=h,screen+": a face inside the phone "+java.util.Arrays.toString(o));
                for(float[] q:fs)check(q==o||q[0]>=o[0]+o[2]||o[0]>=q[0]+q[2]||q[1]>=o[1]+o[3]||o[1]>=q[1]+q[3],screen+": two faces overlap");
                for(float[] q:ps)check(q[8]==0||q[4]+q[6]-8*o[4]<=o[0]||o[0]+o[2]<=q[4]+8*o[4]||q[5]+q[7]<=o[1]+8*o[4]||o[1]+o[3]<=q[5]+8*o[4],screen+": a face over the page's own");}}
        for(float[] o:ps)if(o[8]>0)wide=Math.max(wide,100*((o[6]/o[2])/(o[7]/o[3])-1));
        for(java.util.List<float[]> row:byRow.values()){java.util.List<float[]> rr=new java.util.ArrayList<float[]>(row);
            java.util.Collections.sort(rr,new java.util.Comparator<float[]>(){public int compare(float[] p,float[] q){return Float.compare(p[4],q[4]);}});
            float x=0;for(float[] o:rr){side=Math.max(side,unfilled(x,o[4],o[5],spare));x=o[4]+o[6];}side=Math.max(side,unfilled(x,w,rr.get(0)[5],spare));}
        return new float[]{100*l/w,100*(w-r)/w,100*t/h,100*(h-b)/h,100*gx/w,100*gy/h,TEXT_PX*k/d,100*side/w,side/d,tile==Float.MAX_VALUE?0:tile,wide};
    }
    /** An empty span x0..x1 on the row at y: 0 when a spare band covers it, else its width. */
    static float unfilled(float x0,float x1,float y,java.util.List<float[]> spare){
        if(x1-x0<1)return 0;for(float[] s:spare)if(s[1]<=y+0.5f&&s[1]+s[3]>y&&s[0]<=x0+0.5f&&s[0]+s[2]>=x1-0.5f)return 0;return x1-x0;
    }
    static float[][] concat2(float[][] a,float[] b){float[][] r=java.util.Arrays.copyOf(a,a.length+1);r[a.length]=b;return r;}
    static java.util.List<Pages.Page> concat(java.util.List<Pages.Page> a,java.util.List<Pages.Page> b){java.util.List<Pages.Page> l=new java.util.ArrayList<Pages.Page>(a);l.addAll(b);return l;}
    public static void main(String[] a){
        Pages p=Pages.defaults();boolean all=Boolean.getBoolean("fill.table");int n=0,bad=0;StringBuilder out=new StringBuilder();
        java.util.List<Pages.Page> whole=new java.util.ArrayList<Pages.Page>();for(int s:Pages.dashScreens())if(Pages.rowsFor(s,true)==null||Pages.faced(s)){Pages.Page q=new Pages.Page();q.type=Pages.DASH;q.screen=s;whole.add(q);}
        for(boolean port:new boolean[]{false,true})for(Pages.Page pg:concat(p.of(port),whole)){
            if(pg.type!=Pages.DASH||port&&pg.rows==null&&Pages.faced(pg.screen))continue;   // 퍼포먼스 · 기록 가로: whole, with their own faces beside it; 주행 · 성능 · 상태 (PhonePage) fill by their own layout: their gutter is checked on the shots
            if(Pages.cards(pg)||pg.screen==ClusterPicker.CAR3D)continue;   // 게이지 · 그래프: the phone's own card grid (PhoneCardsRenderTest); 내 차: its 3D view over the whole page
            for(float[] s:SHAPES)for(boolean hide:new boolean[]{false,true}){float w=port?s[0]:s[1],h=port?s[1]:s[0];if(!hide)h-=Pages.barDp(Math.min(w,h)/s[2])*s[2];float[] m=audit(pg,Pages.fit(pg,w,h),pg.screen,w,h,s[2]);n++;   // under the 상단바, and 상단바 숨기기
                String why=(m[0]>EDGE?"L ":"")+(m[1]>EDGE?"R ":"")+(m[2]>EDGE?"T ":"")+(m[3]>EDGE?"B ":"")+(m[4]>GAP?"gapX ":"")+(m[5]>GAP?"gapY ":"")+(m[6]<MIN_DP?"text ":"")+(m[8]>=Pages.SPARE_MIN_DP?"side ":"")+(m[9]>0&&m[9]<TILE_DP?"narrow ":"")+(m[10]>STRETCH?"wide ":"");   // an empty band a value tile fits in and none was put
                boolean known=!port&&pg.screen==ClusterPicker.TAXI&&w>h*2.2f&&why.trim().equals("gapX");   // ponytail: 택시 on 19.5:9 and up, the known limit (Pages.fit): reported, not failed
                if(!why.isEmpty()&&!known)bad++;
                if(all||!why.isEmpty())out.append(String.format(java.util.Locale.US,"| %s %d | %dx%d | %.1f | %.1f | %.1f | %.1f | %.1f | %.1f | %.1f | %.1f | %.0f | %.0f | %s |%n",
                    port?"세로":"가로",pg.screen,(int)w,(int)h,m[0],m[1],m[2],m[3],m[4],m[5],m[6],m[7],m[9],m[10],why.isEmpty()?"통과":(known?"알려진 한계 ":"실패 ")+why.trim()));}}
        if(out.length()>0)System.out.print("| 화면 | 해상도 | 왼 % | 오른 % | 위 % | 아래 % | 가로 틈 % | 세로 틈 % | 최소 글자 dp | 줄 빈 띠 % | 타일 dp | 늘림 % | 결과 |\n|---|---|---|---|---|---|---|---|---|---|---|---|---|\n"+out);
        check(bad==0,bad+" of "+n+" fail the fill audit (table above)");
        // round stays round (owner 12-15: 16:9 landscape dials came out 8 % wide): every screen and look, placed as Board.dash does,
        // 4:3 tablet, a big 화면 배율 (3.5 on 1080 wide) and 상단바 숨기기 (the whole height) too
        float[][] shapes=concat2(concat2(SHAPES,new float[]{1536,2048,2}),new float[]{1080,2400,3.5f});
        for(int s:Pages.dashScreens())for(boolean port:new boolean[]{false,true})for(int sub=0;sub<9;sub++)for(boolean hide:new boolean[]{false,true})for(float[] q:shapes){
            float w=port?q[0]:q[1],h=(port?q[1]:q[0])-(hide?0:Pages.barDp(Math.min(q[0],q[1])/q[2])*q[2]);
            Pages.Page pg=new Pages.Page();pg.type=Pages.DASH;pg.screen=s;pg.rows=Pages.rowsFor(s,port);if(Pages.cards(pg)||s==ClusterPicker.CAR3D)continue;
            List<float[]> ps=Pages.designed(pg,w,h,sub)?Pages.placeOwn(pg,w,h,sub):Pages.cut(Pages.fit(pg,w,h,sub),w,h,Pages.SPARE_MIN_DP*q[2],Pages.tileSize(Pages.tileLayout(s)));
            for(float[] o:ps)if(o[8]>0&&o[0]>=0)check(Math.abs((o[6]/o[2])/(o[7]/o[3])-1)*100<=STRETCH,(port?"세로 ":"가로 ")+s+" look "+sub+" "+(int)w+"x"+(int)h+(hide?" bar hidden":"")+": a piece scaled unevenly");}
        System.out.println("PASS SecondDisplayFillTest: "+n+" page x phone shapes edge to edge");
    }
}
