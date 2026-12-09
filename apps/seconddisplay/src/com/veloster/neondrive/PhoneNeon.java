package com.veloster.neondrive;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import com.veloster.vehicle.CarPaint;
import com.veloster.vehicle.Telemetry;

/** 네온 드라이브 on the phone: the dashboard page's own renderer and model (NeonView's frame without its view) drawn into
 *  the board's 800 x 480 picture, fed by the phone's Telemetry (PdSignals). No settings panel: HUD, clock, trip bar and
 *  track on, the time of day by the clock, the gear display by the car's gearbox, the car's colour (car_paint) and
 *  좁은 번호판 (plate_narrow). In this package for the renderer's package-private parts.
 *  ponytail: sunrise / sunset are Seoul's (the phone's location is not asked for); a location permission if it matters. */
public final class PhoneNeon {
    private final NeonRenderer renderer = new NeonRenderer();
    private final DriveModel model = new DriveModel();
    private PdSignals signals;
    private Telemetry of;
    private long last = -1, clockSecond = Long.MIN_VALUE, sunAt = Long.MIN_VALUE;
    private int paint = -1;
    private boolean h24 = true;
    private double nowMin, rise = Double.NaN, set = Double.NaN;

    /** One frame, w : h = 800 : 480. progress: the track's share played, -1 unknown; h24: the car's clock setting. */
    public void draw(Canvas c, int w, int h, Telemetry t, long now, boolean h24, String title, String artist, float progress, Bitmap art) {
        if (t != of) { of = t; signals = new PdSignals(t); }
        boolean dct = signals.transmission() == 1;
        renderer.setGearMode(dct ? NeonRenderer.GEARS_DCT : NeonRenderer.GEARS_MANUAL); model.setEightSpeed(dct);
        if (paint != CarPaint.index()) { paint = CarPaint.index(); renderer.setCar(CarSprite.i30(CarPaint.body())); }
        float dt = last < 0 || now < last ? 0f : (now - last) / 1000f;
        last = now;
        DriveModel.State s = model.update(signals, now, dt);
        renderer.setUi(0f, false, paint, false, Theme.MODE_AUTO);
        renderer.setMedia(title, artist, progress, art);
        long wall = System.currentTimeMillis();
        if (wall / 1000 != clockSecond || h24 != this.h24) {
            clockSecond = wall / 1000; this.h24 = h24;
            nowMin = renderer.setClockAt(true, h24, wall);
            if (sunAt == Long.MIN_VALUE || Math.abs(wall - sunAt) > 1800000) {
                sunAt = wall;
                double[] rs = SolarClock.sunriseSunset(wall, java.util.TimeZone.getDefault(), SolarClock.SEOUL_LAT, SolarClock.SEOUL_LON);
                rise = rs[0]; set = rs[1];
            }
        }
        renderer.setTheme(Theme.resolve(Theme.MODE_AUTO, nowMin, rise, set));
        renderer.draw(c, w, h, s);
    }
}
