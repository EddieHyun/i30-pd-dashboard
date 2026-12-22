import com.veloster.vehicle.CarEngine;
import com.veloster.vehicle.ClusterPicker;
import com.veloster.vehicle.DpfChime;
import com.veloster.vehicle.SettingsLayout;
import com.veloster.vehicle.Telemetry;
import com.veloster.vehicle.VehicleProfile;

/** DPF 재생 알림 (DpfChime): one ring at the start, one at the end, none for flickers, gaps or an engine switched off. Made-up values. */
public final class DpfChimeTest {
    private static int checks;
    private static void check(boolean ok,String what){checks++;if(!ok)throw new AssertionError(what);}
    static final float NA=Float.NaN;
    /** A car: seconds of a state every 81 ms (hscan), or every `step`; the rings collected as S and E. */
    static final class Car {
        final DpfChime c=new DpfChime();long t=1000000;final StringBuilder rang=new StringBuilder();long step=81,seen;
        Car run(double seconds,float regen,float rpm){
            long end=t+(long)(seconds*1000);while(t<end){t+=step;if(!Float.isNaN(regen))seen=t;feed(regen,seen,rpm);}return this;}
        /** The value stays in Telemetry but no new one comes (its sample time stands still). */
        Car stuck(double seconds,float regen,float rpm){long end=t+(long)(seconds*1000);while(t<end){t+=step;feed(regen,seen,rpm);}return this;}
        void feed(float regen,long at,float rpm){c.feed(regen,at,rpm,NA,t,t);
            int k=c.due();if(k!=0){rang.append(k==DpfChime.START?'S':'E');c.rang(t);}}
        void is(String want,String what){check(rang.toString().equals(want),what+": rang \""+rang+"\", want \""+want+"\"");}
    }
    public static void main(String[] a){
        check(!DpfChime.on,"off by default");
        DpfChime.on=true;
        new Car().run(60,0,800).run(4,1,1500).is("","4 s on: not yet");
        new Car().run(60,0,800).run(600,1,1500).is("S","a start rings once");
        new Car().run(60,0,800).run(600,1,1500).run(29,0,1500).is("S","29 s off: not yet");
        new Car().run(60,0,800).run(600,1,1500).run(600,0,1500).is("SE","the end rings once");
        new Car().run(60,0,800).run(600,1,1500).run(60,0,1500).run(600,1,1500).run(60,0,1500).is("SESE","the next regeneration rings again");
        {Car c=new Car().run(60,0,800);for(int i=0;i<50;i++)c.run(2,1,1500).run(2,0,1500);c.is("","a flickering value: silent");}
        new Car().run(60,0,800).run(600,1,1500).run(12.2,0,830).run(300,1,1500).is("S","the 12.2 s idle pause of 2026-11-05: neither an end nor a second start");
        {Car c=new Car().run(60,0,800).run(600,1,1500);for(int i=0;i<50;i++)c.run(2,0,1500).run(2,1,1500);c.is("S","flickers in a regeneration: nothing more");}
        // no value: the state stays
        new Car().run(60,0,800).run(300,1,1500).run(120,NA,1500).run(300,1,1500).is("S","no value (3) for 2 min, the same state: silent");
        new Car().run(300,NA,1500).is("","never a value (a petrol)");
        new Car().run(60,0,800).run(1,1,1500).stuck(50,1,1500).is("","one old value kept for 50 s is not a held one");
        new Car().run(60,0,800).run(300,1,1500).run(1,0,1500).stuck(58,0,1500).run(300,1,1500).is("S","an old 0 kept for a minute is no end");
        // the link gone (every value) and back
        new Car().run(60,0,800).run(300,1,1500).run(90,NA,NA).run(300,1,1500).is("S","cut 90 s, still regenerating: silent");
        new Car().run(60,0,800).run(300,1,1500).run(90,NA,NA).run(300,0,1500).is("S","cut 90 s, off afterwards: the end was not watched, silent");
        new Car().run(60,0,800).run(300,1,1500).run(90,NA,NA).run(300,1,1500).run(60,0,1500).is("SE","cut, still on, then a watched end");
        new Car().run(60,0,800).run(300,0,1500).run(90,NA,NA).run(300,0,1500).is("","cut without a regeneration: silent");
        // the engine switched off
        new Car().run(60,0,800).run(300,1,1500).run(120,0,0).is("S","switched off in a regeneration: no end");
        new Car().run(60,0,800).run(300,1,1500).run(3,0,0).run(300,0,800).is("S","switched off and on again within seconds: still no end");
        new Car().run(60,0,800).run(300,1,1500).run(10,0,800).run(60,0,0).is("S","off 10 s after the bit fell: no end");
        new Car().run(60,0,800).run(300,1,1500).run(20,NA,NA).run(200,0,0).run(300,0,800).is("S","the next start without a regeneration: silent");
        new Car().run(60,0,800).run(300,1,1500).run(600,NA,NA).run(300,1,800).is("SS","a new start that goes on regenerating is told again");
        new Car().run(60,1,0).is("","the lamp lit with the engine off (a bulb check): silent");
        // the app starts
        new Car().run(300,1,1500).is("S","up in the middle of a regeneration: told");
        new Car().run(300,0,1500).is("","up without one: silent");
        // OBD alone: a reply every 2 s, judged on the same ticks
        {Car c=new Car();c.step=2000;c.run(60,0,800).run(300,1,1500).run(60,0,1500).is("SE","OBD replies every 2 s");}
        // switched off / on
        DpfChime.on=false;{Car c=new Car().run(60,0,800).run(300,1,1500);DpfChime.on=true;c.run(60,1,1500).is("","switched on in a regeneration: its sample rang, not the start again");c.run(60,0,1500).is("E","its end rings");}
        {DpfChime c=new DpfChime();for(long t=0;t<20000;t+=81)c.feed(1,t+1,1500,NA,t,t);check(c.due()==DpfChime.START&&c.due()==DpfChime.START,"not played yet (another sound on): still due");c.rang(20000);check(c.due()==0&&c.status().contains("rang start")&&c.status().contains(">1"),"played: done, noted"+c.status());}
        check(new DpfChime().status().length()==0,"nothing in the log without a value");
        car();row();
        System.out.println("PASS: DpfChimeTest ("+checks+")");
    }
    /** Through the car's frames and CarEngine: a diesel is told, the two sources never alternate, a petrol with the same bit is not. */
    private static void car(){
        Telemetry m=new Telemetry();long t=5000000;int starts=0,ends=0;
        for(int i=0;i<4000;i++){t+=81;boolean on=i>300&&i<2500;frames(m,t,on?1:0,0);
            if(i%25==0)m.obd(0x8b,new byte[]{1,(byte)(on?0:1),0,0,0,0,0},t);   // OBD says the opposite all along
            CarEngine.step(m,t,0,0,ClusterPicker.OVERVIEW,new int[]{-1,-1,-1});int k=CarEngine.dpf.due();if(k==DpfChime.START)starts++;if(k==DpfChime.END)ends++;if(k!=0)CarEngine.dpf.rang(t);}
        check(m.profile().fuel==VehicleProfile.Fuel.DIESEL,"a diesel");
        check(starts==1&&ends==1,"two sources that differ: one start, one end ("+starts+", "+ends+")");
        Telemetry p=new Telemetry();t+=600000;
        for(int i=0;i<1000;i++){t+=81;frames(p,t,1,90);CarEngine.step(p,t,0,0,ClusterPicker.OVERVIEW,new int[]{-1,-1,-1});check(CarEngine.dpf.due()==0,"a petrol: never");}
        check(p.profile().fuel==VehicleProfile.Fuel.PETROL&&!p.sample(Telemetry.DPF_REGEN,t).seen,"a petrol: no regeneration value");
    }
    private static void frames(Telemetry m,long t,int lamp,int spark){
        m.hscanPd(0xc7,0x08,new byte[]{5,0x18,(byte)0xf0,0x0c,0x18,0x0f,0,0},t);   // 828 rpm
        m.hscanPd(0xc7,0x0c,new byte[]{0,0,0,0,0,0,(byte)spark,0},t);
        m.hscanPd(0xc7,0x0e,new byte[]{0,0x34,0x34,(byte)0xdb,0x15,(byte)lamp,0x0c,0x6e},t);
    }
    /** 설정 → 알림음: the row under the chime on a diesel, not there on a petrol; every other row as it was. */
    private static void row(){
        int F=SettingsLayout.FX,n=SettingsLayout.FX_VOL+1;
        check(SettingsLayout.count(F)==n,"petrol: no DPF row");
        for(int p=0;p<n;p++)check(SettingsLayout.row(F,p)==p,"petrol: place "+p);
        SettingsLayout.diesel=true;
        try{check(SettingsLayout.count(F)==n+1&&SettingsLayout.row(F,SettingsLayout.FX_CHIME_SOUND+1)==SettingsLayout.FX_DPF,"diesel: under 차임 소리");
            java.util.TreeSet<Integer> s=new java.util.TreeSet<Integer>();for(int p=0;p<=n;p++)s.add(SettingsLayout.row(F,p));
            check(s.size()==n+1&&s.last()==SettingsLayout.FX_DPF&&SettingsLayout.row(F,n)==SettingsLayout.FX_VOL,"each row once, the volume last");}
        finally{SettingsLayout.diesel=false;}
    }
}
