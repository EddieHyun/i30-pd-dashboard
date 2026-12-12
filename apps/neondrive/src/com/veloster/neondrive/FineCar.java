package com.veloster.neondrive;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LightingColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Typeface;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;

/**
 * 네온 드라이브's car at the phone's own pixels (owner 12-12: CarSprite's 3 px dots read blocky; a hand-drawn car did not
 * look like the i30). The 내 차 3D mesh (assets/car3d/i30n.bin, "hyundai i30 n" by amogusstrikesback2, CC BY 4.0) rendered
 * in Blender from the chase camera with pink and sky-blue rim lights (scripts/neon_car_render.py, neon_car_pack.py) for
 * each view angle 0, 4 .. 24 deg; the right-turn angles are those frames mirrored, the plate (not symmetric) is drawn on
 * top unmirrored. Per angle the assets hold the paint lit white, the rest of the car, and the tail, brake and turn lamps'
 * light. Baked once per paint: the paint tinted with CarPaint plus the rest, and the road reflection. Shared by every
 * FineCar (the page and its preview thread); never recycled, a replaced bitmap is left to the GC. Only the phone sets one
 * (PhoneNeon); the car's dashboard keeps CarSprite.
 */
public final class FineCar {
    public static final int FRAMES = 7, STEP = 4;
    /** The render's size on the road (owner 12-12: too big): 0.75 puts its 1.8 m inside the 3.6 m lane as the road's own
     *  projection draws it (RoadRenderer: F 1068 at the car's 15.3 m). The frames stay 3 px a logical px, so 4 at this size. */
    public static final float SCALE = 0.75f;
    /** Width the renderer sizes the ground shadow and light spill by (CarSprite's cell, 243 logical px), at SCALE. */
    public static final float SHADOW_W = 230f * SCALE;
    /** Lamp layers (drawLight). */
    public static final int TAIL = 0, BRAKE = 1, TURN = 2;
    /** Per frame, logical px from the anchor (the ground under the rear axle; + right, + down), car.txt's order: the body
     *  box, the three lamp layers' boxes, the lamp centres, exhaust tips, high-mount stop lamp, the plate's corners (top
     *  left, top right, bottom left, bottom right), the middle; then the reflection's depth (baked). */
    static final int BL = 0, BT = 1, BR = 2, BB = 3, LAYER = 4, LAMP_LX = 16, LAMP_LY = 17, LAMP_RX = 18, LAMP_RY = 19,
            PIPE_LX = 20, PIPE_LY = 21, PIPE_RX = 22, PIPE_RY = 23, STOP_X = 24, STOP_Y = 25, PLATE = 26, MID = 34, RFL_B = 35, N = 36;
    private static final String DIR = "neoncar/";

    private static AssetManager am;
    /** The app's assets (Board, before the first draw). */
    public static void assets(AssetManager a) { am = a; }

    // Shared: the frames' points and lamp light (once), the paint's bodies and reflections, the plate.
    private static float[][] sAt;
    private static Bitmap[][] sLamp;
    private static Bitmap[] sSheen;
    private static Bitmap[] sBody, sRefl;
    private static int sKey = Integer.MIN_VALUE;
    private static Bitmap sPlate;
    private static String sPlateText;
    private static boolean sFailed;

    private float[][] at;
    private Bitmap[][] lamp;
    private Bitmap[] sheen;
    private Bitmap[] body, refl;
    private Bitmap plate;

    /** Loads and bakes when the paint (key, CarPaint.body()) or the plate text changed. res is unused: the frames are
     *  3 px a logical px, scaled by the draw (a 20:9 portrait shows 3.9). */
    public void prepare(int key, int[] body4, String plateText, float res) {
        synchronized (FineCar.class) {
            if (sFailed || am == null) return;
            try {
                if (sAt == null) loadShared();
                if (key != sKey || sBody == null) { bakeBodies(body4[0]); sKey = key; }
                if (!plateText.equals(sPlateText)) { sPlate = bakePlate(plateText); sPlateText = plateText; }
            } catch (Exception | OutOfMemoryError e) {
                sFailed = true;   // ponytail: no car assets (a build without them) or no memory: the renderer keeps CarSprite
                android.util.Log.w("FineCar", "neon car", e);
                return;
            }
            at = sAt; lamp = sLamp; sheen = sSheen; body = sBody; refl = sRefl; plate = sPlate;
        }
    }

    public boolean ready() { return body != null; }

    // ---------------------------------------------------------------- drawing (each frame)
    private int cur;
    private boolean mir;
    /** Picks the frame for a view angle (deg; + = turning left, the left flank shows), like CarSprite.frameFor. */
    public void pick(float angle) {
        int i = Math.round(Math.abs(angle) / STEP);
        cur = Math.min(FRAMES - 1, i); mir = angle < 0 && cur > 0;
    }
    /** Point x of the picked frame (index LAMP_LX ...), mirrored for the right-turn angles (left and right swapped). */
    public float x(int i) {
        float[] a = at[cur];
        if (!mir) return a[i];
        int j = i == LAMP_LX ? LAMP_RX : i == LAMP_RX ? LAMP_LX : i == PIPE_LX ? PIPE_RX : i == PIPE_RX ? PIPE_LX : i;
        return -a[j];
    }
    public float y(int i) {
        float[] a = at[cur];
        if (!mir) return a[i];
        int j = i == LAMP_LY ? LAMP_RY : i == LAMP_RY ? LAMP_LY : i == PIPE_LY ? PIPE_RY : i == PIPE_RY ? PIPE_LY : i;
        return a[j];
    }
    public float top() { return at[cur][BT]; }
    public float bottom() { return at[cur][BB]; }

    private final RectF r = new RectF();
    /** The body at anchor (ax, ay). */
    public void drawBody(Canvas c, Paint p, float ax, float ay) { blit(c, p, body[cur], BL, ax, ay, 255); }
    /** A lamp layer's light (TAIL, BRAKE, TURN) at alpha; half 0 both sides, 2 the left only, 3 the right only. */
    public void drawLight(Canvas c, Paint p, float ax, float ay, int layer, float alpha, int half) {
        if (alpha <= 0.01f) return;
        int save = c.save();
        if (half != 0) {
            float mid = ax + x(MID);
            c.clipRect(half == 3 ? mid : -1e5f, -1e5f, half == 2 ? mid : 1e5f, 1e5f);
        }
        blit(c, p, lamp[cur][layer], LAYER + 4 * layer, ax, ay, (int) (255 * Math.min(1f, alpha)));
        c.restoreToCount(save);
    }
    /** A passing street lamp's glint (NeonRenderer.drawSheen): the sheen mask in the paint's colour at alpha, between
     *  y0 and y1 (logical px), on half 0 both sides, 2 the left, 3 the right. */
    public void drawSheen(Canvas c, Paint p, float ax, float ay, float y0, float y1, int rgb, float alpha, int half) {
        if (alpha <= 0.01f || y1 <= y0) return;
        int save = c.save();
        float mid = ax + x(MID);
        c.clipRect(half == 3 ? mid : -1e5f, y0, half == 2 ? mid : 1e5f, y1);
        p.setColor(0xff000000 | rgb);
        blit(c, p, sheen[cur], BL, ax, ay, (int) (255 * Math.min(1f, alpha)));
        c.restoreToCount(save);
    }
    /** The road's mirror image under the car (the ground at gy), at alpha. */
    public void drawReflection(Canvas c, Paint p, float ax, float gy, float alpha) {
        if (alpha <= 0.01f) return;
        float[] a = at[cur];
        int save = c.save();
        if (mir) c.scale(-1, 1, ax, 0);
        r.set(ax + a[BL], gy, ax + a[BR], gy + a[RFL_B]);
        p.setAlpha((int) (255 * alpha));
        c.drawBitmap(refl[cur], null, r, p);
        c.restoreToCount(save);
    }
    private final Matrix m = new Matrix();
    private final float[] src = new float[8], dst = new float[8];
    /** The plate (never mirrored) on the picked frame's plate face, fitted to its four corners. */
    public void drawPlate(Canvas c, Paint p, float ax, float ay) {
        float[] a = at[cur];
        for (int k = 0; k < 4; k++) {   // mirrored: x flipped, left and right corners swapped
            int s = mir ? k ^ 1 : k;
            dst[2 * k] = ax + (mir ? -a[PLATE + 2 * s] : a[PLATE + 2 * s]);
            dst[2 * k + 1] = ay + a[PLATE + 2 * s + 1];
        }
        int w = plate.getWidth(), h = plate.getHeight();
        src[0] = 0; src[1] = 0; src[2] = w; src[3] = 0; src[4] = 0; src[5] = h; src[6] = w; src[7] = h;
        m.setPolyToPoly(src, 0, dst, 0, 4);
        p.setAlpha(255);
        c.drawBitmap(plate, m, p);
    }
    private void blit(Canvas c, Paint p, Bitmap b, int box, float ax, float ay, int alpha) {
        float[] a = at[cur];
        int save = c.save();
        if (mir) c.scale(-1, 1, ax, 0);
        r.set(ax + a[box], ay + a[box + 1], ax + a[box + 2], ay + a[box + 3]);
        p.setAlpha(alpha);
        c.drawBitmap(b, null, r, p);
        c.restoreToCount(save);
    }

    // ---------------------------------------------------------------- loading and baking
    private static Bitmap png(String name) throws java.io.IOException {
        InputStream in = am.open(DIR + name);
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inScaled = false;
            Bitmap b = BitmapFactory.decodeStream(in, null, o);
            if (b == null) throw new java.io.IOException("decode " + name);
            return b;
        } finally { in.close(); }
    }
    private static String name(int f, String layer) { return (f * STEP < 10 ? "0" : "") + f * STEP + "_" + layer + ".webp"; }

    private static void loadShared() throws java.io.IOException {
        float[][] at = new float[FRAMES][];
        BufferedReader rd = new BufferedReader(new InputStreamReader(am.open(DIR + "car.txt"), "US-ASCII"));
        try {
            for (int f = 0; f < FRAMES; f++) {
                String[] v = rd.readLine().trim().split(" ");
                float[] a = new float[N];
                for (int i = 0; i < N - 1; i++) a[i] = Float.parseFloat(v[i + 1]) * SCALE;
                at[f] = a;
            }
        } finally { rd.close(); }
        Bitmap[][] lamp = new Bitmap[FRAMES][3];
        String[] names = {"tail", "brake", "turn"};
        Bitmap[] sheen = new Bitmap[FRAMES];
        for (int f = 0; f < FRAMES; f++) {
            for (int l = 0; l < 3; l++) lamp[f][l] = png(name(f, names[l]));
            Bitmap m = png(name(f, "sheen"));
            sheen[f] = m.extractAlpha();   // ALPHA_8: drawn in the paint's colour
            m.recycle();
        }
        sAt = at; sLamp = lamp; sSheen = sheen;
    }

    /** Per frame: the paint tinted (its lighting kept), the rest added over it (their edges share the coverage), and the
     *  reflection, the lower 45 % upside down at half size fading out. */
    private static void bakeBodies(int paint) throws java.io.IOException {
        Bitmap[] body = new Bitmap[FRAMES], refl = new Bitmap[FRAMES];
        Paint tint = new Paint(Paint.FILTER_BITMAP_FLAG), filter = new Paint(Paint.FILTER_BITMAP_FLAG), add = new Paint();
        int mul = 0;   // CarRenderer.setPaint's swatch x 0.82, so the lights do not wash it out
        for (int sh = 0; sh <= 16; sh += 8) mul |= Math.round(((paint >> sh) & 255) * 0.82f) << sh;
        tint.setColorFilter(new LightingColorFilter(mul, 0));
        add.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.ADD));
        for (int f = 0; f < FRAMES; f++) {
            Bitmap pt = png(name(f, "paint")), rest = png(name(f, "rest"));
            int w = pt.getWidth(), h = pt.getHeight();
            Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bm);
            c.drawBitmap(pt, 0, 0, tint);
            c.drawBitmap(rest, 0, 0, add);
            pt.recycle(); rest.recycle();
            float[] a = sAt[f];
            float res = w / (a[BR] - a[BL]);
            int rh = Math.max(1, Math.round(h * 0.45f / 2)), rw = Math.max(1, w / 2);
            Bitmap rb = Bitmap.createBitmap(rw, rh, Bitmap.Config.ARGB_8888);
            Canvas rc = new Canvas(rb);
            float ground = -a[BT] * res;   // the anchor's ground in the frame's px
            rc.scale(0.5f, -0.5f); rc.translate(0, -2 * ground);
            rc.drawBitmap(bm, 0, 0, filter);
            int[] px = new int[rw * rh];
            rb.getPixels(px, 0, rw, 0, 0, rw, rh);
            for (int y = 0; y < rh; y++) {
                float k = (1f - (float) y / rh); k *= k;
                for (int x = 0; x < rw; x++) { int v = px[y * rw + x]; px[y * rw + x] = ((int) ((v >>> 24) * k) << 24) | (v & 0xffffff); }
            }
            rb.setPixels(px, 0, rw, 0, 0, rw, rh);
            a[RFL_B] = rh * 2 / res;
            body[f] = bm; refl[f] = rb;
        }
        sBody = body; sRefl = refl;
    }

    private static Bitmap bakePlate(String text) {
        int w = 156, h = 38;   // a 0.52 x 0.125 m plate at 300 px a metre, fitted to each frame's corners
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        RectF o = new RectF(0, 0, w, h);
        Paint pp = new Paint(Paint.ANTI_ALIAS_FLAG);
        pp.setColor(0xff8a8f99); c.drawRoundRect(o, h * 0.14f, h * 0.14f, pp);
        o.set(h * 0.05f, h * 0.05f, w - h * 0.05f, h - h * 0.05f);
        pp.setColor(0xfff1f2f4); c.drawRoundRect(o, h * 0.11f, h * 0.11f, pp);
        pp.setColor(0xff1c2532); pp.setTypeface(Typeface.DEFAULT_BOLD); pp.setTextAlign(Paint.Align.CENTER);
        pp.setTextSize(h * 0.78f);
        float tw = pp.measureText(text);
        if (tw > w * 0.9f) pp.setTextScaleX(w * 0.9f / tw);
        c.drawText(text, w / 2f, h * 0.79f, pp);
        return b;
    }
}
