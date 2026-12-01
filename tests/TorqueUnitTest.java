import com.veloster.vehicle.Telemetry;
import com.veloster.vehicle.Tiles;

/** 설정 → 진단 → 토크 단위: TORQUE stays N·m inside; the shown number, its digits and its unit follow the setting. */
public final class TorqueUnitTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    private static boolean near(float a,float b){return Math.abs(a-b)<1e-3f*Math.max(1,Math.abs(b));}
    public static void main(String[] args){
        int t=Telemetry.TORQUE;
        check(Telemetry.torqueUnit==0&&"N·m".equals(Telemetry.UNITS[t]),"default N·m, as before");
        check(Telemetry.displayValue(t,245)==245&&"245".equals(Tiles.text(t,245)),"N·m unchanged");
        Telemetry.setTorqueUnit(1);
        check(near(Telemetry.displayValue(t,9.80665f),1),"1 kgf·m = 9.80665 N·m");
        check("kgf·m".equals(Telemetry.UNITS[t])&&"25.0".equals(Tiles.text(t,Telemetry.displayValue(t,245))),"kgf·m one decimal: "+Tiles.text(t,Telemetry.displayValue(t,245)));
        Telemetry.setTorqueUnit(2);
        check(near(Telemetry.displayValue(t,1.35582f),1),"1 lb·ft = 1.35582 N·m");
        check("lb·ft".equals(Telemetry.UNITS[t])&&"181".equals(Tiles.text(t,Telemetry.displayValue(t,245))),"lb·ft whole");
        check(Telemetry.displayValue(Telemetry.STEER_TORQUE,5)==5&&"Nm".equals(Telemetry.UNITS[Telemetry.STEER_TORQUE]),"steering torque stays N·m");
        Telemetry.setTorqueUnit(9);check(Telemetry.torqueUnit==0&&"N·m".equals(Telemetry.UNITS[t]),"a bad saved value falls back to N·m");
        System.out.println("PASS torque unit checks");
    }
}
