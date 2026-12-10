package com.i30pd.seconddisplay;

/** 차 켜지면 자동 실행 (설정, off by default): when to bring the display up on the car's Bluetooth link (StartReceiver).
 *  The head unit's CarBtOut tries the phone every 5 .. 30 s until it connects, each try an ACL link: a drive is a run of
 *  those with gaps under GAP_MS. Closed by the user in this drive: not again until the next drive. Plain Java: host-tested
 *  (AutoStartTest). */
final class AutoStart {
    private AutoStart(){}
    /** A gap this long without the car: the next link is a new drive. */
    static final long GAP_MS=10*60000L;
    /** seen: the car's last link event (or a close while it was there); start: this drive's first; closed: the user's last close. */
    static final class State{long seen,start,closed;
        State(long seen,long start,long closed){this.seen=seen;this.start=start;this.closed=closed;}}
    /** The car's link came (up=true) or went at now: the state moves on; true when the display should open (it is not up
     *  already, and the user did not close it in this drive). */
    static boolean car(State s,long now,boolean up,boolean alive){
        if(now<s.seen||now<s.closed)s.closed=0;   // the clock went back: a new drive, the close forgotten
        if(s.seen==0||now-s.seen>GAP_MS||now<s.seen)s.start=now;
        s.seen=now;
        return up&&!alive&&s.closed<s.start;
    }
    /** The user closed the display at now (carNear: connected, or the car's link up): in a drive (that, or a link event
     *  within GAP_MS) no more starts in it; away from the car it only marks the time, the next drive starts after it. */
    static void closed(State s,long now,boolean carNear){
        s.closed=now;
        boolean near=carNear||s.seen>0&&now>=s.seen&&now-s.seen<=GAP_MS;
        if(near){if(s.seen==0||now-s.seen>GAP_MS)s.start=now;s.seen=now;}
    }
}
