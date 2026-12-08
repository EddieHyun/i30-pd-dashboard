import com.i30pd.seconddisplay.BackupStore;
import com.i30pd.seconddisplay.Edits;
import com.veloster.vehicle.CarOutlet;
import com.veloster.vehicle.FloatSettings;
import com.veloster.vehicle.RemoteEdits;
import com.veloster.vehicle.SoundSettings;
import com.veloster.vehicle.SettingsBackup;
import com.veloster.vehicle.SoundSettings;
import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 차 설정 백업 over Bluetooth (the car's whole settings to the phone and back, at 0 km/h, checked as the USB import) and
 *  플로팅 설정 from the phone (the dashboard's keys and ranges; never the window off with 내 앱's button hidden). */
public final class CarBackupTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] a)throws Exception{
        RemoteEditsTest.Car car=new RemoteEditsTest.Car();
        car.prefs.put("theme","race");car.prefs.put("float_shape",4);car.prefs.put("clock_12h",true);car.prefs.put("maint_oil_km",50000);
        // backup: the car's answer is one line, the phone keeps its JSON
        String line=RemoteEdits.edit("{\"cmd\":\"edit\",\"id\":0,\"backup\":true}",car);
        check(line!=null&&!line.contains("\n")&&line.contains("\"state\":\"backup\""),"one ack line: "+line);
        String json=BackupStore.extract(line);
        check(json!=null&&BackupStore.check(json)==null,"the backup checks");
        Map<String,Object> ui=(Map<String,Object>)((Map<String,Object>)SettingsBackup.parseJson(json).get("settings")).get("pit_vehicle_ui");
        check("race".equals(ui.get("theme"))&&Integer.valueOf(4).equals(ui.get("float_shape"))&&!ui.containsKey("maint_oil_km"),"settings in, records out: "+ui);
        check(BackupStore.extract("{\"ack\":\"edit\",\"id\":1,\"state\":\"saved\"}")==null,"not a backup");
        check(BackupStore.extract("{\"ack\":\"edit\",\"id\":0,\"state\":\"backup\",\"backup\":{\"app\":1}}")==null,"no settings object: refused");

        // kept as dated files, newest first
        File dir=new File(System.getProperty("java.io.tmpdir"),"cb"+System.nanoTime());
        BackupStore.save(dir,json,1765000000000L);BackupStore.save(dir,json,1765100000000L);
        List<File> fs=BackupStore.list(dir);check(fs.size()==2&&fs.get(0).getName().compareTo(fs.get(1).getName())>0,"two, newest first");
        check(BackupStore.when(fs.get(0)).matches("\\d{4}-\\d\\d-\\d\\d \\d\\d:\\d\\d"),"its date: "+BackupStore.when(fs.get(0)));
        check(SettingsBackup.read(fs.get(1)).equals(json),"read back the same");
        for(File f:fs)f.delete();dir.delete();

        // 되돌리기: waits while moving, imported at 0 km/h; a bad file is refused, a too big one never sent
        check(BackupStore.check("{\"settings\":5}")!=null&&BackupStore.check("not json")!=null,"format checked");
        StringBuilder big=new StringBuilder("{\"settings\":{\"pit_vehicle_ui\":{");for(int i=0;i<1500;i++)big.append(i>0?",":"").append("\"k").append(i).append("\":12345");
        check("너무 큼".equals(BackupStore.check(big.append("}}}").toString())),"over 15 KB: not sent");
        Edits ed=new Edits();Edits.Edit e=ed.restore(json,5000,"설정 되돌리기");
        check(!e.line.contains("\n"),"one line");
        car.speed=40;check(RemoteEditsTest.state(RemoteEdits.edit(e.line,car)).equals("waiting"),"waits while moving");
        check(RemoteEdits.pending(),"pending");
        car.speed=0;List<String> out=RemoteEdits.tick(car);
        check(out.size()==1&&RemoteEditsTest.state(out.get(0)).equals("applied")&&car.restored!=null,"applied at 0 km/h");
        check(car.restored.get("settings") instanceof Map,"the whole backup handed to the import");
        check(RemoteEditsTest.state(RemoteEdits.edit("{\"cmd\":\"edit\",\"id\":9,\"at\":1,\"restore\":{\"app\":\"x\"}}",car)).equals("refused"),"no settings: refused");
        Edits ed2=new Edits();ed2.restore(json,1,"a");ed2.restore(json,2,"b");check(ed2.pending.size()==1,"a newer restore replaces the waiting one");

        // 플로팅 설정: keys the car takes, its ranges, the way back kept
        for(SoundSettings.Row r:FloatSettings.ROWS)check(CarOutlet.synced(r.key),"synced: "+r.key);
        car.speed=0;
        String l=RemoteEdits.edit("{\"cmd\":\"edit\",\"id\":21,\"at\":9000,\"key\":\"float_cell_3\",\"v\":555}",car);
        check(RemoteEditsTest.state(l).equals("refused"),"a cell value that is no choice: refused");
        l=RemoteEdits.edit("{\"cmd\":\"edit\",\"id\":22,\"at\":9000,\"key\":\"float_shape\",\"v\":99}",car);
        check(RemoteEditsTest.state(l).equals("refused"),"no such shape: refused");
        l=RemoteEdits.edit("{\"cmd\":\"edit\",\"id\":23,\"at\":9000,\"key\":\"float_skin\",\"v\":-1}",car);
        check(l==null||RemoteEditsTest.state(l).equals("applied"),"계기판 따라 (-1) taken: "+l);
        Map<String,Object> m=new HashMap<String,Object>();
        check(!FloatSettings.wayBack(m),"defaults (off, button hidden): no way back -> the phone asks for one");
        m.put("float_hide_button",false);check(FloatSettings.wayBack(m),"button shown");
        m.put("float_hide_button",true);m.put("float_shape",1);check(FloatSettings.wayBack(m),"window on");
        m.put("float_shape",0);check(!FloatSettings.wayBack(m),"both off: refused on the phone");
        java.util.Map<String,Object> d=new java.util.TreeMap<String,Object>();FloatSettings.keepWayBack(d);
        check(FloatSettings.wayBack(d)&&Boolean.FALSE.equals(d.get("float_hide_button")),"defaults shown as the dashboard: off, button shown");
        SoundSettings.Row hide=FloatSettings.row("float_hide_button"),shape=FloatSettings.row("float_shape");
        check(!FloatSettings.put(d,hide,1)&&Boolean.FALSE.equals(d.get("float_hide_button")),"hiding the button with the window off: put back");
        check(FloatSettings.put(d,shape,1)&&FloatSettings.put(d,hide,1),"window on, then the button hidden: fine");
        check(!FloatSettings.put(d,shape,0)&&FloatSettings.wayBack(d)&&Boolean.FALSE.equals(d.get("float_hide_button")),"window off while hidden: the button comes back");
        System.out.println("PASS CarBackupTest: backup line, dated files, restore at 0 km/h, format and size checks, floating keys and the way back");
    }
}
