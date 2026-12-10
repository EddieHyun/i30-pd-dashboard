import com.i30pd.seconddisplay.ApplyState;
import com.i30pd.seconddisplay.Edits;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** The [차에 적용] bar (owner 12-10, 안 A): 변경됨 → 전송 → 차가 받음 → 정차 시 적용 → 적용됨 → 차와 같음, and 연결 없음, from
 *  the draft's changes and Edits as the car answers. */
public final class ApplyStateTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    private static Map<String,Object> ack(int id,String st){Map<String,Object> m=new HashMap<String,Object>();m.put("ack","edit");m.put("id",id);m.put("state",st);return m;}
    public static void main(String[] x){
        Edits e=new Edits();ApplyState s=new ApplyState();
        List<String> keys=Arrays.asList("float_shape","float_size");Map<String,String> names=new TreeMap<String,String>();names.put("float_shape","모양");names.put("float_size","크기");
        Map<String,String> ch=new TreeMap<String,String>();
        s.update(ch,names,keys,e,true,1000);check(s.state==ApplyState.SAME&&s.link,"nothing changed: 차와 같음");
        s.update(ch,names,keys,e,false,1000);check(s.state==ApplyState.SAME&&!s.link,"no car");

        ch.put("float_shape","3");ch.put("float_size","2");
        s.update(ch,names,keys,e,false,1000);check(s.state==ApplyState.CHANGED&&s.n==2&&!s.link,"changed without the car: 변경됨 2, 연결 없음");
        s.update(ch,names,keys,e,true,1000);check(s.state==ApplyState.CHANGED&&s.what.equals("모양, 크기")&&s.unsent.size()==2,"변경됨 2 · 모양, 크기");

        // 차에 적용: the edits go into Edits (as SoundSheet.send)
        Edits.Edit a=e.setting("float_shape",3,2000,"모양"),b=e.setting("float_size",2,2000,"크기");Map<String,String> kv=new TreeMap<String,String>(ch);s.sent(kv);
        s.update(ch,names,keys,e,true,2000);check(s.state==ApplyState.SENDING&&s.step==0&&s.n==2,"queued: 전송 (the car's values not here yet)");
        Map<String,Object> maint=new HashMap<String,Object>();e.car(maint);check(e.due().size()==2,"sent");
        s.update(ch,names,keys,e,true,2100);check(s.state==ApplyState.SENDING&&s.step==1,"sent: 차가 받음 next");
        e.ack(ack(a.id,"waiting"));e.ack(ack(b.id,"waiting"));
        s.update(ch,names,keys,e,true,2200);check(s.state==ApplyState.SENDING&&s.step==2,"the car waits for 0 km/h: 정차 시 적용");

        // changed again meanwhile: 변경됨 again, only the new one
        ch.put("float_size","3");
        s.update(ch,names,keys,e,true,2300);check(s.state==ApplyState.CHANGED&&s.n==1&&s.unsent.get(0).equals("float_size"),"another change: 변경됨 1");
        ch.put("float_size","2");
        s.update(ch,names,keys,e,true,2300);check(s.state==ApplyState.SENDING,"put back: on its way again");

        e.ack(ack(a.id,"applied"));
        s.update(ch,names,keys,e,true,2400);check(s.state==ApplyState.SENDING&&s.n==1,"one applied, one waits");
        e.ack(ack(b.id,"applied"));
        check(s.update(ch,names,keys,e,true,3000)&&s.state==ApplyState.DONE&&s.ok&&s.doneAt==3000,"applied: ✓ 적용됨 (the draft still differs until the car's values come)");
        check(!s.update(ch,names,keys,e,true,3500)&&s.state==ApplyState.DONE,"said once");
        s.carCame(e);ch.clear();   // the car's cfg line: the draft pruned
        s.update(ch,names,keys,e,true,3600);check(s.state==ApplyState.DONE,"still ✓ for a moment");
        s.update(ch,names,keys,e,true,3000+ApplyState.DONE_MS);check(s.state==ApplyState.SAME&&s.doneAt==3000,"then 차와 같음, 마지막 적용 kept");

        // refused: said, and what the car did not take shows as changed again after its values come
        ch.put("float_shape","5");Edits.Edit c=e.setting("float_shape",5,4000,"모양");s.sent(new TreeMap<String,String>(ch));e.due();
        e.ack(ack(c.id,"refused"));
        s.update(ch,names,keys,e,true,15000);check(s.state==ApplyState.DONE&&!s.ok&&s.why.startsWith("모양: 거부"),"refused: why");
        s.carCame(e);s.update(ch,names,keys,e,true,15100);check(s.state==ApplyState.CHANGED&&s.n==1,"not taken: 변경됨 again");

        // the link went with edits not answered: 보낼 것, waiting for the car
        Edits.Edit d=e.setting("float_shape",5,16000,"모양");s.sent(new TreeMap<String,String>(ch));e.due();e.offline();
        s.update(ch,names,keys,e,false,16100);check(s.state==ApplyState.SENDING&&s.step==0&&!s.link,"offline: 보낼 것 1, sent again on the next connection");
        check(ApplyState.json("n").equals("\"n\"")&&ApplyState.json(true).equals("true")&&ApplyState.json(6500).equals("6500"),"values as Edits writes them");
        System.out.println("ApplyStateTest PASS");
    }
}
