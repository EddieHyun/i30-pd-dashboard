package com.veloster.vehicle;

/** Telemetry.Peak: the MAX line of the power / torque cards. Only a value held 0.3 s counts, a hole restarts the hold,
 *  10 min without a reading is a new drive, reset() clears, and the text is built once per change (same object after). */
public final class PowerPeakTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args){
        Telemetry.Peak p=new Telemetry.Peak(Telemetry.POWER);
        check(p.text(true,true)==null,"no peak before a held value");
        long t=1000;
        for(int i=0;i<=6;i++)p.feed(150,4000,t+=50);   // 150 PS for 350 ms
        check(p.value==150&&p.rpm==4000,"150 held 0.3 s counts: "+p.value);
        p.feed(400,5000,t+=50);p.feed(160,5100,t+=50);   // a one-frame spike
        for(int i=0;i<8;i++)p.feed(160,5100,t+=50);
        check(p.value==160&&p.rpm==5100,"the spike is left out, the 160 plateau counts: "+p.value);
        String a=p.text(true,true);
        check("MAX 160 PS @5100".equals(a),a);
        check(p.text(true,true)==a,"unchanged peak: the same string, nothing built");
        check("MAX 160 @5100".equals(p.text(false,true))&&"MAX 160".equals(p.text(false,false)),"short forms");
        p.feed(200,6000,t+=50);p.feed(Float.NaN,0,t+=50);p.feed(200,6000,t+=50);p.feed(200,6000,t+=200);
        check(p.value==160,"a hole restarts the hold: "+p.value);
        p.feed(200,6000,t+=150);check(p.value==200,"held again: "+p.value);
        p.feed(100,3000,t+=Telemetry.Peak.IDLE_MS+1);check(Float.isNaN(p.value),"engine off 10 min: a new drive");
        for(int i=0;i<7;i++)p.feed(120,3000,t+=50);check(p.value==120,"new drive's peak");
        p.reset();check(Float.isNaN(p.value)&&p.text(true,true)==null,"reset clears");
        Telemetry.Peak q=new Telemetry.Peak(Telemetry.TORQUE);
        for(int i=0;i<7;i++)q.feed(288.3f,4555,t+=50);
        check("MAX 288 N·m @4560".equals(q.text(true,true)),q.text(true,true));   // the rpm in RpmText steps (default 10)
        RpmText.set(1);check("MAX 288 N·m @4555".equals(q.text(true,true)),"follows the rpm step: "+q.text(true,true));
        Telemetry.setTorqueUnit(1);
        check("MAX 29.4 kgf·m @4555".equals(q.text(true,true)),"follows the torque unit: "+q.text(true,true));
        Telemetry.setTorqueUnit(0);RpmText.set(RpmText.DEFAULT);
        check(Telemetry.peak(Telemetry.POWER)==Telemetry.POWER_PEAK&&Telemetry.peak(Telemetry.TORQUE)==Telemetry.TORQUE_PEAK&&Telemetry.peak(0)==null,"peak(sig)");
        System.out.println("PASS power / torque peak checks");
    }
}
