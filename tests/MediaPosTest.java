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

        // BT paused (owner 12-21): the stock app sends no play flag but keeps reporting the same place each second.
        // The cause: the flag the old receiver took (playing_state, only on the no-track broadcast, mostly true) stuck at 1
        MediaState x=new MediaState();x.mode(0x36);x.playback(BT,1);
        x.update(BT,true,"Tune",true,"Band",true,5000,true,180000,false,0);
        for(int t=1000;t<=3000;t+=1000)x.update(BT,false,null,false,null,true,5000+t,false,0,false,t);   // plays to 8000, paused at 8200
        for(int t=4000;t<=6000;t+=1000)x.update(BT,false,null,false,null,true,8200,false,0,false,t);
        check(x.snapshot(6900).nowMs()==9100,"the cause reproduced (runs on past the pause): "+x.snapshot(6900).nowMs());
        // now: no flag; standing reports = paused, the time held there; climbing again = playing from there
        MediaState y=new MediaState();y.mode(0x36);MediaLine yl=new MediaLine();
        y.update(BT,true,"Tune",true,"Band",true,5000,true,180000,false,0);yl.next(y.snapshot(0),true,0);
        for(int t=1000;t<=3000;t+=1000)y.update(BT,false,null,false,null,true,5000+t,false,0,false,t);
        check(y.snapshot(3500).playState==1&&y.snapshot(3500).nowMs()==8500,"BT plays: "+y.snapshot(3500).nowMs());
        y.update(BT,false,null,false,null,true,8200,false,0,false,4000);   // paused at 8200, the first report there
        String yline=yl.next(y.snapshot(4000),true,4000);
        for(int t=4000;t<=20000;t+=250){if(t%1000==0)y.update(BT,false,null,false,null,true,8200,false,0,false,t);MediaState.Snapshot q=y.snapshot(t);
            check(q.playState==0&&q.nowMs()==8200&&q.lyricMs()==8200,"paused holds at 8200 at "+t+": "+q.nowMs()+" play "+q.playState);}
        check(yline!=null&&yline.contains("\"play\":0")&&yline.contains("\"pos\":8200"),"the phone gets the pause: "+yline);
        check(yl.next(y.snapshot(9000),true,9000)==null,"and nothing more while paused");
        y.update(BT,false,null,false,null,true,8200,false,0,false,21000);y.update(BT,false,null,false,null,true,9200,false,0,false,22000);   // resumed
        check(y.snapshot(22500).playState==1&&y.snapshot(22500).nowMs()==9700,"resumed from there: "+y.snapshot(22500).nowMs());
        // a source with a flag keeps it (CarPlay's playstate, AA): standing reports do not override a sure play
        MediaState c=new MediaState();c.mode(0x73);
        c.update(3,true,"Song",true,"Me",true,5000,true,180000,false,0);c.playback(3,1);
        c.update(3,false,null,false,null,true,5000,false,0,false,1000);c.playback(3,1);
        check(c.snapshot(1500).playState==1&&c.snapshot(1500).nowMs()==5500,"CarPlay's flag kept: "+c.snapshot(1500).nowMs());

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
        System.out.println("PASS MediaPosTest: pause stops at once (AA, phone), BT runs on, BT paused holds, steady sends 0, stall and pause sent");
    }
}
