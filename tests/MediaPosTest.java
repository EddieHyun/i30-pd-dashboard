import com.veloster.vehicle.MediaLine;
import com.veloster.vehicle.MediaState;

/** The play time the car shows and sends (issue #11, 12-12): a pause stops the clock at once (Android Auto's flag, the
 *  phone's copy), BT's stuck flag still runs on a climbing position, a seek goes to the phone at once, a steady track not. */
public final class MediaPosTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] a){
        final int AA=4,BT=1;
        // AA plays, reports each second, then pauses with no position in the pause broadcast
        MediaState m=new MediaState();m.mode(0x74);
        m.update(AA,true,"Song",true,"Me",true,10000,true,200000,false,0);m.playbackSure(AA,1,0);
        m.update(AA,false,null,false,null,true,11000,false,0,false,1000);
        m.update(AA,false,null,false,null,true,12000,false,0,false,2000);
        m.playbackSure(AA,0,2500);
        check(m.snapshot(2500).nowMs()==12500,"paused where it ran to: "+m.snapshot(2500).nowMs());
        check(m.snapshot(4500).nowMs()==12500,"and stays there: "+m.snapshot(4500).nowMs());
        // the pause broadcast with its position: that one
        m.playbackSure(AA,1,5000);m.update(AA,false,null,false,null,true,12500,false,0,false,5000);
        m.update(AA,false,null,false,null,true,30000,false,0,false,6000);   // a seek
        check(m.snapshot(6500).nowMs()==30500,"the seek at once: "+m.snapshot(6500).nowMs());
        m.update(AA,false,null,false,null,true,31000,false,0,false,7000);m.playbackSure(AA,0,7000);
        check(m.snapshot(9000).nowMs()==31000,"paused at the reported position: "+m.snapshot(9000).nowMs());

        // BT: playing_state false while it plays, the position climbing: still runs (the 2-arg flag is not trusted)
        MediaState b=new MediaState();b.mode(0x36);
        b.update(BT,true,"Tune",true,"Band",true,5000,true,180000,false,0);b.playback(BT,0);
        b.update(BT,false,null,false,null,true,6000,false,0,false,1000);b.playback(BT,0);
        b.update(BT,false,null,false,null,true,7000,false,0,false,2000);b.playback(BT,0);
        check(b.snapshot(2500).nowMs()==7500,"BT runs on: "+b.snapshot(2500).nowMs());

        // the line: a steady track sends nothing, a 1.5 s jump (a stall, a short seek) goes at once, a pause at once
        MediaState s=new MediaState();s.mode(0x74);MediaLine ml=new MediaLine();
        s.update(AA,true,"Song",true,"Me",true,0,true,200000,false,0);s.playbackSure(AA,1,0);
        check(ml.next(s.snapshot(0),true,0)!=null,"first line");
        int sent=0;
        for(int t=1000;t<=20000;t+=1000){s.update(AA,false,null,false,null,true,t-(t%3000==0?400:0),false,0,false,t);if(ml.next(s.snapshot(t),true,t)!=null)sent++;}
        check(sent==0,"steady, 0.4 s jitter: no line, sent "+sent);
        int mv=s.moved;s.update(AA,false,null,false,null,true,19500,false,0,false,21000);check(s.moved!=mv,"a report is counted");
        String l=ml.next(s.snapshot(21000),true,21000);check(l!=null&&l.contains("\"pos\":19500"),"a 1.5 s stall sent: "+l);
        s.playbackSure(AA,0,21300);l=ml.next(s.snapshot(21300),true,21300);check(l!=null&&l.contains("\"play\":0")&&l.contains("\"pos\":19800"),"the pause sent: "+l);
        System.out.println("PASS MediaPosTest: pause stops at once (AA, phone), BT runs on, steady sends 0, stall and pause sent");
    }
}
