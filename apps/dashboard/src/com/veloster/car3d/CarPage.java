package com.veloster.car3d;

import android.content.Context;
import android.view.View;
import com.veloster.neondrive.DriveSignals;

/**
 * 내 차 as a page of the dashboard: its own full-screen view over the dashboard (like Neon Drive), fed by the
 * dashboard's signals (PdSignals on the i30 PD). The back button returns to the dashboard.
 */
public final class CarPage {
    private final CarView view;
    private boolean running;

    public CarPage(Context context, DriveSignals signals, Runnable onExit) {
        final Context ctx = context;
        view = new CarView(context, signals, true, new CarView.Host() {
            public float[] g() { return com.veloster.vehicle.VehicleDash.gSensor(); }
            public boolean plateButton() { return true; }
            public void plate(Runnable after) { com.veloster.vehicle.VehicleDash.plateDialog(ctx, true, after); }
        });
        view.setExit(onExit);
    }

    public View view() { return view; }

    /** Each visit opens with the dashboard's header strip for 4 s: a tap brings it back. */
    public void start() { if (running) return; running = true; view.resume(); view.showMenu(android.os.SystemClock.elapsedRealtime()); }

    /** The header strip shows over the 3D view now: the dashboard keeps its bitmap fresh (setStrip) only then. */
    public boolean menuShown() { return view.menuShown(android.os.SystemClock.elapsedRealtime()); }
    public void setStrip(android.graphics.Bitmap strip, int version) { view.setStrip(strip, version); }
    /** A touch on the strip (the dashboard took it) keeps it up. */
    public void keepMenu() { view.keepMenu(); }

    public void stop() { if (!running) return; running = false; view.pause(); view.clearTests(); }
}
