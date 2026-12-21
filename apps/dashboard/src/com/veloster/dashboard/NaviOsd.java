package com.veloster.dashboard;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.SystemClock;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import com.veloster.vehicle.NaviSafety;
import com.veloster.vehicle.OsdArt;
import com.veloster.vehicle.OsdSkin;
import com.veloster.vehicle.VehicleDash;

/**
 * The navigation's OSD banners (speed cameras, guidance, warnings) shown on the dashboard instead of over it.
 *
 * Needs the patched OEM navigation (HKMC_Navi_ExSL with VnOsdBridge): it offers every OSD to this app with an
 * ordered broadcast and shows its own OSD only when nobody answers. The receiver is registered only while the
 * dashboard is on screen, so with the dashboard away (or this app not installed) the navigation behaves as before.
 * Each banner takes the look of the page on screen (OsdSkin): the navigation's own PNG as is on plain pages, in
 * pixels on Neon Drive, as phosphor on VFD / 레트로 and so on; text OSDs keep the OEM line breaks, warning style
 * and timeout. A tap closes the copy; for an image OSD the navigation is told, as for a touch on its own OSD. A drag
 * moves it instead and the place is kept for each screen (upstream ec5597a9; it used to close on the release).
 * The image and the text OSD are kept apart as the OEM keeps them (OsdSlots, upstream 54afa09): neither removes the
 * other, each ends on its own time, the newest open one shows.
 */
final class NaviOsd extends View {
    static final String ACTION_SHOW = "com.veloster.navi.OSD";
    static final String ACTION_HIDE = "com.veloster.navi.OSD_HIDE";
    static final String ACTION_USER_CLOSE = "com.veloster.navi.OSD_USER_CLOSE";
    static final String NAVI_PACKAGE = "com.mnsoft.navi";
    static final int RESULT_HANDLED = 1;

    /** Gap around the banner, and the extra gap from the top edge of the screen. */
    private static final int MARGIN = 8, TOP_GAP = 42;   // banner starts 50 px below the top edge
    private final OsdSlots slots = new OsdSlots();
    /** The one drawn now (OsdSlots.IMAGE / TEXT), its request, and the image slot's picture. */
    private int shown = OsdSlots.NONE;
    private NaviOsdRequest request;
    private Bitmap image, slotImage;
    private String[] lines = new String[0];
    private Bitmap art;
    /** 설정 → 내비 → 투명도, applied when the banner is drawn. */
    private final android.graphics.Paint fade = new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG);
    private int drawnAlpha = 255;
    private int artKey;
    private BroadcastReceiver receiver;
    private final Runnable expire = new Runnable() { public void run() { refresh(); } };

    /** Dragging: where the finger and the banner started; the saved place for the screen shown (-1: top centre). */
    private float downX, downY;
    private int startLeft, startTop, screen = -2, anchor = -1;
    private boolean touching, dragging;
    private final int slop;
    private final android.content.SharedPreferences prefs;

    private NaviOsd(Context c) {
        super(c);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        prefs = c.getSharedPreferences("pit_vehicle_ui", 0);
        setVisibility(GONE);
    }

    /** Top centre over everything the dashboard shows. */
    static NaviOsd attach(Activity a) {
        FrameLayout parent = (FrameLayout) a.findViewById(android.R.id.content);
        NaviOsd v = new NaviOsd(a);
        OsdArt.init(a);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        lp.topMargin = TOP_GAP;
        parent.addView(v, lp);
        return v;
    }

    /** On screen: take the navigation's OSDs. */
    void start() {
        if (receiver != null) return;
        receiver = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                if (ACTION_HIDE.equals(intent.getAction())) { clear(); return; }
                boolean handled;
                if (cameraImage(intent)) handled = VehicleDash.naviOsd ? chipHasCamera() || cameraDuplicate() || showCamera(intent) : cameraDuplicate();
                else handled = VehicleDash.naviOsd && show(intent);   // 설정 → 내비 알림 off: the navigation shows its own OSD
                if (handled && isOrderedBroadcast()) setResultCode(RESULT_HANDLED);
            }
        };
        IntentFilter f = new IntentFilter(ACTION_SHOW);
        f.addAction(ACTION_HIDE);
        try { getContext().registerReceiver(receiver, f); } catch (RuntimeException e) { receiver = null; }
    }

    /**
     * An image OSD that is most likely the camera announcement (NaviHud.cameraAnnounced: the engine draws camera and
     * turn OSDs as the same kind of PNG, so it is matched by timing with the patch v2 camera data). A connected PC gets
     * each one (NaviTrace), to check on a drive that only camera OSDs were taken. Upstream 42616f3.
     */
    private boolean cameraImage(Intent in) {
        if (!"image".equals(in.getStringExtra("kind"))) return false;
        NaviHud card = NaviHud.current;
        if (card == null || !card.cameraAnnounced()) return false;
        byte[] png = null;
        try { png = in.getByteArrayExtra("image"); } catch (RuntimeException ignored) {}
        if (NaviTrace.on()) {
            String name = new java.text.SimpleDateFormat("MMdd-HHmmss-SSS", java.util.Locale.US).format(new java.util.Date());
            NaviTrace.line(name + " OSD camera priority=" + in.getIntExtra("priority", 0) + " durationMs=" + in.getIntExtra("durationMs", 0) + " png=" + (png == null ? 0 : png.length));
            NaviTrace.png(name, png);
        }
        return true;
    }

    /** i30 PD: the page's header chip shows a camera now (PitRenderer, from the navigation's log): no banner as well. */
    private static boolean chipHasCamera() {
        int screen = VehicleDash.shownScreen();
        return screen >= 0 && screen != com.veloster.vehicle.ClusterPicker.CAR3D && screen != com.veloster.vehicle.ClusterPicker.NEON_DRIVE
            && com.veloster.vehicle.PitRenderer.tbtBand && com.veloster.vehicle.SpeedCam.current(SystemClock.elapsedRealtime()).on;
    }

    /** The camera already on the card (내 차) is not shown twice (neither copy nor OEM OSD). */
    private static boolean cameraDuplicate() {
        NaviHud card = NaviHud.current;
        return card != null && card.cameraShown();
    }

    /**
     * 내비 알림 on: the camera banner drawn from the data (OsdArt.cameraBanner) in the image OSD's place, with its time
     * and touch rules (OsdSlots). False (the OEM image as usual) when it cannot be drawn.
     */
    private boolean showCamera(Intent in) {
        Bitmap b = cameraBanner();
        if (b == null) return show(in);
        NaviOsdRequest r = NaviOsdRequest.of("image", null, 0, in.getIntExtra("durationMs", 3000), true);
        if (r == null) return show(in);
        slotImage = b;
        slotCamera = true;
        slots.put(r, SystemClock.elapsedRealtime());
        return refresh();
    }

    /** The image slot holds the camera banner drawn from the data (showCamera), and what it was drawn with. */
    private boolean slotCamera;
    private String cameraDrawn;

    private static String cameraNow(NaviSafety s) { return s.cameraText() + "/" + s.shownLimit(); }

    /** The camera banner from the card's latest data (null without a camera ahead). */
    private Bitmap cameraBanner() {
        NaviHud card = NaviHud.current;
        if (card == null) return null;
        try {
            NaviSafety s = card.safety();
            Bitmap b = OsdArt.cameraBanner(s, com.veloster.i18n.UiText.t(s.cameraKind()));
            cameraDrawn = cameraNow(s);
            return b;
        } catch (RuntimeException | OutOfMemoryError e) {
            return null;
        }
    }

    /** Away: the navigation shows its own OSDs again. */
    void stop() {
        if (receiver != null) {
            try { getContext().unregisterReceiver(receiver); } catch (RuntimeException ignored) {}
            receiver = null;
        }
        clear();
    }

    /** False when it cannot be shown here: the navigation then shows its own OSD. */
    boolean show(Intent in) {
        byte[] png = null;
        try { png = in.getByteArrayExtra("image"); } catch (RuntimeException ignored) {}
        NaviOsdRequest r = NaviOsdRequest.of(in.getStringExtra("kind"), in.getStringExtra("text"),
                in.getIntExtra("priority", 0), in.getIntExtra("durationMs", 3000), png != null && png.length > 0);
        if (r == null) return false;
        Bitmap b = null;
        if (r.image) {
            try { b = BitmapFactory.decodeByteArray(png, 0, png.length); } catch (RuntimeException | OutOfMemoryError e) { b = null; }
            if (b == null) return false;
        }
        if (r.image) { slotImage = b; slotCamera = false; }
        slots.put(r, SystemClock.elapsedRealtime());
        return refresh();
    }

    /** Shows the newest open OSD (OsdSlots), or nothing; schedules the next expiry. False when nothing could be drawn. */
    private boolean refresh() {
        long now = SystemClock.elapsedRealtime();
        shown = slots.current(now);
        removeCallbacks(expire);
        if (shown == OsdSlots.NONE) { clear(); return false; }
        request = slots.get(shown);
        image = shown == OsdSlots.IMAGE ? slotImage : null;
        lines = request.lines();
        long next = slots.next();
        if (next != Long.MAX_VALUE) postDelayed(expire, Math.max(1, next - now));
        render();
        if (art == null) { clear(); return false; }
        setVisibility(VISIBLE);
        bringToFront();
        removeCallbacks(watch);
        postDelayed(watch, 300);
        return true;
    }

    /** Both OSDs away (the navigation's hide, leaving the dashboard, the setting turned off). */
    void clear() {
        slots.clear();
        slotImage = null;
        slotCamera = false;
        shown = OsdSlots.NONE;
        removeCallbacks(expire);
        removeCallbacks(watch);
        art = null;
        request = null;
        image = null;
        lines = new String[0];
        touching = dragging = false;
        setVisibility(GONE);
    }

    /** Draws the banner in the look of the page on screen (OsdSkin / OsdArt). */
    private void render() {
        if (request == null) return;
        OsdSkin s = OsdArt.skinNow();
        View parent = (View) getParent();
        int max = (parent != null && parent.getWidth() > 0 ? parent.getWidth() : 800) - 2 * MARGIN;
        try {
            art = OsdArt.draw(s, image, lines, request.style, max);
        } catch (RuntimeException | OutOfMemoryError e) {
            art = null;
        }
        artKey = s.key();
        place();
        requestLayout();
        invalidate();
    }

    /** While shown: a page change redraws the banner in the new look, and it stays above full-screen pages. */
    private final Runnable watch = new Runnable() {
        public void run() {
            if (request == null) return;
            if (!VehicleDash.naviOsd) { clear(); return; }
            NaviHud card = NaviHud.current;
            if (slotCamera && shown == OsdSlots.IMAGE && card != null && !cameraNow(card.safety()).equals(cameraDrawn)) {   // the distance counts down
                Bitmap b = cameraBanner();
                if (b != null) { slotImage = image = b; render(); }
            }
            else if (OsdArt.skinNow().key() != artKey) render();
            else if (drawnAlpha != VehicleDash.naviAlphaValue()) invalidate();
            if (VehicleDash.shownScreen() != screen) place();
            ViewGroup parent = (ViewGroup) getParent();
            if (parent != null && parent.getChildAt(parent.getChildCount() - 1) != NaviOsd.this) bringToFront();
            postDelayed(this, 300);
        }
    };

    @Override protected void onMeasure(int ws, int hs) {
        Bitmap a = art;
        setMeasuredDimension(a == null ? 0 : a.getWidth() + 2 * MARGIN, a == null ? 0 : a.getHeight() + 2 * MARGIN);
    }

    @Override protected void onDraw(Canvas c) {
        Bitmap a = art;
        if (request != null && a != null) { fade.setAlpha(drawnAlpha = VehicleDash.naviAlphaValue()); c.drawBitmap(a, MARGIN, MARGIN, fade); }
    }

    /** The room the banner can move in: below the header bar (52 of 480), inside the screen. {right, top, bottom}. */
    private int[] room(int w, int h) {
        Bitmap a = art;
        int right = Math.max(0, w - (a == null ? 0 : a.getWidth() + 2 * MARGIN));
        int bottom = Math.max(0, h - (a == null ? 0 : a.getHeight() + 2 * MARGIN));
        return new int[] { right, Math.min(bottom, Math.round(52f * h / 480)), bottom };
    }

    /** Saved place for the screen shown (a fraction of the room, so a bigger banner keeps its edge), else top centre. */
    private void place() {
        View parent = (View) getParent();
        if (parent == null || art == null || dragging) return;
        int now = VehicleDash.shownScreen();
        if (now != screen) { screen = now; anchor = prefs.getInt("osd_anchor_" + screen, -1); }
        int w = parent.getWidth(), h = parent.getHeight();
        if (anchor < 0 || w <= 0 || h <= 0) { moveTo(Gravity.TOP | Gravity.CENTER_HORIZONTAL, 0, TOP_GAP); return; }
        int[] r = room(w, h);
        moveTo(Gravity.TOP | Gravity.LEFT, Math.round(anchor / 1001 * r[0] / 1000f), r[1] + Math.round(anchor % 1001 * (r[2] - r[1]) / 1000f));
    }

    private void moveTo(int gravity, int left, int top) {
        FrameLayout.LayoutParams f = (FrameLayout.LayoutParams) getLayoutParams();
        if (f == null || f.gravity == gravity && f.leftMargin == left && f.topMargin == top) return;
        f.gravity = gravity;
        f.leftMargin = left;
        f.topMargin = top;
        setLayoutParams(f);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (request == null || art == null) return false;
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            downX = e.getRawX();
            downY = e.getRawY();
            startLeft = getLeft();
            startTop = getTop();
            touching = true;
            dragging = false;
            return true;
        }
        if (!touching) return true;
        if (action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_POINTER_DOWN) {
            touching = dragging = false;
            place();
            return true;
        }
        float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
        if (dx * dx + dy * dy > slop * slop) dragging = true;
        View parent = (View) getParent();
        if (dragging && parent != null && parent.getWidth() > 0) {
            int[] r = room(parent.getWidth(), parent.getHeight());
            int x = Math.max(0, Math.min(r[0], startLeft + Math.round(dx)));
            int y = Math.max(r[1], Math.min(r[2], startTop + Math.round(dy)));
            moveTo(Gravity.TOP | Gravity.LEFT, x, y);
            if (action == MotionEvent.ACTION_UP) {
                touching = dragging = false;
                int ax = r[0] == 0 ? 1000 : Math.round(1000f * x / r[0]);
                int ay = r[2] == r[1] ? 1000 : Math.round(1000f * (y - r[1]) / (r[2] - r[1]));
                anchor = ax * 1001 + ay;
                screen = VehicleDash.shownScreen();
                prefs.edit().putInt("osd_anchor_" + screen, anchor).apply();
            }
            return true;
        }
        if (action == MotionEvent.ACTION_UP) {
            touching = false;
            // as the OEM: a touch closes the text OSD, and the image OSD (always timed) telling the engine; the other stays
            if (request.image) {
                Intent i = new Intent(ACTION_USER_CLOSE);
                i.setPackage(NAVI_PACKAGE);
                try { getContext().sendBroadcast(i); } catch (RuntimeException ignored) {}
                slotImage = null;
            }
            slots.close(shown);
            refresh();
        }
        return true;
    }
}
