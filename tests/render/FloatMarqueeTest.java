package com.veloster.vehicle;

/** 음악 띠 scroll (owner 12-18 "랙"): on a 60 Hz vsync grid with jitter, the line stands still for the pause, then moves one whole
 *  pixel on every second vsync and never 0 / 2 in a row; due asks for exactly those frames; a new line starts from the pause. */
public final class FloatMarqueeTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] a){
        FloatPanel.displayHz(60);FloatMusic.marquee=true;java.util.Random r=new java.util.Random(7);
        double v=16.6667,t0=123456.789;String line="아이유 - 아주 긴 제목이라서 옆으로 흘러가야 하는 노래";float span=300;
        FloatMusic.frameMs=t0;check(FloatMusic.offset(line,span,1,0)==0,"starts at 0");
        int last=0,moves=0,due=0,pauseN=0;
        for(int n=1;n<400;n++){double t=t0+n*v+(r.nextDouble()-.5)*1.5;   // ±0.75 ms jitter
            boolean d=FloatMusic.due(t);FloatMusic.frameMs=t;int off=FloatMusic.offset(line,span,1,0);
            check(d==(off!=last),"due at vsync "+n+" "+d+" "+last+"->"+off);
            if(off==0&&last==0){pauseN++;continue;}
            if(off<last){check(off==0,"round ends at 0, vsync "+n);last=off;continue;}
            check(off-last<=1,"one px a step, vsync "+n+": "+last+"->"+off);
            if(off!=last){moves++;check(n%2==0,"a step on every second vsync, not "+n);}
            last=off;}
        check(pauseN>=88&&pauseN<=92,"1.5 s pause: "+pauseN);
        check(moves>150,"moves "+moves);
        FloatMusic.frameMs=t0+500*v;check(FloatMusic.offset("다른 곡",span,1,0)==0,"a new line from the pause");
        FloatMusic.frameMs=t0+520*v;check(FloatMusic.offset("다른 곡",span,1.5f,0)==0,"still in its pause");
        FloatMusic.frameMs=t0+(500+90+20)*v;check(FloatMusic.offset("다른 곡",span,1.5f,0)==20,"size 1.5: two px a step");
        FloatMusic.frameMs=0;FloatMusic.marquee=false;
        System.out.println("FloatMarqueeTest PASS");
    }
}
