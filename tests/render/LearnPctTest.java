package com.veloster.vehicle;

/** 학습 % 표시: the curve screens say "학습 N %" (the RPM bars "토크 농담 학습 N %", 토크 농담 on only) under 100 % learned, nothing at 100 %. */
public final class LearnPctTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args){
        com.veloster.i18n.UiText.configure("ko","ko");
        PowerCurve pc=PowerCurve.shared();float red=6500;boolean on0=PowerBand.onBars;pc.reset();
        PowerBand.onBars=true;
        check("학습 0 %".equals(PowerBand.learning(red))&&"토크 농담 학습 0 %".equals(PowerBand.barsNote(red)),"nothing learned: 0 % ("+PowerBand.learning(red)+")");
        for(int n=0;n<PowerCurve.CONF_N;n++)for(int r=2050;r<3000;r+=100)pc.learn(r,250,100,95,85);   // 2000..3000 of 2000..6000 = 25 %
        check("학습 25 %".equals(PowerBand.learning(red))&&PowerBand.barsNote(red).endsWith(" 25 %"),"part learned: 25 % ("+PowerBand.learning(red)+")");
        PowerBand.onBars=false;check(PowerBand.barsNote(red)==null&&PowerBand.learning(red)!=null,"토크 농담 off: no bar line, the curve screens still say it");
        PowerBand.onBars=true;
        for(int n=0;n<PowerCurve.CONF_N;n++)for(int r=2050;r<6000;r+=100)pc.learn(r,250,100,95,85);
        check(pc.shade(red).pct==100&&PowerBand.learning(red)==null&&PowerBand.barsNote(red)==null,"100 %: the line is gone");
        pc.reset();PowerBand.onBars=on0;
        System.out.println("LearnPctTest ok");
    }
}
