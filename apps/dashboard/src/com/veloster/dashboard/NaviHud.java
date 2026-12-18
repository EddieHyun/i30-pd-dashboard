package com.veloster.dashboard;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import com.veloster.i18n.UiText;
import com.veloster.vehicle.ClusterPicker;
import com.veloster.vehicle.NaviLanes;
import com.veloster.vehicle.NaviSafety;
import com.veloster.vehicle.NaviTurn;
import com.veloster.vehicle.OsdArt;
import com.veloster.vehicle.OsdSkin;
import com.veloster.vehicle.PitRenderer;
import com.veloster.vehicle.RoadAhead;
import com.veloster.vehicle.Tbt;
import com.veloster.vehicle.VehicleDash;

/**
 * 설정 → 내비 → 안내 카드 (key navi_hud, default off): the next turn, lanes, the road ahead and the speed limit as one
 * card in the bottom-right corner of every dashboard page (OsdArt.guide, in the page's look); on 네온 드라이브 its rally
 * pace note at the top centre from 300 m. While it shows, the 길안내 띠 stays down (PitRenderer.hudShowing). A tap hides
 * the turn until the next one.
 *
 * i30 PD merge of our Tbt card with upstream's NaviTurnCard (7b342f2 42616f3 4246592): the turn comes from the patched
 * navigation's cluster messages (VnOsdBridge, com.veloster.navi.CLUSTER) when they come, else from our Tbt (the cluster
 * service's dump, no patch needed). Lanes, the road mini map (설정 → 앞길 지도), the limit and cameras
 * (설정 → 제한속도 · 카메라) come only with patch v2. The pages with a header show the camera in their chip (SpeedCam,
 * the navigation's log): there the card leaves the camera out, so one camera is never shown twice.
 */
final class NaviHud extends View {
    static final String ACTION_CLUSTER = "com.veloster.navi.CLUSTER";
    static final String ACTION_RAW = "com.veloster.navi.RAW";
    /** Asks the patched navigation to send its latest guidance again (it sends values only when they change). */
    static final String ACTION_CLUSTER_REQUEST = "com.veloster.navi.CLUSTER_REQUEST";
    private static final int MARGIN = 8, POLL_MS = 500;
    /** Neon Drive: the pace note only from this close to the turn (upstream 54afa09). */
    static final int RALLY_NEAR_M = 300;
    /** An OSD image this soon after camera data is the camera's (cameraAnnounced), unless a turn is this near. */
    static final long CAMERA_FRESH_MS = 3000L;
    static final int TURN_NEAR_M = 1000;
    /** No guidance message for this long (stopped at a light is fine): the patch's turn and lanes are old. */
    private static final long STALE_MS = 10 * 60 * 1000L;
    /** Distance 0 (the turn is here or passed): the patch's turn goes after this, the navigation may send nothing more. */
    private static final long ZERO_HOLD_MS = 3000;
    /** Cameras and curve / merge warnings stay this long after the last message. */
    private static final long WARN_MS = 15 * 1000L;

    /** The card, for NaviOsd's camera checks. */
    static NaviHud current;

    private Bitmap art;
    private String key = "";
    private boolean started, drewCamera;
    private int dismissedCode = -1, shownCode = -1;
    // the patched navigation's messages (none without the patch)
    private NaviTurn turn;
    private String name;
    private long lastUpdate, zeroSince, lanesAt;
    private NaviLanes lanes;
    private final NaviSafety safety = new NaviSafety();
    private BroadcastReceiver receiver;
    /** Neon Drive: the pace note sits under the alert while one shows (upstream NaviTurnCard.follow). */
    private NaviOsd osd;
    void follow(NaviOsd o) { osd = o; }
    private final Paint fade = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final FrameLayout.LayoutParams corner = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.RIGHT),
        top = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);

    private NaviHud(Context c) { super(c); setVisibility(GONE); corner.bottomMargin = 6; corner.rightMargin = 6; top.topMargin = 50; }

    static NaviHud attach(Activity a) {
        FrameLayout parent = (FrameLayout) a.findViewById(android.R.id.content);
        NaviHud v = new NaviHud(a);
        current = v;
        OsdArt.init(a);
        parent.addView(v, v.corner);
        return v;
    }

    /** On screen: listen to the patched navigation (also with the card off: NaviOsd's camera banner needs the data). */
    void start() {
        if (started) return;
        started = true;
        receiver = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent in) { take(in); }
        };
        IntentFilter f = new IntentFilter(ACTION_CLUSTER);
        f.addAction(ACTION_RAW);
        try { getContext().registerReceiver(receiver, f); } catch (RuntimeException e) { receiver = null; }
        try {
            Intent ask = new Intent(ACTION_CLUSTER_REQUEST);
            ask.setPackage(NaviOsd.NAVI_PACKAGE);
            getContext().sendBroadcast(ask);
        } catch (RuntimeException ignored) {}
        post(tick);
    }

    void stop() {
        started = false;
        removeCallbacks(tick);
        if (receiver != null) {
            try { getContext().unregisterReceiver(receiver); } catch (RuntimeException ignored) {}
            receiver = null;
        }
        hide();   // the last messages stay known for the next visit
        PitRenderer.naviLanes = null; PitRenderer.naviLimit = 0;
    }

    private void hide() { art = null; key = ""; drewCamera = false; PitRenderer.hudShowing = false; setVisibility(GONE); }

    private final Runnable tick = new Runnable() {
        public void run() {
            if (!started) return;
            update();
            postDelayed(this, POLL_MS);
        }
    };

    /** One message from the patched navigation (upstream NaviTurnCard.take); drawn at the next tick. */
    private void take(Intent in) {
        record(in);
        long now = SystemClock.elapsedRealtime();
        if (ACTION_RAW.equals(in.getAction())) {   // the ADAS horizon (patch v2): the road ahead
            if ("A".equals(in.getStringExtra("src"))) RoadAhead.shared().adas(in.getIntExtra("type", -1), in.getByteArrayExtra("data"), now);
            return;
        }
        if (!in.hasExtra("fn") && in.hasExtra("type"))
            RoadAhead.shared().cluster(in.getIntExtra("type", -1), in.getIntArrayExtra("ints"), in.getByteArrayExtra("bytes"), now);
        NaviTurn t;
        if (in.hasExtra("fn")) {
            if (in.getIntExtra("fn", 0) != 0x4e) return;
            t = NaviTurn.fromIl(in.getByteArrayExtra("data"));
        } else {
            int type = in.getIntExtra("type", -1);
            int[] w = in.getIntArrayExtra("ints");
            if (type == 6127) { lanes = NaviLanes.from(in.getByteArrayExtra("bytes")); lanesAt = now; return; }
            if (type == 1) { safety.trap(w, now); return; }
            if (type == 4) { safety.camera(w, now); return; }
            if (type == 40) { safety.road(w, now); return; }
            if (type == 100) { String n = in.getStringExtra("name"); name = n == null || n.trim().length() == 0 ? null : n.trim(); lastUpdate = now; return; }
            if (type != 0) return;
            t = NaviTurn.fromInts(w);
        }
        if (t == null) return;
        if (turn != null && t.code != turn.code) name = null;   // the name comes with its turn
        turn = t;
        lastUpdate = now;
        boolean zero = t.distanceInt == 0 && (t.distanceDecimal == 0 || t.distanceDecimal == 15);
        if (!zero) zeroSince = 0;
        else if (zeroSince == 0) zeroSince = now;
    }

    /** The patch's turn while fresh, else null (then Tbt's). */
    private NaviTurn patchTurn(long now) {
        if (turn == null || now - lastUpdate >= STALE_MS || zeroSince > 0 && now - zeroSince > ZERO_HOLD_MS) return null;
        return turn;
    }

    /** The next turn's distance in metres (NaN for none), from the patch or Tbt. */
    private float metres(NaviTurn pt, Tbt.State s) {
        if (pt == null) return s.maneuver ? s.metres : Float.NaN;
        switch (pt.unit) {
            case NaviTurn.KM: return pt.distanceInt * 1000 + pt.distanceDecimal * 100;
            case NaviTurn.MI: return (pt.distanceInt + pt.distanceDecimal / 10f) * 1609.3f;
            case NaviTurn.FT: return pt.distanceInt * 0.3048f;
            default: return pt.distanceInt;
        }
    }

    /** The engine's lane guidance (6127) until it clears it, else the lane count of the road the car is on (patch v2). */
    private NaviLanes lanesNow(long now) {
        if (lanes != null && now - lanesAt < STALE_MS) return lanes;
        return NaviLanes.plain(RoadAhead.shared().lanesHere(now));
    }

    private static boolean header(int screen) { return screen != ClusterPicker.CAR3D && screen != ClusterPicker.NEON_DRIVE; }

    /** The same data without the camera: the limit sign and the warnings stay (pages whose header chip has the camera). */
    private static NaviSafety noCamera(NaviSafety a) {
        NaviSafety b = new NaviSafety();
        b.fixedSpeed = a.fixedSpeed; b.mobileSpeed = a.mobileSpeed; b.redLightSpeed = a.redLightSpeed; b.overSpeed = a.overSpeed;
        b.curve = a.curve; b.merge = a.merge; b.limit = a.limit; b.limitInfo = a.limitInfo; b.warningZone = a.warningZone;
        b.nonSpeed = a.nonSpeed; b.roadLimit = a.roadLimit; b.trapAt = a.trapAt; b.camAt = a.camAt; b.roadAt = a.roadAt;
        b.camDistance = -1;
        return b;
    }

    private void update() {
        long now = SystemClock.elapsedRealtime();
        int screen = VehicleDash.shownScreen();
        // 상단 바 안내 (owner 12-11): the header chip shows the engine's lanes and the road's limit (PitRenderer.chipText)
        PitRenderer.naviLanes = lanes != null && now - lanesAt < STALE_MS ? lanes : null;
        PitRenderer.naviLimit = now - safety.roadAt < STALE_MS || now - safety.trapAt < WARN_MS ? noCamera(safety).shownLimit() : 0;
        // the card only where no header is (내 차 3D bottom right, 네온 드라이브's pace note): the pages with one have the chip
        if (!VehicleDash.naviHud || screen < 0 || VehicleDash.settingsOpen() || header(screen)) { hide(); return; }
        Tbt.State s = Tbt.current(now);
        NaviTurn pt = patchTurn(now);
        NaviTurn t = pt != null ? pt : NaviTurn.ofTbt(s);
        if (t != null && !t.active()) t = null;
        String label = t == null ? null : pt != null ? name : Tbt.toDest(s) ? UiText.t(Tbt.TO_DEST) + " · " + Tbt.etaText(s, System.currentTimeMillis()) : UiText.t(s.label);
        if (t == null) dismissedCode = -1;
        else if (t.code != shownCode) dismissedCode = -1;   // a new turn shows again after a tap
        shownCode = t == null ? -1 : t.code;
        if (t != null && t.code == dismissedCode) t = null;
        float m = metres(pt, s);
        OsdSkin skin = OsdArt.skinNow();
        boolean rally = screen == ClusterPicker.NEON_DRIVE;
        String k;
        NaviLanes laneRow = null;
        NaviSafety sf = null;
        String warn = null;
        boolean mini = false;
        if (rally) {   // Neon Drive: its pace note only
            if (t == null || !(m <= RALLY_NEAR_M)) { hide(); return; }   // NaN (no distance) too
            k = skin.key() + "|R|" + t.code + "|" + t.angle + "|" + t.distanceText();
        } else {
            laneRow = lanesNow(now);
            boolean guiding = t != null || laneRow != null;
            NaviSafety all = header(screen) ? noCamera(safety) : safety;
            boolean recent = now - Math.max(all.trapAt, all.camAt) < WARN_MS;
            boolean alone = recent && (all.cameraAhead() || all.warning() != null);   // a camera or warning shows on its own
            if (VehicleDash.naviSafety && (alone || guiding && all.shownLimit() > 0)) sf = all;
            if (VehicleDash.naviSafety && recent && all.warning() != null) warn = UiText.t(all.warning());
            mini = guiding && VehicleDash.naviMini && RoadAhead.shared().live(now);
            if (!guiding && sf == null) { hide(); return; }
            k = skin.key() + "|" + (t == null ? "" : t.code + "|" + t.angle + "|" + t.distanceText() + "|" + label)
                + "|" + (laneRow == null ? "" : laneRow == lanes ? "L" + lanesAt : "P" + laneRow.count)
                + "|" + (sf == null ? "" : sf.shownLimit() + "/" + sf.cameraText() + "/" + sf.cameraKind()) + "|" + warn
                + "|" + (mini ? now / POLL_MS : 0);   // the mini map follows the road every tick
        }
        if (!k.equals(key)) {
            View parent = (View) getParent();
            int width = parent != null && parent.getWidth() > 0 ? parent.getWidth() : 800;
            try {
                art = rally ? OsdArt.turnRally(skin, t, 360)
                    : OsdArt.guide(skin, t, label, laneRow, sf, warn, mini ? RoadAhead.shared() : null, now, Math.max(380, width / 2 - 2 * MARGIN));
            } catch (RuntimeException | OutOfMemoryError e) { art = null; }
            key = art == null ? "" : k;
            drewCamera = art != null && sf != null && sf.cameraAhead();
            requestLayout();
        }
        FrameLayout.LayoutParams want = rally ? top : corner;
        int below = osd != null && osd.getVisibility() == VISIBLE && osd.getHeight() > 0 ? osd.getTop() + osd.getHeight() - MARGIN : 50;
        if (rally && top.topMargin != below) { top.topMargin = below; setLayoutParams(top); }
        else if (getLayoutParams() != want) setLayoutParams(want);
        if (art == null) { hide(); return; }
        PitRenderer.hudShowing = true;
        if (getVisibility() != VISIBLE) setVisibility(VISIBLE);
        // over the full-screen views (내 차, 네온 드라이브); NaviOsd brings itself over this in turn
        android.view.ViewGroup parent = (android.view.ViewGroup) getParent();
        if (parent != null) { View last = parent.getChildAt(parent.getChildCount() - 1); if (last != this && !(last instanceof NaviOsd && last.getVisibility() == VISIBLE)) bringToFront(); }
        invalidate();
    }

    /**
     * An OEM image OSD now is most likely the camera announcement: camera data in the last CAMERA_FRESH_MS, and no turn
     * near that the card does not show (a turn OSD taken for a camera would be lost). Upstream 42616f3.
     */
    boolean cameraAnnounced() {
        long now = SystemClock.elapsedRealtime();
        if (!safety.cameraAhead() || now - Math.max(safety.trapAt, safety.camAt) > CAMERA_FRESH_MS) return false;
        int sc = VehicleDash.shownScreen();
        if (header(sc) ? PitRenderer.tbtBand : VehicleDash.naviHud && sc != ClusterPicker.NEON_DRIVE) return true;   // the turn is shown (header chip or card)
        NaviTurn pt = patchTurn(now);
        Tbt.State s = Tbt.current(now);
        if (pt == null && !s.maneuver) return true;
        float m = metres(pt, s);
        return !(m <= TURN_NEAR_M);
    }

    /** The card on screen draws the camera now (only over 내 차, the page without a header). */
    boolean cameraShown() { return cameraAnnounced() && drewCamera && getVisibility() == VISIBLE; }

    /** The camera / limit data, for NaviOsd's camera banner. */
    NaviSafety safety() { return safety; }

    /** Every message, raw, for a connected PC only (NaviTrace; never stored on the head unit). Upstream 7b342f2. */
    private static void record(Intent in) {
        if (!NaviTrace.on()) return;
        try {
            StringBuilder b = new StringBuilder(new java.text.SimpleDateFormat("MM-dd HH:mm:ss.SSS", java.util.Locale.US).format(new java.util.Date()));
            if (ACTION_RAW.equals(in.getAction())) {
                b.append(" RAW ").append(in.getStringExtra("src")).append(" 0x").append(Integer.toHexString(in.getIntExtra("type", 0)));
                hex(b.append(' '), in.getByteArrayExtra("data"));
                int[] w = in.getIntArrayExtra("ints");
                if (w != null) b.append(" i=").append(java.util.Arrays.toString(w));
            } else if (in.hasExtra("fn")) {
                hex(b.append(" IL 0x").append(Integer.toHexString(in.getIntExtra("fn", 0))).append(' '), in.getByteArrayExtra("data"));
            } else {
                b.append(" CD ").append(in.getIntExtra("type", -1)).append(' ').append(java.util.Arrays.toString(in.getIntArrayExtra("ints")));
                double[] dd = in.getDoubleArrayExtra("doubles");
                if (dd != null) b.append(" d=").append(java.util.Arrays.toString(dd));
                byte[] bb = in.getByteArrayExtra("bytes");
                if (bb != null) hex(b.append(" b="), bb);
                NaviLanes ln = in.getIntExtra("type", -1) == 6127 ? NaviLanes.from(bb) : null;   // lane by lane: icon hex / possibility, ? = not in the tables
                if (ln != null) b.append(" lanes=").append(ln.raw());
                String n = in.getStringExtra("name");
                if (n != null) b.append(" name=").append(n);
            }
            NaviTrace.line(b.toString());
        } catch (Exception ignored) {
            // a record is a convenience
        }
    }

    private static void hex(StringBuilder b, byte[] d) {
        if (d != null) for (byte x : d) b.append(Character.forDigit(x >> 4 & 15, 16)).append(Character.forDigit(x & 15, 16));
    }

    @Override protected void onMeasure(int ws, int hs) {
        Bitmap a = art;
        setMeasuredDimension(a == null ? 0 : a.getWidth() + 2 * MARGIN, a == null ? 0 : a.getHeight() + 2 * MARGIN);
    }

    @Override protected void onDraw(Canvas c) {
        Bitmap a = art;
        if (a != null) { fade.setAlpha(VehicleDash.naviAlphaValue()); c.drawBitmap(a, MARGIN, MARGIN, fade); }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (art == null) return false;
        if (e.getAction() == MotionEvent.ACTION_UP) { dismissedCode = shownCode; update(); }
        return true;
    }
}
