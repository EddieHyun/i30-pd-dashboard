import com.veloster.vehicle.NaviLanes;
import com.veloster.vehicle.NaviSafety;

/** Lane guidance (sendClusterData 6127) and cameras / limits (types 1, 4, 40) as the turn card reads them. */
public final class NaviGuidanceTest {
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }

    public static void main(String[] a) {
        byte[] d = new byte[81];
        d[1] = 3; d[2] = 0x11;                        // 3 lanes, left pocket lane 1, right pocket the rightmost lane
        d[3] = 1; d[19] = 7;                          // lane 1: left, the route can use it (engine log valid 1)
        d[4] = 2 | (1 << 2); d[22] = 0x10; d[23] = 0x12;   // lane 2: ahead (추천, valid 2) + right (can use), the engine's two-way parts
        d[5] = 3; d[25] = 3;                          // lane 3: right, off the route (valid 3)
        d[71] = 4;                                    // bus priority on lane 3
        NaviLanes l = NaviLanes.from(d);
        check(l != null && l.count == 3 && l.leftPocket == 1 && l.rightPocket == 1, "parsed, pocket masks");
        check(l.take(0) && l.take(1) && !l.take(2), "1 and 2 on the route, 3 off it (12-20: 1 and 3 were swapped)");
        check(l.best(0) == 1 && l.best(1) == 2 && l.best(2) == 0, "possibilities");
        check(NaviLanes.shade(2) == 2 && NaviLanes.shade(1) == 1 && NaviLanes.shade(3) == 0 && NaviLanes.shade(0) == 0, "shade: 추천 blue, can use lit, off the route / none dim");
        check(l.icons[1][0] == 0x10 && l.icons[1][1] == 0x12 && l.icons[1][2] == -1, "lane 2 icons, empty third");
        check(NaviLanes.angle(l.icons[1][0]) == 0 && NaviLanes.angle(l.icons[1][1]) == 90, "ahead + right drawn as such, not two aheads");
        check(l.has(l.bus, 2) && !l.has(l.bus, 1), "bus lane");
        check(l.takeText().equals("1,2"), "take text");
        check(NaviLanes.angle(1) == 0 && NaviLanes.angle(2) == 45 && NaviLanes.angle(3) == 90 && NaviLanes.angle(5) == -180
            && NaviLanes.angle(7) == -90 && NaviLanes.angle(8) == -45, "one-way images (car 12-13: 5 U-turn, 7 left, 1 ahead, 2 slight right)");
        // 12-14 owner's photo: U-turn + left in the left pocket came as two-way parts (engine log 12-02: idx 14 + 10 for the same lane)
        check(NaviLanes.angle(0x0e) == -90 && NaviLanes.angle(0x0a) == -180 && NaviLanes.angle(0x1a) == -180 && NaviLanes.angle(0x19) == 135
            && NaviLanes.angle(0x1f) == -90 && NaviLanes.angle(0x21) == 45 && NaviLanes.angle(0x2f) == 0 && NaviLanes.angle(0x35) == 90
            && NaviLanes.angle(0x29) == -180 && NaviLanes.angle(0x22) == 180, "two- and three-way parts (logged idx 16 18 31 33 47 49 53)");
        check(Float.isNaN(NaviLanes.angle(0)) && Float.isNaN(NaviLanes.angle(0x2e)) && Float.isNaN(NaviLanes.angle(0x3a)) && Float.isNaN(NaviLanes.angle(200)),
            "no image and unknown numbers are not drawn as ahead");
        byte[] u = d.clone(); u[19] = 0x2e;
        NaviLanes odd = NaviLanes.from(u);
        check(odd.odd() && !l.odd() && odd.raw().contains("2e/1?"), "unknown number flagged in the log line");
        check(l.raw().equals("3 lanes L1 R1 | 07/1 | 10/2 12/1 | 03/3 bus 4"), "log line: " + l.raw());
        byte[] g = new byte[81]; g[1] = 6; g[2] = 0x30;   // user photo 12-20: U-turn+left, left, ahead, ahead, right, right; going on
        int[][] ui = {{0x0e, 0x0a}, {7}, {1}, {1}, {3}, {3}}; int[] up = {3 | 3 << 2, 3, 1, 1, 3, 3};
        for (int i = 0; i < 6; i++) { g[3 + i] = (byte) up[i]; for (int k = 0; k < ui[i].length; k++) g[19 + 3 * i + k] = (byte) ui[i][k]; }
        check(NaviLanes.from(g).takeText().equals("3,4"), "going on past the turn bays: the two ahead lanes, not the bays");
        byte[] pk = new byte[81]; pk[1] = 6; pk[2] = 0x36;   // left pocket lanes 1-2, right pocket 2nd and 3rd from the right
        NaviLanes p2 = NaviLanes.from(pk);
        check(p2.leftPocket == 2 && p2.rightPocket == 3, "pocket masks to framed lane counts");
        byte[] clear = new byte[81];
        check(NaviLanes.from(clear) == null && NaviLanes.from(new byte[10]) == null, "clear and short give none");
        NaviLanes plain = NaviLanes.plain(3);
        check(plain.count == 3 && plain.takeText().length() == 0 && NaviLanes.angle(plain.icons[0][0]) == 0 && plain.icons[0][1] == -1, "road lane count: plain lanes ahead");
        check(NaviLanes.plain(0) == null && NaviLanes.plain(12).count == 8, "plain lane bounds");

        NaviSafety s = new NaviSafety();
        // 11/29 car: type 1 with [8] = 30 (school zone?) and no camera; type 40 road limit 50
        int[] trap = new int[22]; trap[2] = 3; trap[8] = 30; trap[11] = 1; trap[12] = 5; trap[19] = 40;
        s.trap(trap, 1000);
        s.road(new int[] {50, 0, 0, 1, 410, 1, 0, 7, 3, 0, 0}, 1000);
        check(s.shownLimit() == 30 && !s.cameraAhead() && s.warning() == null && s.any(), "zone limit over the road limit");
        trap[8] = 0; s.trap(trap, 2000);
        check(s.shownLimit() == 50, "road limit when no zone limit");
        // fixed camera 60 km/h at 210 m, right curve
        trap[0] = 6; trap[6] = 1; s.trap(trap, 3000);
        s.camera(new int[] {210, 0, 0}, 3000);
        check(s.cameraAhead() && s.shownLimit() == 60 && s.cameraText().equals("210 m"), "camera: " + s.cameraText());
        check("오른쪽 급커브".equals(s.warning()), "curve warning");
        check("과속 단속".equals(s.cameraKind()), "camera kind: speed");
        s.camera(new int[] {65535, 15, 15}, 4000);
        check(!s.cameraAhead() && s.cameraText().length() == 0 && s.shownLimit() == 50, "camera passed");
        trap[0] = 15; trap[6] = 15; trap[7] = 2; s.trap(trap, 5000);
        check("왼쪽 합류".equals(s.warning()) && s.curve == 0, "merge, curve invalid");
        System.out.println("PASS navigation guidance: lane message, possibilities, icons, masks, clear; limits, cameras, warnings");
    }
}
