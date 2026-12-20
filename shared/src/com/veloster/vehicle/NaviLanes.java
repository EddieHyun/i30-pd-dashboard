package com.veloster.vehicle;

/**
 * The navigation's lane guidance as the engine sends it to the instrument cluster: sendClusterData type 6127, the
 * engine's 81-byte stTPLaneInfo (libExSLNavi 260114: FrameRG::updateClusterLaneInfoUpdate writes it as JSON,
 * NaviDrivingAssistManager::ParserLaneInfoJson packs it). The factory Java code drops this type; the patched navigation
 * copies it to the dashboard.
 *
 * [1] lane count (max 8), [2] pocket lanes as two masks: high nibble bit n-1 = lane n from the left (left pocket), low
 * nibble bit n = the n-th lane from the right (right pocket), [3+i] lane i "possibility", 2 bits per icon k at bit 2k,
 * [19+3i+k] lane i icon k, little-endian u16 lane masks (lane n = bit n-1): [67] overpass, [69] underpass,
 * [71] bus priority, [73] skip, [75] hipass, [77] hipass lane number, [79] non-hipass. Bus-priority and skipped lanes
 * get no icons (0). The JSON's remainDistance is read and dropped by the packer: not in these bytes.
 *
 * Icon: the cluster's lane image number (ConvertGuidance::setLaneItemImageID, libExSLNavi 260114 tables at
 * 0x2c56de4..0x2c570e0), one per direction, up to 3 per lane. A lane with one way gets 1..8: 1 ahead, then clockwise in
 * 45° steps, 2 slight right, 3 right, 4 sharp right, 5 U-turn (to the left), 6 sharp left, 7 left, 8 slight left
 * (0x22 the U-turn on the right). Checked on the car 2026-12-13 (5 7 7 1 1 2 2 = U-turn · left · left · ahead ·
 * ahead · slight right ×2). A lane with two or three ways (U-turn + left, ahead + right ...) gets a part number per way
 * from 0x09 up (ROWS below), the same numbers the engine logs as idx in [NEngRG][P][Lane] (12-02 drive: U-turn +
 * left came as 14 + 10, ahead + right as 16 + 18). Until 12-14 those drew as ahead (owner's photo: U-turn + left as
 * one straight arrow). 0 is no image (the table's 0xff): nothing drawn. A direction the engine marks not valid would
 * keep its angle code instead (0 ahead, 1 / 2 slight right / left, ...); not seen in the drive logs.
 * Possibility: the same number the engine logs as valid in [NEngRG][P][Lane] (libExSLNavi 260114: HGuidanceProxy::GetLaneInfo
 * and FrameRG::updateClusterLaneInfoUpdate read one DBus value through the same 1 3 2 table, 0x2c7c254). 1 = a lane the
 * route can use, 2 = 추천 차로, 3 = off the route: the stock row draws them lane_arrow_b, _a, _c
 * (GuideResource::getNormalDirectionImage after convertHtoecLaneValidType 1->2, 2->3, 3->1). Drive logs 11-17..12-19: no
 * turn ahead, every lane 1; going on past a turn bay, the bay 3 and the ahead lanes 1 ([9/3][0/1][0/1]); before a turn the
 * lane to take 2, the rest 3 ([9+6/33][0/3][3/2]). Until 12-20 we read 1 and 3 the wrong way round (user photo 12-20:
 * turn bays lit, the ahead lanes dim). The packer turns a non-hipass lane's lone 2 into 1 next to hipass lanes.
 */
public final class NaviLanes {
    public static final int SIZE = 81;
    /** 버스 전용차로 (bus mask) and 추천 차로 (possibility 2): fixed blues, not the theme's, as the stock row (owner 12-16).
     *  Bus lanes show in the engine log as lane:1 with no arrow ([NEngRG][P][Lane], drives 11-24..12-11: the leftmost lane on
     *  median-bus roads; hipass is lane:2). */
    public static final int BUS_BLUE = 0xff2f74ff, BUS_SLOT = 0x402f74ff, REC_BLUE = 0xff4a9bff;   // bus icon, its slot, 추천 차로 arrow
    /** Lanes framed as a pocket from the left / right edge (0 none). */
    public final int count, leftPocket, rightPocket;
    /** [lane][0..2]: icon code, -1 for none. */
    public final int[][] icons = new int[8][3];
    /** [lane][0..2]: possibility 0..3. */
    public final int[][] poss = new int[8][3];
    public final int overpass, underpass, bus, skip, hipass, nonHipass;

    /** The road's lane count alone (the ADAS horizon, between the engine's lane guidance): every lane straight on, none to take. */
    public static NaviLanes plain(int count) {
        if (count < 1) return null;
        byte[] d = new byte[SIZE];
        int n = Math.min(8, count);
        d[1] = (byte) n;
        for (int i = 0; i < n; i++) d[19 + 3 * i] = 1;   // ahead
        return new NaviLanes(d);
    }

    private NaviLanes(byte[] d) {
        count = Math.min(8, d[1] & 0xff);
        leftPocket = 32 - Integer.numberOfLeadingZeros((d[2] >> 4) & 15);   // lanes from the edge to the farthest pocket lane
        rightPocket = 32 - Integer.numberOfLeadingZeros(d[2] & 15);
        for (int i = 0; i < 8; i++) for (int k = 0; k < 3; k++) {
            poss[i][k] = ((d[3 + i] & 0xff) >> (2 * k)) & 3;
            int icon = d[19 + 3 * i + k] & 0xff;
            icons[i][k] = icon == 0 ? -1 : icon;
        }
        overpass = u16(d, 67); underpass = u16(d, 69); bus = u16(d, 71); skip = u16(d, 73);
        hipass = u16(d, 75); nonHipass = u16(d, 79);
    }

    static int u16(byte[] d, int at) { return (d[at] & 0xff) | (d[at + 1] & 0xff) << 8; }

    /** Null when the payload is not a lane message or carries no lanes (the engine's "clear"). */
    public static NaviLanes from(byte[] d) {
        if (d == null || d.length < SIZE || (d[1] & 0xff) < 1) return null;
        return new NaviLanes(d);
    }

    /** How a way is drawn: 2 추천 차로 (REC_BLUE), 1 the route can use it (lit), 0 off the route (3) or no advice (0, dim). */
    public static int shade(int possibility) { return possibility == 2 ? 2 : possibility == 1 ? 1 : 0; }

    /** The best shade of a lane's icons. */
    public int best(int lane) {
        int b = 0;
        for (int k = 0; k < 3; k++) if (icons[lane][k] >= 0) b = Math.max(b, shade(poss[lane][k]));
        return b;
    }

    /** The route can use the lane (추천 or not). */
    public boolean take(int lane) { return best(lane) >= 1; }

    public boolean has(int mask, int lane) { return (mask & (1 << lane)) != 0; }

    /** Arrow angle of an icon, degrees, 0 ahead, positive right; -180 / 180 for the U-turns (to the left / right);
     *  NaN for none or a number not in the engine's tables (drawn as nothing: see raw() in the VnNavi log). */
    public static float angle(int icon) {
        int w = icon < 0 || icon >= WAY.length ? -1 : WAY[icon];
        return w < 0 ? Float.NaN : WAY_DEG[w];
    }
    /** The engine's way index (ConvertGuidance::convertDirectionToDirectionIndex): 0 ahead, 1 slight right, 2 right,
     *  3 sharp right, 4 U-turn, 5 sharp left, 6 left, 7 slight left, 8 U-turn on the right. */
    private static final float[] WAY_DEG = {0, 45, 90, 135, -180, -135, -90, -45, 180};
    /** Image number -> way, from every table setLaneItemImageID reads (one way, two on the left side, ahead / right
     *  side, both sides; [way][k] rows) and its 0x29 / 6 fix-up for two U-turn-like parts. Every number has one way. */
    private static final int[] WAY = new int[0x3a];
    static {
        java.util.Arrays.fill(WAY, -1);
        int[][] rows = {
            {0x01, 0x09, 0x10, 0x16, 0x25, 0x2a, 0x2f},                    // ahead
            {0x02, 0x13, 0x15, 0x17, 0x21, 0x2b, 0x34},                    // slight right
            {0x03, 0x12, 0x14, 0x18, 0x20, 0x2c, 0x35},                    // right
            {0x04, 0x11, 0x19, 0x2d, 0x36},                                // sharp right
            {0x05, 0x0a, 0x1a, 0x29, 0x33, 0x38},                          // U-turn
            {0x06, 0x0b, 0x1b, 0x28, 0x32},                                // sharp left
            {0x07, 0x0c, 0x0e, 0x1c, 0x1f, 0x27, 0x31},                    // left
            {0x08, 0x0d, 0x0f, 0x1d, 0x1e, 0x26, 0x30},                    // slight left
            {0x22, 0x23, 0x24, 0x37, 0x39}};                               // U-turn on the right
        for (int w = 0; w < rows.length; w++) for (int n : rows[w]) WAY[n] = w;
    }

    /** True when an icon is there but not a number the engine's tables give (logged, drawn as nothing). */
    public boolean odd() {
        for (int i = 0; i < count; i++) for (int k = 0; k < 3; k++) if (icons[i][k] > 0 && Float.isNaN(angle(icons[i][k]))) return true;
        return false;
    }

    /** Lane by lane for the VnNavi log: "5 lanes L1 R1 | 1a/3 19/3 | 01/3 | ..." (icon hex / possibility, ? = not in the tables). */
    public String raw() {
        StringBuilder b = new StringBuilder().append(count).append(" lanes L").append(leftPocket).append(" R").append(rightPocket);
        for (int i = 0; i < count; i++) {
            b.append(" |");
            for (int k = 0; k < 3; k++) {
                int ic = icons[i][k];
                if (ic < 0) continue;
                b.append(' ').append(Integer.toHexString(0x100 | ic).substring(1)).append('/').append(poss[i][k]);
                if (Float.isNaN(angle(ic))) b.append('?');
            }
        }
        if (bus != 0) b.append(" bus ").append(Integer.toHexString(bus));
        if (skip != 0) b.append(" skip ").append(Integer.toHexString(skip));
        return b.toString();
    }

    /** "2,3" (lanes to take, 1-based from the left); empty when none. */
    public String takeText() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < count; i++) if (take(i)) b.append(b.length() > 0 ? "," : "").append(i + 1);
        return b.toString();
    }
}
