package com.veloster.vehicle;

/**
 * Every dashboard screen behind the one screen tab in the header, and the list a long press on it opens: 6 x 5 tiles
 * over the body (6 x 6 since 내 차 and 네온 드라이브). The header gear opens it in edit mode, where the last tiles are trouble codes (DIAG), car paint (CAR, the 8-bit views), language (LANG),
 * theme (THEME) and 완료 (EDIT). Overview, Gauges, Graphs and F1 are VehicleDash flags; the screens after
 * F1 are PitRenderer pages (page(s)). Hidden screens are a bit mask (bit i = screen i), saved by VehicleDash. A short
 * tap on the tab steps to the next shown screen. No Android: host-tested.
 */
public final class ClusterPicker {
    /** Header tab label per screen (short: the tab is 160 px wide). */
    public static final String[] NAMES={"전체 조망","게이지","그래프","F1","퍼포먼스","레이스","기록","쇼",
        "클래식","레트로","랠리","택시","80년대","HUD","8비트","아케이드","G 원","야간","드래그","엔진","카세트","워프","서킷","람다","에코","RPM","아날로그","신스웨이브","내 차","네온 드라이브","정비","","레트로 8종"};
    /** Second line on each tile. */
    public static final String[] DESC={"모든 값 한눈에","고른 값 게이지","시간 그래프","F1 스타일 계기판","랩 타이머","변속 표시·음악","주행 기록","쇼 화면",
        "계단 회전 곡선","주황 LCD","흰 네모 숫자","택시 미터기","80년대 디지털","전투기 HUD","8비트 게임","8비트 추격 시점","마찰원","야간 미니멀","드래그 출발 트리",
        "비행기 엔진 계기판","카세트 데크","우주선 워프","GPS 랩 타이머","Λ RPM·속도계","연비·연료비","원형 RPM·다운시프트",
        "크롬 원형 바늘","사이버펑크 네온","3D 모델·램프·핸들 연동","도트 드라이브 화면","소모품 · 교환 주기","","80년대 · 눌러서 바꾸기"};
    public static final int OVERVIEW=0,GAUGES=1,GRAPHS=2,F1=3,CLASSIC=8,ARCADE=15,MANUAL=23,ECO=24,TACHO=25,ANALOG=26,NEON=27,MAINT=30,RETRO8=32,COUNT=NAMES.length,COLS=6,SLOTS=36;   // MANUAL: the Λ screen (LambdaCluster), 6MT and 7DCT
    /** Screens that are their own Android views over the dashboard (VehicleDash.syncOverlay), not PitRenderer pages. */
    public static final int CAR3D=28,NEON_DRIVE=29;   // 2026-11-27: 내 차 and 네온 드라이브 before WRC, so the stable release (without WRC) has the same numbers
    /** WRC's number on the test build. This build has no WRC: a test build's saved order, mask or screen may hold it, and
     *  it is dropped (validOrder, valid, has). The number stays free so both builds number every other screen the same. */
    static final int TEST_WRC=31;
    public static final float LEFT=17,TOP=60,TILE_W=121,TILE_H=62,GAP=8;
    private ClusterPicker(){}
    /** PitRenderer page of a screen after F1. */
    public static int page(int s){return s-F1;}
    public static float left(int i){return LEFT+(i%COLS)*(TILE_W+GAP);}
    public static float top(int i){return TOP+(i/COLS)*(TILE_H+GAP);}
    /** Tile slot under the point, or -1 (gaps and the header are no tile). */
    public static int hit(float x,float y){
        for(int i=0;i<SLOTS;i++){float l=left(i),t=top(i);if(x>=l&&x<=l+TILE_W&&y>=t&&y<=t+TILE_H)return i;}
        return -1;
    }
    /** Every screen's bit. The hidden mask is a long since 레트로 8종 (screen 32, the 33rd): an int held 32. VehicleDash keeps
     *  it as two int preferences (cluster_hidden: screens 0-31 as before, 31 always clear here, cluster_hidden_hi: 32 and up). */
    private static final long ALL=(COUNT>=64?-1L:(1L<<COUNT)-1)&~(1L<<TEST_WRC);   // no bit for a test build's WRC
    /** A saved mask, or 0 (all shown) when it is out of range or hides every screen. */
    public static long valid(long hidden){hidden&=~(1L<<TEST_WRC);return (hidden&~ALL)!=0||hidden==ALL?0:hidden;}
    /** The mask from its two saved halves, and the halves of a mask. */
    public static long mask(int lo,int hi){return (lo&0xffffffffL)|((long)hi<<32);}
    public static int maskLo(long hidden){return (int)hidden;}
    public static int maskHi(long hidden){return (int)(hidden>>>32);}
    /** Natural display order 0..COUNT-1 (screen numbers; the convenience calls below and host tests). */
    public static int[] naturalOrder(){int[] o=new int[LISTED];for(int i=0;i<LISTED;i++)o[i]=nth(i);return o;}
    /** Default display order (2026-11-27): related screens together — everyday, shift / RPM, track and timing, rally,
     *  retro and themes, then the games and the screens you go into (아케이드, 네온 드라이브, 내 차) last. */
    private static final int[] DEFAULT_ORDER={0,1,2,8,26,17,24,11,30, 25,23,5,3, 4,22,18,16,6, 10, 9,12,32,20,19,13,27,21,7, 14,15,29,28};
    /** Bump when DEFAULT_ORDER changes: a saved order from before is replaced by it once (VehicleDash). */
    public static final int ORDER_VERSION=4;   // the same as the test build's (3: screen numbers 28-30 changed there; 4: 정비 30, WRC 31, the saved order kept; 레트로 8종 32 needed no bump: validOrder puts a new screen after a saved order)
    /** A screen this build has (not a test build's WRC, not out of range). */
    public static boolean has(int s){return s>=0&&s<COUNT&&s!=TEST_WRC;}
    /** A v3 saved order in v4 numbers: WRC 30 -> 31 (test builds), and 정비 (30) right after 택시 (11), or last when 택시 is not in it. */
    public static int[] migrateOrder4(int[] saved){
        if(saved==null)return null;
        int[] o=new int[saved.length+1];int k=0;boolean put=false;
        for(int s:saved){o[k++]=renumber4(s);if(s==11&&!put){o[k++]=MAINT;put=true;}}
        if(!put)o[k++]=MAINT;
        return java.util.Arrays.copyOf(o,k);
    }
    /** A v3 screen number in v4 numbers (only a test build's WRC moved). */
    public static int renumber4(int s){return s==30?TEST_WRC:s;}
    public static long renumberMask4(long m){return (m&~(1L<<30))|((m&(1L<<30))!=0?1L<<TEST_WRC:0);}
    public static int[] defaultOrder(){return DEFAULT_ORDER.clone();}
    /** A saved order repaired to a permutation of 0..COUNT-1 (the default when it is missing or malformed). An order saved
     *  before screens were added keeps its arrangement, with the new screens after it. */
    public static int[] validOrder(int[] o){
        if(o!=null&&o.length<COUNT){   // the screens it lacks after it, in number order (an old order: the newer screens)
            boolean[] in=new boolean[COUNT];for(int s:o)if(s>=0&&s<COUNT)in[s]=true;
            int[] w=java.util.Arrays.copyOf(o,COUNT);int k=o.length;for(int i=0;i<COUNT&&k<COUNT;i++)if(!in[i]&&i!=TEST_WRC)w[k++]=i;o=java.util.Arrays.copyOf(w,k);}
        if(o!=null){int[] w=new int[o.length];int k=0;for(int s:o)if(s!=TEST_WRC)w[k++]=s;o=java.util.Arrays.copyOf(w,k);}   // a test build's WRC
        if(o==null||o.length!=LISTED)return defaultOrder();
        boolean[] seen=new boolean[COUNT];
        for(int s:o){if(!has(s)||seen[s])return defaultOrder();seen[s]=true;}
        return o;
    }
    /** How many screens an order lists: every number below COUNT but a test build's WRC. */
    public static final int LISTED=COUNT-(TEST_WRC<COUNT?1:0);
    /** The order as saved: a test build's WRC at the end, so a test build reads it as a whole order and keeps the
     *  arrangement (a short one it fills by position). */
    /** The i-th screen this build has in number order (the 화면 choices of a drive mode), or -1 past the last. */
    public static int nth(int i){return i<0||i>=LISTED?-1:i<TEST_WRC?i:i+1;}
    public static int[] saved(int[] order){int[] o=java.util.Arrays.copyOf(order,order.length+1);o[order.length]=TEST_WRC;return o;}
    private static int pos(int[] order,int screen){for(int i=0;i<order.length;i++)if(order[i]==screen)return i;return 0;}
    /** Swap the screen at display position i with its neighbour i+d (d = ±1); unchanged at the ends. */
    public static int[] reorder(int[] order,int i,int d){
        order=validOrder(order);int j=i+d;
        if(i<0||i>=order.length||j<0||j>=order.length)return order;
        int t=order[i];order[i]=order[j];order[j]=t;return order;
    }
    /** The screen at display position from taken out and put back at position to (a dragged row); out of range keeps the order. */
    public static int[] move(int[] order,int from,int to){
        order=validOrder(order);if(from<0||from>=order.length||to<0||to>=order.length||from==to)return order;
        int t=order[from];
        if(from<to)System.arraycopy(order,from+1,order,from,to-from);else System.arraycopy(order,to,order,to+1,from-to);
        order[to]=t;return order;
    }
    /** The shown screen after cur in display order, wrapping; cur itself when it is the only one. */
    public static int next(int[] order,int cur,long hidden){
        order=validOrder(order);int at=pos(order,cur);
        for(int k=1;k<=order.length;k++){int s=order[(at+k)%order.length];if((hidden&(1L<<s))==0)return s;}
        return cur;
    }
    /** The shown screen before cur in display order, wrapping; cur itself when it is the only one. */
    public static int prev(int[] order,int cur,long hidden){
        order=validOrder(order);int at=pos(order,cur);
        for(int k=1;k<=order.length;k++){int s=order[((at-k)%order.length+order.length)%order.length];if((hidden&(1L<<s))==0)return s;}
        return cur;
    }
    // Natural-order convenience for callers that keep the default order (drive-mode logic, host tests).
    public static int next(int cur,long hidden){return next(naturalOrder(),cur,hidden);}
    public static int prev(int cur,long hidden){return prev(naturalOrder(),cur,hidden);}
    public static int[] slots(long hidden,boolean editing){return slots(naturalOrder(),hidden,editing);}
    public static int shown(int s,long hidden){return shown(naturalOrder(),s,hidden);}
    /** Drive modes with a screen of their own, in settings order (CLU13 codes), and their default screens (-1 = 원래 화면). */
    public static final int[] MODES={1,3,0},MODE_DEFAULT={F1,-1,-1};
    public static final String[] MODE_NAMES={"SPORT","ECO","NORMAL"};
    /** Slot of a CLU13 mode code in MODES, or -1. */
    public static int modeSlot(int mode){for(int i=0;i<MODES.length;i++)if(MODES[i]==mode)return i;return -1;}
    /** A saved mode screen: a screen index, or -1 (원래 화면) when out of range. */
    public static int validTarget(int s){return has(s)?s:-1;}
    /**
     * Mode screen option: a change of drive mode opens that mode's screen (targets[modeSlot], when shown); a mode set to
     * 원래 화면 (-1) brings back the screen from before the first jump, unless the driver moved off the mode screen
     * meanwhile. state = {screen, back (-1 none)}; mode codes are CLU13's (0 NORMAL, 1 SPORT, 3 ECO, -1 unknown).
     * Only a change between two known modes moves anything.
     */
    public static int[] onMode(int prev,int mode,int screen,int back,long hidden,int[] targets){
        if(prev<0||mode<0||prev==mode)return new int[]{screen,back};
        int from=target(prev,hidden,targets),to=target(mode,hidden,targets);
        if(back>=0&&from>=0&&screen!=from)back=-1;   // driver left the screen a jump opened: keep their choice
        if(to>=0)return new int[]{to,back>=0?back:screen};
        if(back>=0)return new int[]{shown(back,hidden),-1};
        return new int[]{screen,back};
    }
    /** The mode's screen, or -1 for 원래 화면, an unknown mode or a hidden screen. */
    private static int target(int mode,long hidden,int[] targets){
        int k=modeSlot(mode),s=k<0?-1:validTarget(targets[k]);
        return s>=0&&(hidden&(1L<<s))==0?s:-1;
    }
    /** s when shown, else the next shown screen in display order. */
    public static int shown(int[] order,int s,long hidden){return (hidden&(1L<<s))==0?s:next(order,s,hidden);}
    /** Flip screen s; the last shown screen stays shown. */
    public static long toggle(long hidden,int s){long h=hidden^(1L<<s);return h==ALL?hidden:h;}
    /** Screens in display order: the shown ones, or all of them while editing. */
    public static int[] slots(int[] order,long hidden,boolean editing){
        order=validOrder(order);
        int n=0;for(int s:order)if(editing||(hidden&(1L<<s))==0)n++;
        int[] out=new int[n];n=0;
        for(int s:order)if(editing||(hidden&(1L<<s))==0)out[n++]=s;
        return out;
    }
}
