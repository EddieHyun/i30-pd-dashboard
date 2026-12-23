package com.veloster.vehicle;

/** 2026-12-10: the state line the outlet client builds in place (CarOutlet.Line) is byte for byte the old
 *  (json(s)+"\n").getBytes("UTF-8"), over states with negative, tiny, huge, NaN, infinite and not-valid values, both units. */
public final class OutletLineTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args)throws Exception{
        java.util.Random r=new java.util.Random(1210);CarOutlet.Line line=new CarOutlet.Line();
        float[] odd={0f,-0f,Float.NaN,Float.POSITIVE_INFINITY,Float.NEGATIVE_INFINITY,1e-5f,-1e-7f,3.4e38f,1e7f,-123456.78f,0.1f,88.5f};
        long t=1000;int states=0;
        for(int round=0;round<400;round++){
            Telemetry m=new Telemetry();Telemetry.speedScale=round%3==0?1.03f:1;Telemetry.setTorqueUnit(round%2);
            for(int i=0;i<Telemetry.LABELS.length;i++){
                int k=r.nextInt(4);if(k==0)continue;
                float v=k==1?odd[r.nextInt(odd.length)]:(r.nextFloat()-0.5f)*(float)Math.pow(10,r.nextInt(8));
                m.tm(i,v,r.nextInt(5)>0,t);
            }
            CarEngine.CarState s=CarEngine.tick(m,t+=50,r.nextInt(3));
            byte[] old=(CarOutlet.json(s)+"\n").getBytes("UTF-8");int n=line.fill(s);
            check(n==old.length&&java.util.Arrays.equals(java.util.Arrays.copyOf(line.bytes(),n),old),"the same bytes as before: "+CarOutlet.json(s));
            states++;
        }
        Telemetry.speedScale=1;Telemetry.setTorqueUnit(0);
        check(states==400,"every state compared");
        {   // 대기 단 from a phone: a "gears on" the reader still had buffered after the writer ended must not leave 01A5 asked every second
            int was=ObdSchedule.phonesShowing();CarOutlet.Client gone=new CarOutlet.Client();
            CarOutlet.command("{\"cmd\":\"gears\",\"on\":true}",gone);check(ObdSchedule.phonesShowing()==was+1,"gears on counts the phone");
            synchronized(gone){gone.gone=true;if(gone.gears){gone.gears=false;ObdSchedule.phoneGears(false);}}   // CarOutlet.stream's finally
            CarOutlet.command("{\"cmd\":\"gears\",\"on\":true}",gone);check(ObdSchedule.phonesShowing()==was,"a late gears on after the connection ended counts nothing: "+ObdSchedule.phonesShowing());}
        {   // 폰 엔진음: the car's sound rests only while the phone that asked is there
            CarOutlet.Client a=new CarOutlet.Client(),b=new CarOutlet.Client();String on="{\"cmd\":\"psound\",\"on\":true}",off="{\"cmd\":\"psound\",\"on\":false}";
            check(!CarOutlet.phoneSounds(),"the car's by default");
            check("{\"ack\":\"psound\",\"on\":true}".equals(CarOutlet.command(on,a))&&CarOutlet.phoneSounds(),"the phone's");
            CarOutlet.command(off,b);check(CarOutlet.phoneSounds(),"another phone's off changes nothing");
            CarOutlet.command(off,a);check(!CarOutlet.phoneSounds(),"the car's again");
            a.gone=true;CarOutlet.command(on,a);check(!CarOutlet.phoneSounds(),"a late one after the connection ended");}
        System.out.println("PASS: OutletLineTest ("+states+" states)");
    }
}
