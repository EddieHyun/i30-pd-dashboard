package com.veloster.dashboard;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import com.veloster.vehicle.ClusterPicker;
import com.veloster.vehicle.NaviTurn;
import com.veloster.vehicle.OsdArt;
import com.veloster.vehicle.OsdSkin;
import com.veloster.vehicle.PitRenderer;
import com.veloster.vehicle.Tbt;
import com.veloster.vehicle.VehicleDash;

/**
 * 설정 → 내비 → 회전 (HUD): the next turn and its distance as a card over 내 차 (bottom right) and 네온 드라이브; the
 * other pages show it in their header (PitRenderer chip and band). Before 2026-11-30 it was on every page, bottom right
 * (Neon Drive: its rally pace note, top centre). i30 PD port of upstream's NaviTurnCard (32729a1 67b640f 0e8a0be): the
 * values come from our Tbt (the cluster service's dump, TbtReader), not the patched navigation's broadcasts, so it
 * needs no patch. While it shows, the 길안내 띠 stays down (PitRenderer.hudShowing). A tap hides it until the next turn.
 * A bitmap drawn only when the turn, distance or look changes; the view blits it.
 */
final class NaviHud extends View {
    private static final int MARGIN = 8, POLL_MS = 500;
    /** Neon Drive: the pace note only from this close to the turn (upstream 54afa09). */
    static final int RALLY_NEAR_M = 300;
    private Bitmap art;
    private String key = "", hiddenFor;
    private boolean started;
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
        OsdArt.init(a);
        parent.addView(v, v.corner);
        return v;
    }

    void start() { if (!started) { started = true; post(tick); } }

    void stop() { started = false; removeCallbacks(tick); hide(); }

    private void hide() { art = null; key = ""; PitRenderer.hudShowing = false; setVisibility(GONE); }

    private final Runnable tick = new Runnable() {
        public void run() {
            if (!started) return;
            update();
            postDelayed(this, POLL_MS);
        }
    };

    private void update() {
        Tbt.State s = Tbt.current(SystemClock.elapsedRealtime());
        NaviTurn t = VehicleDash.naviHud && !VehicleDash.settingsOpen() ? NaviTurn.ofTbt(s) : null;
        if (t == null || !t.active()) { if (t == null && !s.maneuver) hiddenFor = null; hide(); return; }
        if (s.label.equals(hiddenFor)) { hide(); return; }   // tapped away: back at the next turn
        hiddenFor = null;
        int screen = VehicleDash.shownScreen();
        // 2026-11-30: the dashboard pages show the turn in their header (PitRenderer's chip, the band from 300 m): the card
        // only over the full-screen views without a header, where it covered nothing (it hid the race tab's steering panel)
        if (screen != ClusterPicker.NEON_DRIVE && screen != ClusterPicker.CAR3D) { hide(); return; }
        OsdSkin skin = OsdArt.skinNow();
        boolean rally = screen == ClusterPicker.NEON_DRIVE;
        if (rally && !(s.metres <= RALLY_NEAR_M)) { hide(); return; }   // NaN (no distance) too
        String k = skin.key() + "|" + rally + "|" + t.code + "|" + t.angle + "|" + t.distanceText() + "|" + s.label;
        if (!k.equals(key)) {
            try { art = rally ? OsdArt.turnRally(skin, t, 360) : OsdArt.turn(skin, t, com.veloster.i18n.UiText.t(s.label), 360); }
            catch (RuntimeException | OutOfMemoryError e) { art = null; }
            key = art == null ? "" : k;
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
        if (e.getAction() == MotionEvent.ACTION_UP) { hiddenFor = Tbt.current(SystemClock.elapsedRealtime()).label; hide(); }
        return true;
    }
}
