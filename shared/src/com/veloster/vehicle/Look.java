package com.veloster.vehicle;

/**
 * 디자인 토큰 한 곳: B 그랜드 투어러 (owner 12-19, 시안 D:/Utility/i30-layout-preview/2026-12-18/redesign out/B).
 * 테두리 없는 면, 둥근 모서리, 가는 숫자, 알약 켜기. 바탕·면·글자는 늘 같은 따뜻한 회색 단계, 테마는 강조색만 바꾼다.
 * 차(PitRenderer: 설정 · 목록 · 상단 바 · 전체 조망 칸)와 폰(Sheet: 설정)이 같이 쓴다. 계기 그림(아날로그 등)은 그대로.
 *
 * N 팔레트 글자색으로 그리는 코드는 그대로 두고 {@link #map(int)}가 그 색을 B 단계로 옮긴다(Theme.map과 같은 방식):
 * 바탕·면은 밝기로 면 단계에, 글자는 글자 단계에, 강조·강조 바탕은 지금 테마(모드 색 포함)의 강조색에. 경고·의미 색은 테마 그대로.
 * No Android imports: host-tested (LookTest).
 */
public final class Look {
    private Look() {}
    /** B on (default) or 지금 모습. T9 (test 전용): 설정 → 화면 옵션 → 디자인 시안 좌우로 바꿈, pit_vehicle_ui "design_b", 폰은 차 값을 따름. */
    public static volatile boolean b=true;
    public static final String KEY="design_b";
    /** T9 스위치를 보일지: test 전용(owner가 차에서 고른 뒤 끄거나 지움). */
    public static final boolean PICK=true;

    // 색 단계 (실제 값)
    public static final int BG=0xff0b0b0c,S1=0xff161618,S2=0xff202023,S3=0xff2b2b2f,LINE=0xff2c2c30,
        TEXT=0xfff3f1ec,TEXT2=0xffa8a59e,TEXT3=0xff6b6964;
    // 모서리 (px, 800×480 기준): 카드·목록 칸 14, 버튼 12, 창 20, 칩 = 알약(높이÷2)
    public static final float R_CARD=14,R_BTN=12,R_WIN=20;
    // 글자 단계 (px): 설명 12 · 이름 14 · 본문 18 · 값 44 · 큰 값 120
    public static final float CAPTION=12,LABEL=14,BODY=18,VALUE=44,HERO=120;
    // 선 굵기: 구분선 1 · 고른 것 3 · 게이지 4
    public static final float HAIR=1,SEL=3,GAUGE=4;

    /** The accent of the theme on show (모드 색 included). */
    public static int accent(){return Theme.current().map(0xffa4d9ef);}
    /** Accent bg: the accent at 22 % over S1 (a lit tab, a chosen tile's fill). */
    public static int accentBg(){return mix(S1,accent(),0.22f);}
    /** Text on the accent: black, or white when the accent is dark (와인, 레드). */
    public static int onAccent(){return Theme.contrast(0xff000000,accent())>=Theme.contrast(0xffffffff,accent())?0xff000000:0xffffffff;}

    /** An N palette colour as B: alpha from the input. */
    public static int map(int n){
        int a=n&0xff000000,rgb=n&0xffffff;
        if(rgb==0x04121a)return a|(onAccent()&0xffffff);   // PitRenderer.DARK_INK: text on a filled accent
        int role=Theme.role(rgb);
        if(role==Theme.R_ACCENT)return a|(accent()&0xffffff);
        if(role==Theme.R_ACCENT_DIM)return a|(accentBg()&0xffffff);
        if(role==Theme.R_HEADER||role==Theme.R_BG)return a|(BG&0xffffff);
        if(role==Theme.R_RED)return Theme.current().map(n);
        int r=(rgb>>16)&255,g=(rgb>>8)&255,bl=rgb&255,mx=Math.max(r,Math.max(g,bl)),mn=Math.min(r,Math.min(g,bl));
        if(role<0&&mx-mn>48)return Theme.current().map(n);   // a colour of its own (ok green, amber, the star): as the theme has it
        int l=(2*r+5*g+bl)/8;
        int v=l<=6?BG:l<=22?S1:l<=30?S2:l<=44?S3:l<=72?LINE:l<=118?TEXT3:l<=180?TEXT2:TEXT;
        if(l>44&&l<=72&&role!=Theme.R_LINE&&role!=Theme.R_TRACK)v=TEXT3;   // a dim ink (꺼진 글자 0x3a4246, 0x566068), not a line
        return a|(v&0xffffff);
    }
    static int mix(int a,int b,float t){int out=0xff000000;
        for(int sh=16;sh>=0;sh-=8){int x=(a>>sh)&255,y=(b>>sh)&255;out|=Math.round(x+(y-x)*t)<<sh;}return out;}
}
