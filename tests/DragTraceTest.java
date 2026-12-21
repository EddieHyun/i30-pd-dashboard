package com.veloster.vehicle;

/** from upstream d937f2e4 tests/DragTraceTest; 7DCT 7th and the 6MT clutch release added. */
public final class DragTraceTest {
    private static Telemetry.Sample gear(int value,long age){
        return new Telemetry.Sample(value,value>=0&&value<=7,false,true,false,age);
    }

    public static void main(String[] args){
        DragTrace trace=new DragTrace();
        trace.reset();
        for(int ms=0;ms<=12000;ms+=10)
            trace.record(ms,ms/70f,3000,gear(ms<3160?1:ms<5900?2:3,0),null);
        assert trace.size==241&&trace.time[240]==12000&&trace.top>=171;
        assert trace.changes==2&&trace.changeTime[0]==3160&&trace.changeTime[1]==5900;
        assert trace.detail[0].equals("1→2  3.16 s");
        trace.record(12001,200,5250,gear(4,0),null);
        assert trace.changes==2&&trace.time[240]==12000;

        trace.reset();
        assert trace.size==0&&trace.changes==0&&trace.top==140;
        trace.record(0,1,2500,gear(1,80),null);
        trace.record(300,20,5000,gear(1,0),null);
        trace.record(500,27,Float.NaN,gear(0,0),null);
        trace.record(670,29,4000,gear(2,40),null);
        assert Float.isNaN(trace.rpm[2])&&trace.speed[2]==27;
        assert trace.changes==1&&trace.changeTime[0]==630;
        trace.record(700,30,3800,gear(2,0),null);
        trace.record(1200,44,4200,gear(3,550),null);
        assert trace.changes==1;
        trace.record(3000,75,4600,gear(4,0),null);
        assert trace.changes==1; // Cannot time any intervening shifts through a long gap.
        trace.record(3240,70,5300,gear(3,30),null);
        assert trace.changes==2&&trace.detail[1].equals("4→3  3.21 s");

        trace.reset();
        trace.record(0,4,2500,gear(2,0),null);
        assert trace.changes==0;
        // 7DCT: a 6 → 7 upshift is timed (gears 1..7)
        trace.reset();
        trace.record(0,150,6000,gear(6,0),null);
        trace.record(400,155,5200,gear(7,0),null);
        assert trace.changes==1&&trace.change[0].equals("6→7")&&trace.changeTime[0]==400;
        // 6MT: the calculated gear settles 300+ ms after the clutch comes up; the change is timed at the release
        Telemetry.Sample up=new Telemetry.Sample(0,true,false,true,false,0),down=new Telemetry.Sample(1,true,false,true,false,0);
        trace.reset();
        trace.record(0,30,6200,gear(1,0),up);
        trace.record(2000,58,6500,gear(1,0),down);
        trace.record(2400,57,4100,gear(1,0),up);
        trace.record(2800,58,4200,gear(2,0),up);
        assert trace.changes==1&&trace.changeTime[0]==2400&&trace.detail[0].equals("1→2  2.40 s"):trace.changes+" "+trace.changeTime[0];
        // no clutch release before it (a gear the ratio corrected): its own time
        trace.record(3000,60,4300,gear(3,0),up);
        assert trace.changes==2&&trace.changeTime[1]==3000;
        // no gear signal: nothing shown
        trace.reset();
        Telemetry.Sample none=new Telemetry.Sample(0,false,false,false,false,0);
        for(int ms=0;ms<=3000;ms+=100)trace.record(ms,ms/50f,4000,none,null);
        assert trace.changes==0&&trace.size==31;
        // the shifts of the run with the RPM before and after (upstream 85e7f167)
        trace.reset();
        trace.record(0,0,1980,0,gear(1,0),null);
        trace.record(1200,42,6350,30,gear(1,0),null);
        trace.record(1450,44,5200,20,gear(0,0),null);
        trace.record(1560,45,4600,60,gear(2,40),null);
        trace.record(1600,46,4200,10,gear(2,0),null);
        assert trace.launchRpm==1980&&trace.peakRpm==6350&&trace.topSpeed==46&&trace.shiftCount==1;
        assert trace.shifts[0]==1&&trace.shifts[1]==2&&trace.shifts[2]==1520&&trace.shifts[3]==45&&trace.shifts[4]==6350&&trace.shifts[5]==4200;
        trace.reset();
        trace.record(0,0,Float.NaN,0,gear(1,0),null);
        trace.record(1100,20,Float.NaN,0,gear(2,0),null);
        assert trace.launchRpm==-1&&trace.shiftCount==1&&trace.shifts[4]==-1&&trace.shifts[5]==-1;
        // after 12 s: off the graph, still a shift of the run
        trace.reset();
        trace.record(11900,150,6000,0,gear(4,0),null);
        trace.record(13000,160,5000,0,gear(5,0),null);
        assert trace.changes==0&&trace.shiftCount==1&&trace.shifts[2]==13000&&trace.size==1;
        // slowing down at the end: downshifts are not shifts of the run
        trace.record(15000,120,3000,0,gear(4,0),null);
        trace.record(16000,80,3000,0,gear(3,0),null);
        assert trace.shiftCount==1;
        System.out.println("PASS: drag speed, RPM, gear packet timestamps, neutral, gaps, reset and 12 s at 100 Hz");
    }
}
