import com.veloster.vehicle.FuelCheck;

/** 주유 기록 · 연료 품질: a refuel needs two readings up, a slosh is not one; the verdict from the spark per cell. */
public final class FuelCheckTest {
    private static int checks;
    private static void check(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
    static void drive(FuelCheck f,float sparkAt3000,int n){
        for(int i=0;i<n;i++){float rpm=2000+(i%5)*500,load=45+(i%4)*10;f.spark(sparkAt3000-(load-45)*.1f+(rpm-3000)*.002f,rpm,load,90,30);}
    }
    public static void main(String[] a){
        FuelCheck f=new FuelCheck();
        f.level(30,1000,100000);f.level(29,2000,100010);
        f.level(50,3000,100020);check(f.refuels.isEmpty(),"one high reading is a slosh");
        f.level(28,4000,100030);check(f.refuels.isEmpty(),"and it went back");
        drive(f,10,2000);
        f.level(80,5000,100040);f.level(81,6000,100040);
        check(f.refuels.size()==1,"refuel");FuelCheck.Refuel r=f.refuels.get(0);
        check(Math.abs(r.litres-(81-28)/100f*50)<.6f,"litres "+r.litres);check(r.odo==100040,"odo");
        check("자료 모으는 중".equals(f.latest().verdict),"no data after yet");
        drive(f,10.2f,2000);check("점화 비슷".equals(f.latest().verdict),"same fuel: "+f.latest().verdict+" "+f.latest().delta);
        FuelCheck g=new FuelCheck();check(g.decode(f.encode())&&g.refuels.size()==1&&"점화 비슷".equals(g.latest().verdict),"round trip");
        drive(f,5,6000);check("점화 리타드 늘어남".equals(f.latest().verdict),"later spark: "+f.latest().delta);
        f.level(40,7000,100300);f.level(85,8000,100300);f.level(85,9000,100300);
        check(f.refuels.size()==2&&f.refuels.get(0).verdict.equals("점화 리타드 늘어남"),"the old tank's verdict stays");
        drive(f,12,3000);check(f.latest().delta>1,"better fuel: "+f.latest().verdict);
        // the intake temperature apart
        FuelCheck h=new FuelCheck();h.level(20,0,0);
        for(int i=0;i<800;i++)h.spark(10,2500,50,90,15);h.level(80,1,0);h.level(80,2,0);
        for(int i=0;i<800;i++)h.spark(8,2500,50,90,35);check(h.latest().verdict.startsWith("판단 보류"),"warm intake: "+h.latest().verdict);
        // cold engine or light load: not counted
        FuelCheck c=new FuelCheck();for(int i=0;i<1000;i++){c.spark(10,2500,50,60,20);c.spark(10,2500,20,90,20);}
        check(c.encode().contains("|0:0|0:0|"),"cold / light load not kept: "+c.encode());
        java.util.List<FuelCheck.Refuel> l=FuelCheck.parseLine(f.line());check(l.size()==2&&l.get(1).delta>1,"phone line");
        System.out.println("FuelCheckTest ok, "+checks+" checks");
    }
}
