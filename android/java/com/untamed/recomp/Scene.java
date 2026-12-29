package com.untamed.recomp;

import android.animation.ValueAnimator;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.Log;
import java.util.Random;

/**
 * The moving picture of the main screen: the same shot of the bike, the ATV and the buggy with their lights on, off and
 * full, faded into each other for one vehicle at a time, with dust and grit in the wind and hot air over the hills. The
 * graphics chip does all of it in one pass over the screen. The pictures are made by scripts/make-motion.py, where the
 * numbers of the cut-outs come from.
 */
final class Scene {
    /** How long the vehicles take to appear on the empty ridge, once each time the app starts. */
    private static final float ENTRY = 3.2f;
    private static boolean isEntered;

    private static final String CODE = ""
            + "uniform shader dusk; uniform shader off; uniform shader full; uniform shader bare; uniform shader dust; uniform shader grit;"
            + "uniform float2 size; uniform float time; uniform float3 glow; uniform float3 beam; uniform float flame; uniform float present;"
            + "uniform float2 drift; uniform float2 blowNear; uniform float2 blowFar;"
            + "half4 main(float2 at) {"
            // The same cut as the still picture: what does not fit is lost at the top and left. Then a slow breath of the camera.
            + "  float scale = max(size.x / 1920.0, size.y / 1080.0);"
            + "  float2 p = float2(1920.0, 1080.0) - (size - at) / scale;"
            + "  float2 mid = float2(1500.0, 560.0);"
            + "  p = mid + (p - mid) / (1.012 + 0.008 * sin(time * 0.21)) + float2(2.5 * sin(time * 0.16), 1.2 * sin(time * 0.27));"
            // Hot air over the far hills.
            + "  float heat = smoothstep(330.0, 400.0, p.y) * (1.0 - smoothstep(450.0, 520.0, p.y)) * smoothstep(860.0, 1000.0, p.x);"
            + "  float2 q = p + float2(heat * (0.9 * sin(p.y * 0.31 - time * 3.7) + 0.6 * sin(p.y * 0.17 + time * 2.3 + p.x * 0.02)), 0.0);"
            + "  half3 c = dusk.eval(q).rgb;"
            + "  float2 r = q - float2(800.0, 240.0);"
            + "  float within = smoothstep(3.0, 30.0, r.x) * smoothstep(3.0, 20.0, r.y) * smoothstep(3.0, 30.0, 660.0 - r.y);"
            // Whose lamps are near: the bike's, the ATV's, the buggy's.
            + "  float bike = 1.0 - smoothstep(1330.0, 1430.0, p.x);"
            + "  float buggy = (1.0 - bike) * (1.0 - smoothstep(412.0, 440.0, p.y)) * smoothstep(1560.0, 1640.0, p.x);"
            + "  float3 whose = float3(bike, 1.0 - bike - buggy, buggy);"
            + "  c = mix(c, off.eval(r).rgb, half(within * (1.0 - dot(whose, glow))));"
            // The flame comes and goes apart from the bike's tail light.
            + "  float2 e = (p - float2(1120.0, 405.0)) * float2(1.0, 2.1);"
            + "  float pipe = 1.0 - smoothstep(44.0, 66.0, length(e));"
            + "  c = mix(c, full.eval(r).rgb, half(within * mix(dot(whose, beam), flame, pipe)));"
            + "  if (present < 1.0) { c = mix(c, bare.eval(r).rgb, half(within * (1.0 - present))); }"
            // The low sun swells a little, and lights the dust near it.
            + "  float sun = exp(-distance(p, float2(1888.0, 386.0)) / 260.0);"
            + "  c += half3(1.0, 0.62, 0.24) * half(sun * (0.05 + 0.03 * sin(time * 0.6))) * (half3(1.0) - c);"
            // Two layers of dust over the ground. They reach over the edge into the dark at the left.
            + "  float2 s = float2(p.x * 0.60, (p.y - 700.0) * 0.62 + 128.0 + 9.0 * sin(p.x * 0.005 + time * 0.42));"
            + "  float2 t = float2(p.x * 0.37 + 500.0, (p.y - 610.0) * 0.44 + 128.0 + 13.0 * sin(p.x * 0.004 - time * 0.30));"
            + "  float haze = dust.eval(s + float2(drift.x, 0.0)).r * 0.75 + dust.eval(t + float2(drift.y, 0.0)).r * 0.70;"
            + "  haze *= smoothstep(520.0, 1000.0, p.x) * (0.45 + 0.55 * smoothstep(0.0, 0.7, sun + 0.35));"
            + "  float tail = (1.0 - smoothstep(20.0, 260.0, distance(p, float2(1090.0, 372.0)))) * beam.x * present;"
            + "  float head = (1.0 - smoothstep(20.0, 230.0, distance(p, float2(1575.0, 500.0)))) * (0.35 * glow.y + beam.y) * present;"
            + "  half3 tint = half3(0.80, 0.50, 0.24) + half3(0.4, -0.3, -0.15) * half(tail) + half3(0.3, 0.42, 0.55) * half(min(head, 1.0));"
            + "  c += half(haze) * tint * (half3(1.0) - c) * 0.85;"
            // Grit near and far, bright where the sun or a lamp is behind it.
            + "  float bits = grit.eval(p * 0.667 + blowNear).r * 0.8 + grit.eval(p * 1.25 + blowFar).r * 0.6;"
            + "  c += half(bits * (0.20 + 0.9 * sun + 0.5 * min(head, 1.0)) * smoothstep(640.0, 1080.0, p.x) * smoothstep(120.0, 420.0, p.y)) * half3(1.0, 0.78, 0.46);"
            + "  return half4(clamp(c, half3(0.0), half3(1.0)), 1.0);"
            + "}";

    private final Paint paint = new Paint();
    private final RuntimeShader shader;
    private final Random random = new Random();
    /** Set by the first drawing, and a little later still when there is an entry, as the system fades its start screen away over that. */
    private long started;
    private final boolean isEntering = !isEntered;
    /** When the bike's engine next pops, and when it last did. */
    private float revsAt = 8;
    private float revvedAt = -100;
    private float revsFor = 0.4f;
    /** All three at once, as when the player presses Play. */
    private boolean isStart;
    /** When the ATV or the buggy next flashes its lamps. */
    private float flashesAt = 13;
    private boolean isQuad = true;

    private Scene(Resources resources, Bitmap dusk) {
        shader = new RuntimeShader(CODE);
        set("dusk", dusk, false);
        set("off", read(resources, R.drawable.dusk_off), false);
        set("full", read(resources, R.drawable.dusk_full), false);
        set("bare", read(resources, R.drawable.dusk_bare), false);
        set("dust", read(resources, R.drawable.dust), true);
        set("grit", read(resources, R.drawable.grit), true);
        paint.setShader(shader);
        isEntered = true;
    }

    /** Null when the player or the system wants no motion, or when this device can't do it. The still picture is there then. */
    static Scene open(Resources resources, Bitmap dusk, boolean isWanted) {
        if (!isWanted || !ValueAnimator.areAnimatorsEnabled()) {
            return null;
        }
        try {
            return new Scene(resources, dusk);
        } catch (RuntimeException e) {
            Log.w("untamed", "no moving picture", e);
            return null;
        }
    }

    private static Bitmap read(Resources resources, int what) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inScaled = false;
        return BitmapFactory.decodeResource(resources, what, options);
    }

    private void set(String name, Bitmap picture, boolean repeats) {
        Shader.TileMode mode = repeats ? Shader.TileMode.REPEAT : Shader.TileMode.CLAMP;
        // The dust repeats to its sides only. Above and below it is black.
        BitmapShader input = new BitmapShader(picture, mode, name.equals("dust") ? Shader.TileMode.DECAL : mode);
        input.setFilterMode(BitmapShader.FILTER_MODE_LINEAR);
        shader.setInputShader(name, input);
    }

    /** Off we go: all lamps full and a flame from the exhaust. */
    void rev() {
        revvedAt = now();
        revsFor = 0.6f;
        isStart = true;
        revsAt = revvedAt + 9 + random.nextFloat() * 8;
    }

    private float now() {
        if (started == 0) {
            started = SystemClock.uptimeMillis() + (isEntering ? 350 : 0);
        }
        return Math.max(0, SystemClock.uptimeMillis() - started) / 1000f;
    }

    void draw(Canvas canvas, int width, int height) {
        float time = now();
        if (time > revsAt) {
            rev();
            isStart = false;
            revsFor = 0.25f + random.nextFloat() * 0.4f;
        }
        float since = time - revvedAt;
        float rev = smooth(since / 0.06f) * (1 - smooth((since - revsFor) / 0.3f));
        // Two pops, the second one smaller.
        float flame = Math.max(pop(since - 0.10f, 0.11f), 0.8f * pop(since - 0.32f, 0.08f)) * (0.8f + 0.2f * random.nextFloat());
        if (time > flashesAt + 0.6f) {
            flashesAt = time + 10 + random.nextFloat() * 9;
            isQuad = !isQuad;
        }
        float flash = Math.max(pop(time - flashesAt, 0.18f), pop(time - flashesAt - 0.28f, 0.24f));
        float start = isStart ? rev : 0;
        // The lamps tremble with their engines.
        float bike = 0.95f + 0.05f * (float) Math.sin(time * 33) * (float) Math.sin(time * 6.1);
        float quad = 0.97f + 0.03f * (float) Math.sin(time * 27 + 1) * (float) Math.sin(time * 5.3);
        float buggy = 0.96f + 0.04f * (float) Math.sin(time * 22 + 2) * (float) Math.sin(time * 4.7);
        float present = 1;
        if (isEntering && time < ENTRY) {
            // An empty ridge, the dark vehicles, then their lamps from the front to the back.
            present = smooth((time - 0.4f) / 0.8f);
            bike *= lit(time - 1.45f);
            quad *= lit(time - 1.95f);
            buggy *= lit(time - 2.45f);
        }
        shader.setFloatUniform("size", width, height);
        shader.setFloatUniform("time", time);
        shader.setFloatUniform("glow", bike, quad, buggy);
        shader.setFloatUniform("beam", rev, Math.max(start, isQuad ? flash : 0), Math.max(start, isQuad ? 0 : flash));
        shader.setFloatUniform("flame", flame);
        shader.setFloatUniform("present", present);
        // Kept within one length of the pictures that repeat, so that nothing gets coarse after hours.
        shader.setFloatUniform("drift", time * 52f % 1280, time * 30f % 1280);
        shader.setFloatUniform("blowNear", time * 330f % 1280, -(time * 26f) % 720);
        shader.setFloatUniform("blowFar", time * 210f % 1280, time * 14f % 720);
        canvas.drawRect(0, 0, width, height, paint);
    }

    /** A lamp that comes on with a stutter. */
    private static float lit(float since) {
        return since < 0 ? 0 : since < 0.07f ? 0.8f : since < 0.15f ? 0.1f : since < 0.21f ? 0.9f : since < 0.28f ? 0.3f : 1;
    }

    private static float smooth(float t) {
        float x = Math.max(0, Math.min(1, t));
        return x * x * (3 - 2 * x);
    }

    private static float pop(float since, float length) {
        return since < 0 || since > length ? 0 : (float) Math.sin(Math.PI * Math.sqrt(since / length));
    }
}
