package com.veloster.car3d;

/**
 * 내 차 inside the dashboard: when its header strip (clock, tabs, list, gear, home) shows over the 3D view. 4 s on each
 * visit and after a tap on the car; a touch on the strip or a button starts the 4 s again; a tap on the car while it shows
 * takes it and the test buttons away. Standalone (no dashboard, no strip) a tap shows / hides the test buttons only.
 */
public final class CarMenu {
    public static final long SHOW_MS = 4000;
    private boolean docked;
    private long until;

    public void dock(boolean on) { docked = on; if (!on) until = 0; }
    public boolean shown(long now) { return docked && now < until; }
    public void show(long now) { if (docked) until = now + SHOW_MS; }
    public void keep(long now) { if (shown(now)) until = now + SHOW_MS; }

    /** A tap on the car / empty screen (not a drag): the test buttons' new state. */
    public boolean tapEmpty(long now, boolean chips) {
        if (!docked) return !chips;
        if (shown(now)) { until = 0; return false; }
        until = now + SHOW_MS;
        return true;
    }
}
