import com.veloster.vehicle.RoadAhead;
import com.veloster.vehicle.TunnelAlert;

/** 터널 내기 알림: approach, entry, exit, a short tunnel, FRONT on, unknown length, the stock broadcast alone, slow. */
public final class TunnelAlertTest {
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }

    static byte[] pos(int off) {
        byte[] d = new byte[8];
        d[0] = 1; d[1] = (byte) ((off & 31) << 3); d[2] = (byte) ((off >> 5) & 255); d[7] = 0x7f;
        return d;
    }
    static byte[] seg(int off, int tunnel) {
        byte[] d = new byte[8];
        d[0] = 2; d[1] = (byte) ((off & 15) << 4); d[2] = (byte) ((off >> 4) & 255); d[3] = (byte) ((off >> 12) & 1);
        d[5] = (byte) ((2 << 1) | (tunnel << 6));
        return d;
    }

    static final int[] SEG = new int[3];
    static String last = "";

    /** The car at off, at kmh, at time t: one engine state. */
    static int at(RoadAhead r, TunnelAlert a, int off, float kmh, boolean defrost, long t) {
        r.adas(0x6b, pos(off), t);
        resend(r, t);   // the navigation sends the horizon again while driving
        int[] s = r.tunnel(t, SEG) ? SEG : null;
        String l = a.update(t, kmh, defrost, s);
        if (l != null) { last = l; System.out.println(l); }
        return a.shown(t);
    }

    static int tunnelLen;
    /** A tunnel from 1500 to 1500 + len (len < 0: no end known), the road from 1000. */
    static RoadAhead road(int len) {
        RoadAhead r = new RoadAhead();
        tunnelLen = len;
        r.adas(0x6b, pos(1000), 0);
        resend(r, 0);
        return r;
    }
    static void resend(RoadAhead r, long t) {
        r.adas(0x6e, seg(1000, 0), t);
        r.adas(0x6e, seg(1500, 1), t);
        if (tunnelLen >= 0) r.adas(0x6e, seg(1500 + tunnelLen, 0), t);
    }

    /** Drives from 1000 to `to` at kmh, a state every 100 ms; returns the alerts seen (bit ENTER / EXIT). */
    static int drive(RoadAhead r, TunnelAlert a, float x, int to, float kmh, boolean defrost, long[] t) {
        int seen = 0;
        while (x < to) {
            x += kmh / 3.6f * 0.1f; t[0] += 100;
            int k = at(r, a, Math.round(x), kmh, defrost, t[0]);
            if (k != TunnelAlert.NONE) seen |= 1 << k;
        }
        for (int i = 0; i < 80; i++) { t[0] += 100; x += kmh / 3.6f * 0.1f; int k = at(r, a, Math.round(x), kmh, defrost, t[0]); if (k != TunnelAlert.NONE) seen |= 1 << k; }
        return seen;
    }

    public static void main(String[] args) {
        // a 400 m tunnel at 60 km/h: the entry alert from 300 m, the exit alert after it
        {
            RoadAhead r = road(400); TunnelAlert a = new TunnelAlert(); long[] t = {1};
            check(at(r, a, 1000, 60, false, t[0]) == TunnelAlert.NONE, "500 m ahead: nothing yet");
            check(last.contains("seen 500 m ahead, length 400 m"), "seen logged: " + last);
            check(at(r, a, 1150, 60, false, t[0] += 9000) == TunnelAlert.NONE, "350 m: nothing yet");
            check(at(r, a, 1210, 60, false, t[0] += 3600) == TunnelAlert.ENTER, "290 m: 터널 · 내기 전환");
            check(last.contains("ahead 290 m, length 400 m, 60 km/h: alert"), "alert logged: " + last);
            check(a.shown(t[0] + TunnelAlert.ENTER_SHOW_MS) == TunnelAlert.NONE, "the entry alert goes after 5 s");
            t[0] += TunnelAlert.ENTER_SHOW_MS;
            int k = drive(r, a, 1210, 2100, 60, false, t);
            check((k & (1 << TunnelAlert.EXIT)) != 0, "외기 복귀 after the tunnel");
            check((k & (1 << TunnelAlert.ENTER)) == 0, "the same tunnel only once");
            check(last.contains("exit after") && last.contains(": alert"), "exit logged: " + last);
        }
        // a 150 m tunnel: nothing at all
        {
            RoadAhead r = road(150); TunnelAlert a = new TunnelAlert(); long[] t = {1};
            check(drive(r, a, 1000, 1800, 60, false, t) == 0, "short tunnel: no alert");
        }
        // FRONT (앞유리 성에) on: nothing
        {
            RoadAhead r = road(400); TunnelAlert a = new TunnelAlert(); long[] t = {1};
            check(drive(r, a, 1000, 2100, 60, true, t) == 0, "defrost: no alert");
        }
        // no end known: the alert anyway
        {
            RoadAhead r = road(-1); TunnelAlert a = new TunnelAlert(); long[] t = {1};
            check(at(r, a, 1250, 50, false, t[0]) == TunnelAlert.ENTER, "length unknown: alert");
            check(last.contains("length ?"), "unknown length logged: " + last);
        }
        // slow at 300 m, faster at 200 m: the alert then
        {
            RoadAhead r = road(400); TunnelAlert a = new TunnelAlert(); long[] t = {1};
            check(at(r, a, 1210, 10, false, t[0]) == TunnelAlert.NONE, "10 km/h: wait");
            check(last.contains("wait (slow)"), "slow logged: " + last);
            check(at(r, a, 1300, 40, false, t[0] += 5000) == TunnelAlert.ENTER, "40 km/h at 200 m: alert");
        }
        // the stock broadcast alone (no navigation patch): at the mouth, and out again
        {
            TunnelAlert a = new TunnelAlert(); long t = 1;
            check(a.update(t, 70, false, null) == null, "nothing known");
            a.stock(true, t);
            String l = a.update(t += 100, 70, false, null);
            check(a.shown(t) == TunnelAlert.ENTER && l.contains("stock state true") && l.contains("enter src stock, 70 km/h, alert"), "stock enter: " + l);
            for (int i = 0; i < 100; i++) a.update(t += 100, 70, false, null);
            check(a.shown(t) == TunnelAlert.NONE, "still inside: nothing");
            a.stock(false, t);
            boolean exit = false;
            for (int i = 0; i < 70; i++) { a.update(t += 100, 70, false, null); exit |= a.shown(t) == TunnelAlert.EXIT; }
            check(exit, "stock exit: 외기 복귀");
        }
        System.out.println("TunnelAlertTest PASS");
    }
}
