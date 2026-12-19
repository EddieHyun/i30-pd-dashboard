package com.veloster.vehicle;

/**
 * 디자인 토큰 한 곳: B 그랜드 투어러 (owner 12-19, 시안 D:/Utility/i30-layout-preview/2026-12-18/redesign out/B).
 * 테두리 없는 면, 둥근 모서리, 가는 숫자, 알약 켜기. 바탕·면·글자는 늘 같은 따뜻한 회색 단계, 테마는 강조색만 바꾼다.
 * 차(PitRenderer: 설정 · 목록 · 상단 바 · 전체 조망 칸)와 폰(Sheet: 설정)이 같이 쓴다. 화면 칸과 계기 그림도 B(owner 12-19):
 * 렌더러의 T()·ClusterKit.b·ThemeShapes.face/num. 레트로 · 랠리 · 신스웨이브만 제 모양.
 * 정보 화면(레이스 · 게이지 · 부스트 · RPM 등 칸)은 모양만 B, 색은 B 전 그대로({@link #info(int)}, owner 12-19 "이전이 더 좋아").
 *
 * N 팔레트 글자색으로 그리는 코드는 그대로 두고 {@link #map(int)}가 그 색을 B 단계로 옮긴다(Theme.map과 같은 방식):
 * 바탕·면은 밝기로 면 단계에, 글자는 글자 단계에, 강조·강조 바탕은 지금 테마(모드 색 포함)의 강조색에. 경고·의미 색은 테마 그대로.
 * No Android imports: host-tested (LookTest).
 */
public final class Look {
    private Look() {}
    // 색 단계 (실제 값): 낮. 밤에는 sync가 아래 칸들을 밤 값으로 바꾼다(바탕 BG는 그대로)
    private static final int D_S1=0xff161618,D_S2=0xff202023,D_S3=0xff2b2b2f,D_LINE=0xff2c2c30,D_TEXT=0xfff3f1ec,D_TEXT2=0xffa8a59e,D_TEXT3=0xff6b6964;
    public static final int BG=0xff0b0b0c;
    public static int S1=D_S1,S2=D_S2,S3=D_S3,LINE=D_LINE,TEXT=D_TEXT,TEXT2=D_TEXT2,TEXT3=D_TEXT3;
    /** 밤 (시안 B 견본판 "밤 → 글자 흰색을 글자 2로, 면 밝기 한 단계 내림", Redesign.nightOf): 글자 25 %·면 30 % 바탕 쪽, 강조 75 %.
     *  On while the car is in its night (DayNight.HOLD) or the 야간 theme is on show. */
    public static boolean night;
    /** Before a frame (PitRenderer.draw, FloatPanel.colours, the phone's sheets): the tokens for B and carNight. UI thread. */
    public static void sync(boolean carNight){
        boolean on=carNight||"night".equals(Theme.current().id);if(on==night)return;night=on;
        S1=on?mix(D_S1,BG,.3f):D_S1;S2=on?mix(D_S2,BG,.3f):D_S2;S3=on?mix(D_S3,BG,.3f):D_S3;LINE=on?mix(D_LINE,BG,.3f):D_LINE;
        TEXT=on?mix(D_TEXT,BG,.25f):D_TEXT;TEXT2=on?mix(D_TEXT2,BG,.3f):D_TEXT2;TEXT3=on?mix(D_TEXT3,BG,.3f):D_TEXT3;
    }
    /** What a kept bitmap drawn in B depends on (낮 · 밤): for its key. */
    public static int key(){return night?3:2;}
    // 모서리 (px, 800×480 기준): 카드·목록 칸 14, 버튼 12, 창 20, 칩 = 알약(높이÷2)
    public static final float R_CARD=14,R_BTN=12,R_WIN=20;
    // 글자 단계 (px): 설명 12 · 이름 14 · 본문 18 · 값 44 · 큰 값 120
    public static final float CAPTION=12,LABEL=14,BODY=18,VALUE=44,HERO=120;
    // 선 굵기: 구분선 1 · 고른 것 3 · 게이지 4
    public static final float HAIR=1,SEL=3,GAUGE=4;

    /** The accent of the theme on show (모드 색 included). */
    public static int accent(){int a=Theme.current().map(0xffa4d9ef);return night?mix(a,BG,.25f):a;}
    /** Accent bg: the accent at 22 % over S1 (a lit tab, a chosen tile's fill). */
    public static int accentBg(){return mix(S1,accent(),0.22f);}
    /** Text on the accent: black, or white when the accent is dark (와인, 레드). */
    public static int onAccent(){return Theme.contrast(0xff000000,accent())>=Theme.contrast(0xffffffff,accent())?0xff000000:0xffffffff;}

    /** 정보 화면용 색: B 전 그대로(테마의 N 팔레트). 흰 숫자·하늘색 기어 칸·짙은 칸 면의 대비 (owner 12-19, item 356). */
    public static int info(int n){return Theme.current().map(n);}
    /** An N palette colour as B: alpha from the input. */
    public static int map(int n){
        int a=n&0xff000000,rgb=n&0xffffff;
        if(rgb==0x04121a)return a|(onAccent()&0xffffff);   // PitRenderer.DARK_INK: text on a filled accent
        if(token(rgb))return n;   // already a B step (a screen that names Look.S2 itself)
        int role=Theme.role(rgb);
        if(role==Theme.R_ACCENT)return a|(accent()&0xffffff);
        if(role==Theme.R_ACCENT_DIM)return a|(accentBg()&0xffffff);
        if(role==Theme.R_HEADER||role==Theme.R_BG)return a|(BG&0xffffff);
        if(role==Theme.R_RED)return Theme.current().map(n);
        int r=(rgb>>16)&255,g=(rgb>>8)&255,bl=rgb&255,mx=Math.max(r,Math.max(g,bl)),mn=Math.min(r,Math.min(g,bl));
        if(role<0&&mx-mn>48)return Theme.current().map(n);   // a colour of its own (ok green, amber, the star): as the theme has it
        return step(n,role);
    }
    /** Any colour to the grey step of its brightness, hue dropped (a screen's own navy faces, 드래그). */
    public static int grey(int n){return step(n,Theme.role(n&0xffffff));}
    private static int step(int n,int role){
        int rgb=n&0xffffff,r=(rgb>>16)&255,g=(rgb>>8)&255,bl=rgb&255,l=(2*r+5*g+bl)/8;
        int v=l<=6?BG:l<=22?S1:l<=30?S2:l<=44?S3:l<=72?LINE:l<=118?TEXT3:l<=180?TEXT2:TEXT;
        if(l>44&&l<=72&&role!=Theme.R_LINE&&role!=Theme.R_TRACK)v=TEXT3;   // a dim ink (꺼진 글자 0x3a4246, 0x566068), not a line
        return (n&0xff000000)|(v&0xffffff);
    }
    /** A colour map() moves to a grey step (a face, a line, a text ink, or an N role), not one of its own (a lamp, an LCD hue):
     *  a fixed-palette screen in B takes these from map() and keeps its own hues. */
    private static boolean token(int rgb){
        return rgb==(BG&0xffffff)||rgb==(S1&0xffffff)||rgb==(S2&0xffffff)||rgb==(S3&0xffffff)||rgb==(LINE&0xffffff)||rgb==(TEXT&0xffffff)||rgb==(TEXT2&0xffffff)||rgb==(TEXT3&0xffffff);
    }
    public static boolean neutral(int n){
        int rgb=n&0xffffff;if(rgb==0x04121a||Theme.role(rgb)>=0)return true;
        int r=(rgb>>16)&255,g=(rgb>>8)&255,bl=rgb&255,mx=Math.max(r,Math.max(g,bl)),d=mx-Math.min(r,Math.min(g,bl));
        return d<=24||d<=48&&(d*2<=mx||bl==mx);   // N's faces were navy (grey); a dark ink with its own hue (an unlit amber or red segment) is not
    }
    static int mix(int a,int b,float t){int out=0xff000000;
        for(int sh=16;sh>=0;sh-=8){int x=(a>>sh)&255,y=(b>>sh)&255;out|=Math.round(x+(y-x)*t)<<sh;}return out;}
}
