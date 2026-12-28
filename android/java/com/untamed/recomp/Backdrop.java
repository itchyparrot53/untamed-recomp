package com.untamed.recomp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.widget.FrameLayout;
import java.util.Random;

/**
 * What every screen stands on, drawn here in the colours of the game. The main screen: steel with a hexagon mesh for the
 * words, a red shard, and dunes in golden dust with a vehicle in the air, another one each time the app starts. The
 * vehicles are our own (scripts/draw-vehicles.py). The other screens: steel, with the wallpaper of the player's disc in
 * it once there is one.
 */
final class Backdrop extends FrameLayout {
    private static final int[] VEHICLES = {R.drawable.vehicle_bike, R.drawable.vehicle_quad, R.drawable.vehicle_monster,
            R.drawable.vehicle_trophy, R.drawable.vehicle_rail, R.drawable.vehicle_racer};
    private static final int VEHICLE = VEHICLES[new Random().nextInt(VEHICLES.length)];
    /** The height of the red strip at the foot of the main screen, of the whole. */
    static final float STRIP = 0.1f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final boolean isScene;
    private Bitmap art;
    private Bitmap picture;

    /** @param isScene The desert, or else the wallpaper where there is one. */
    Backdrop(Context context, boolean isScene) {
        super(context);
        this.isScene = isScene;
        setWillNotDraw(false);
        loadArt();
    }

    /** Looks again for the picture of the disc. */
    void loadArt() {
        if (art == null && !isScene) {
            art = BitmapFactory.decodeFile(Prefs.wallpaper(getContext()).getPath());
            picture = null;
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int width = getWidth();
        int height = getHeight();
        if (picture == null || picture.getWidth() != width || picture.getHeight() != height) {
            picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            Canvas into = new Canvas(picture);
            if (isScene) {
                drawScene(into, width, height);
            } else {
                drawPage(into, width, height);
            }
        }
        canvas.drawBitmap(picture, 0, 0, null);
    }

    private void fill(Canvas canvas, Shader shader) {
        paint.setShader(shader);
        canvas.drawPaint(paint);
        paint.setShader(null);
    }

    /** Corners as parts of the screen: x, y, x, y, ... */
    private Path shape(int width, int height, float... corners) {
        Path path = new Path();
        for (int i = 0; i < corners.length; i += 2) {
            if (i == 0) {
                path.moveTo(corners[i] * width, corners[i + 1] * height);
            } else {
                path.lineTo(corners[i] * width, corners[i + 1] * height);
            }
        }
        path.close();
        return path;
    }

    private void shard(Canvas canvas, Path path, Shader shader) {
        paint.setColor(0xFF000000);
        paint.setShader(shader);
        canvas.drawPath(path, paint);
        paint.setShader(null);
    }

    private void shard(Canvas canvas, Path path, int color) {
        paint.setColor(color);
        canvas.drawPath(path, paint);
    }

    /** The hexagon mesh that the game puts on its steel. */
    private void drawMesh(Canvas canvas, Path within, int width, int height, float size, int color) {
        Path mesh = new Path();
        float across = size * 1.9f;
        float down = size * 1.65f;
        for (int row = 0; row * down < height + size; row++) {
            for (int column = 0; column * across < width + size; column++) {
                float x = column * across + (row % 2 == 1 ? across / 2 : 0);
                float y = row * down;
                for (int corner = 0; corner < 6; corner++) {
                    double angle = Math.PI / 3 * corner + Math.PI / 6;
                    float cx = x + size * 0.86f * (float) Math.cos(angle);
                    float cy = y + size * 0.86f * (float) Math.sin(angle);
                    if (corner == 0) {
                        mesh.moveTo(cx, cy);
                    } else {
                        mesh.lineTo(cx, cy);
                    }
                }
                mesh.close();
            }
        }
        canvas.save();
        canvas.clipPath(within);
        paint.setColor(color);
        canvas.drawPath(mesh, paint);
        canvas.restore();
    }

    private static LinearGradient down(float from, float to, int[] colors, float... stops) {
        return new LinearGradient(0, from, 0, to, colors, stops, Shader.TileMode.CLAMP);
    }

    private void drawPage(Canvas canvas, int width, int height) {
        Path all = shape(width, height, 0, 0, 1, 0, 1, 1, 0, 1);
        shard(canvas, all, new LinearGradient(0, 0, width, height, new int[] {0xFF333435, 0xFF1D1D1E, 0xFF0E0D0D},
                new float[] {0, 0.5f, 1}, Shader.TileMode.CLAMP));
        if (art != null) {
            ColorMatrix grey = new ColorMatrix();
            grey.setSaturation(0);
            paint.setColorFilter(new ColorMatrixColorFilter(grey));
            paint.setAlpha(120);
            float scale = Math.max(width / (float) art.getWidth(), height / (float) art.getHeight());
            Matrix place = new Matrix();
            place.setScale(scale, scale);
            place.postTranslate((width - art.getWidth() * scale) / 2, (height - art.getHeight() * scale) / 2);
            canvas.drawBitmap(art, place, paint);
            paint.setColorFilter(null);
            paint.setAlpha(255);
        }
        drawMesh(canvas, shape(width, height, 0, 0, 0.42f, 0, 0.2f, 1, 0, 1), width, height, height * 0.016f, 0x4D000000);
        shard(canvas, shape(width, height, 0.86f, 0, 0.95f, 0, 0.73f, 1, 0.64f, 1), 0x59780000);
        shard(canvas, shape(width, height, 0.965f, 0, 0.972f, 0, 0.752f, 1, 0.745f, 1), 0x33FFFFFF);
        // A red edge above, as the game's pages have one below.
        shard(canvas, shape(width, height, 0, 0, 1, 0, 1, 0.012f, 0, 0.012f),
                new LinearGradient(0, 0, width, 0, new int[] {Ui.RED, Ui.RED_DEEP, 0xFF460000}, null, Shader.TileMode.CLAMP));
        shard(canvas, shape(width, height, 0, 0.012f, 1, 0.012f, 1, 0.0155f, 0, 0.0155f), Ui.GOLD);
    }

    private void drawScene(Canvas canvas, int width, int height) {
        fill(canvas, down(0, height, new int[] {0xFF2B2724, 0xFF6B5230, 0xFFC08F3C, 0xFFF0CF7C, 0xFF8B6200}, 0, 0.35f, 0.62f, 0.8f, 1));
        fill(canvas, new RadialGradient(width * 0.8f, height * 0.56f, height * 0.62f, new int[] {0xEEFFF3CC, 0x99F6E08A, 0x00F6E08A},
                new float[] {0, 0.3f, 1}, Shader.TileMode.CLAMP));
        drawHills(canvas, width, height, 0.72f, 0.085f, 1.3f, 1, 0xFF8A6630);
        drawHills(canvas, width, height, 0.79f, 0.075f, 4.1f, 1, 0xFF553B1B);
        drawHills(canvas, width, height, 0.87f, 0.05f, 2.2f, 0.8f, 0xFF2A1C0E);
        drawRamp(canvas, width, height);
        drawJump(canvas, width, height);
        // The steel for the words, with its edge of red and chrome.
        shard(canvas, shape(width, height, 0.655f, 0, 0.735f, 0, 0.57f, 1, 0.5f, 1),
                down(0, height, new int[] {0xFFD3222A, Ui.RED_DEEP, 0xFF460000}, 0, 0.45f, 1));
        shard(canvas, shape(width, height, 0.735f, 0, 0.75f, 0, 0.585f, 1, 0.57f, 1),
                down(0, height, new int[] {0xFFE8E8E8, 0xFF8C8F91, 0xFF3A3B3C}, 0, 0.5f, 1));
        Path panel = shape(width, height, 0, 0, 0.655f, 0, 0.5f, 1, 0, 1);
        shard(canvas, panel, new LinearGradient(0, 0, width * 0.6f, height, new int[] {0xFF2F2F30, 0xFF1D1D1E, 0xFF0E0D0D},
                new float[] {0, 0.5f, 1}, Shader.TileMode.CLAMP));
        drawMesh(canvas, panel, width, height, height * 0.0157f, 0x57000000);
        shard(canvas, shape(width, height, 0, 0, 0.2f, 0, 0, 0.62f), 0x339A0000);
        shard(canvas, shape(width, height, 0.36f, 0, 0.47f, 0, 0.17f, 1, 0.06f, 1), 0x09FFFFFF);
        paint.setColor(Ui.CHROME);
        paint.setStrokeWidth(height * 0.0028f);
        canvas.drawLine(width * 0.655f, 0, width * 0.5f, height, paint);
        // The strip below.
        float top = 1 - STRIP;
        shard(canvas, shape(width, height, 0, top, 1, top, 1, 1, 0, 1),
                down(height * top, height, new int[] {Ui.RED, Ui.RED_DEEP, Ui.RED_DARK, 0xFF460000}, 0, 0.48f, 0.5f, 1));
        Path dark = shape(width, height, 0.42f, top, 0.72f, top, 0.70f, 1, 0.40f, 1);
        shard(canvas, dark, 0x6B000000);
        drawMesh(canvas, dark, width, height, height * 0.011f, 0x0DFFFFFF);
        shard(canvas, shape(width, height, 0, top - 0.005f, 1, top - 0.005f, 1, top, 0, top), 0xFFE9BE4E);
    }

    /** The vehicle in the air, and the dirt that it threw up. */
    private void drawJump(Canvas canvas, int width, int height) {
        // The same dirt every time.
        Random random = new Random(7);
        for (int i = 0; i < 150; i++) {
            float way = random.nextFloat();
            float x = width * (0.62f + 0.15f * way + (random.nextFloat() - 0.5f) * 0.05f);
            float y = height * (0.8f - 0.2f * (float) Math.sin(way * 1.5f) + (random.nextFloat() - 0.3f) * 0.13f * (1.2f - way));
            float size = height * (0.006f + 0.04f * random.nextFloat() * (1 - way * 0.7f));
            paint.setShader(new RadialGradient(x, y, size, (int) (76 * (1 - way * 0.6f)) << 24 | 0x5C3E1A, 0x005C3E1A, Shader.TileMode.CLAMP));
            canvas.drawCircle(x, y, size, paint);
        }
        paint.setShader(null);
        paint.setColor(0xFF1A1008);
        for (int i = 0; i < 70; i++) {
            float way = random.nextFloat();
            canvas.drawCircle(width * (0.62f + 0.16f * way + (random.nextFloat() - 0.5f) * 0.06f),
                    height * (0.78f - 0.27f * (float) Math.sin(way * 1.5f) + (random.nextFloat() - 0.5f) * 0.16f),
                    height * (0.0012f + 0.0035f * random.nextFloat()), paint);
        }
        Drawable vehicle = getContext().getDrawable(VEHICLE);
        float scale = Math.min(width * 0.285f / vehicle.getIntrinsicWidth(), height * 0.4f / vehicle.getIntrinsicHeight());
        int across = Math.round(vehicle.getIntrinsicWidth() * scale);
        int down = Math.round(vehicle.getIntrinsicHeight() * scale);
        // As a picture first: turned while it is drawn, a vector would be made for its upright size and get rough edges.
        Bitmap sharp = Bitmap.createBitmap(across * 2, down * 2, Bitmap.Config.ARGB_8888);
        vehicle.setBounds(0, 0, across * 2, down * 2);
        vehicle.draw(new Canvas(sharp));
        Matrix place = new Matrix();
        place.setTranslate(-across, -down);
        place.postScale(0.5f, 0.5f);
        place.postRotate(-14);
        place.postTranslate(width * 0.838f, height * 0.49f);
        paint.setColor(0xFF000000);
        canvas.drawBitmap(sharp, place, paint);
    }

    private void drawHills(Canvas canvas, int width, int height, float base, float rise, float seed, float rough, int color) {
        Path path = new Path();
        path.moveTo(0, height);
        int steps = 240;
        for (int i = 0; i <= steps; i++) {
            double t = i * 2 * Math.PI / steps;
            double y = Math.sin(t * 1.1 + seed) * 0.5 + Math.sin(t * 2.3 + seed * 2.1) * 0.28
                    + rough * (Math.abs(Math.sin(t * 4.7 + seed * 3.7)) * 0.3 + Math.sin(t * 11 + seed * 5.3) * 0.07
                    + Math.sin(t * 23 + seed) * 0.03);
            path.lineTo(width * i / (float) steps, height * (float) (base - rise * y));
        }
        path.lineTo(width, height);
        path.close();
        paint.setColor(color);
        canvas.drawPath(path, paint);
    }

    private void drawRamp(Canvas canvas, int width, int height) {
        Path path = new Path();
        path.moveTo(width * 0.4f, height);
        path.cubicTo(width * 0.5f, height * 0.95f, width * 0.56f, height * 0.9f, width * 0.61f, height * 0.8f);
        path.lineTo(width * 0.632f, height * 0.8f);
        path.cubicTo(width * 0.66f, height * 0.94f, width * 0.76f, height * 0.93f, width * 0.84f, height * 0.88f);
        path.cubicTo(width * 0.9f, height * 0.85f, width * 0.96f, height * 0.86f, width, height * 0.85f);
        path.lineTo(width, height);
        path.close();
        paint.setColor(0xFF120C07);
        canvas.drawPath(path, paint);
    }
}
