package com.untamed.recomp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.SparseArray;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The controls on the screen, for those without a controller. The left thumb steers, wherever it comes down on the left;
 * the right one has the gas. A finger that slides from one button onto another holds both, so that the gas stays on. A
 * finger on the empty right side looks around. The player can move, resize and hide each control.
 */
final class TouchPad extends View {
    /** Hears the state of the controls: the bits of the console's buttons, triggers to 255, sticks to 32767. */
    interface Listener {
        void onTouchPad(int buttons, int left, int right, int leftX, int leftY, int rightX, int rightY);
    }

    // The console's buttons, as in the engine's hid/pad.h.
    static final int UP = 0x0001;
    static final int DOWN = 0x0002;
    static final int LEFT = 0x0004;
    static final int RIGHT = 0x0008;
    private static final int START = 0x0010;
    private static final int BACK = 0x0020;
    private static final int LB = 0x0100;
    private static final int RB = 0x0200;
    private static final int A = 0x1000;
    private static final int B = 0x2000;
    private static final int X = 0x4000;
    private static final int Y = 0x8000;
    // Not the console's: the parts that are no buttons.
    private static final int GAS = 1 << 16;
    private static final int BRAKE = 1 << 17;
    private static final int STICK = 1 << 18;
    private static final int CROSS = 1 << 19;

    private static final int SMALLEST = 36;
    private static final int LARGEST = 200;
    private static final float DEAD = 0.08f;
    /** How far a finger goes to look around at full speed. */
    private static final float LOOK = 70;

    /** One control. Its place is a part of the screen, its size is in dp. */
    static final class Control {
        final String id;
        final int bit;
        final String name;
        /** What it does in the game's own first set of controls. */
        final String does;
        final int color;
        final float homeX;
        final float homeY;
        final int homeSize;
        float x;
        float y;
        int size;
        boolean isShown = true;

        Control(String id, int bit, String name, String does, int color, float x, float y, int size) {
            this.id = id;
            this.bit = bit;
            this.name = name;
            this.does = does;
            this.color = color;
            homeX = x;
            homeY = y;
            homeSize = size;
            goHome();
        }

        void goHome() {
            x = homeX;
            y = homeY;
            size = homeSize;
            isShown = true;
        }

        boolean isWide() {
            return bit == START || bit == BACK;
        }
    }

    private static final class Finger {
        /** The button it came down on stays held until it goes up. */
        Control first;
        Control now;
        float fromX;
        float fromY;
        float x;
        float y;
        boolean looks;
    }

    private final Control[] controls = {
        new Control("stick", STICK, "", "Steer", Ui.WHITE, 0.135f, 0.70f, 136),
        new Control("cross", CROSS, "", "", Ui.WHITE, 0.315f, 0.82f, 98),
        new Control("clutch", LB, "LB", "Clutch", Ui.WHITE, 0.065f, 0.33f, 60),
        new Control("gas", GAS, "RT", "Throttle", Ui.GOLD_LIGHT, 0.905f, 0.74f, 104),
        new Control("brake", BRAKE, "LT", "Brake", Ui.RED_LIGHT, 0.765f, 0.85f, 78),
        new Control("a", A, "A", "Scrub", 0xFF7BD35B, 0.795f, 0.585f, 56),
        new Control("b", B, "B", "Stunt 2", 0xFFF0605A, 0.865f, 0.435f, 56),
        new Control("x", X, "X", "Reset", 0xFF7DA6FF, 0.725f, 0.435f, 56),
        new Control("y", Y, "Y", "Stunt 1", 0xFFF3CC4B, 0.795f, 0.285f, 56),
        new Control("modifier", RB, "RB", "Stunt +", Ui.WHITE, 0.94f, 0.33f, 60),
        new Control("back", BACK, "BACK", "Camera", Ui.WHITE, 0.415f, 0.075f, 58),
        new Control("start", START, "START", "Pause", Ui.WHITE, 0.585f, 0.075f, 58),
    };

    private final Listener listener;
    private final SparseArray<Finger> fingers = new SparseArray<>();
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint words = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final Path path = new Path();
    private final float dp;
    /** Gets the touches that hit no control: the engine's own questions are under this view. */
    private View below;
    private boolean isPassedOn;
    private boolean isEditing;
    private Control chosen;
    private Runnable onChosen;

    TouchPad(Context context, Listener listener) {
        super(context);
        this.listener = listener;
        dp = context.getResources().getDisplayMetrics().density;
        words.setTextAlign(Paint.Align.CENTER);
        words.setTypeface(Ui.wordsBold(context));
        line.setStyle(Paint.Style.STROKE);
        setContentDescription("On-screen controls");
    }

    void setBelow(View view) {
        below = view;
    }

    // Where the controls are

    /** Reads what {@link #layout()} wrote. Anything unknown in it is left out. */
    void setLayout(String text) {
        for (Control control : controls) {
            control.goHome();
        }
        for (String part : text.split(";")) {
            String[] words = part.trim().split(" ");
            for (Control control : controls) {
                if (words.length == 5 && control.id.equals(words[0])) {
                    try {
                        control.x = Math.max(0, Math.min(1, Float.parseFloat(words[1])));
                        control.y = Math.max(0, Math.min(1, Float.parseFloat(words[2])));
                        control.size = Math.max(SMALLEST, Math.min(LARGEST, Integer.parseInt(words[3])));
                        control.isShown = !words[4].equals("0");
                    } catch (NumberFormatException e) {
                        control.goHome();
                    }
                }
            }
        }
        invalidate();
    }

    String layout() {
        List<String> parts = new ArrayList<>();
        for (Control control : controls) {
            parts.add(String.format(Locale.ROOT, "%s %.4f %.4f %d %d", control.id, control.x, control.y, control.size, control.isShown ? 1 : 0));
        }
        return String.join(";", parts);
    }

    /** While the player arranges the controls, the game hears nothing of them. */
    void setEditing(boolean editing, Runnable onChosen) {
        isEditing = editing;
        this.onChosen = onChosen;
        choose(null);
        releaseAll();
    }

    Control chosen() {
        return chosen;
    }

    void resizeChosen(int by) {
        if (chosen != null) {
            chosen.size = Math.max(SMALLEST, Math.min(LARGEST, chosen.size + by));
            invalidate();
        }
    }

    void toggleChosen() {
        if (chosen != null) {
            chosen.isShown = !chosen.isShown;
            choose(chosen);
        }
    }

    void sendAllHome() {
        for (Control control : controls) {
            control.goHome();
        }
        choose(null);
    }

    private void choose(Control control) {
        chosen = control;
        invalidate();
        if (onChosen != null) {
            onChosen.run();
        }
    }

    // Touches

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int at = event.getActionIndex();
        int id = event.getPointerId(at);
        int action = event.getActionMasked();
        if (isEditing) {
            return edit(event);
        }
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                isPassedOn = find(event.getX(), event.getY(), false) == null;
                press(id, event.getX(at), event.getY(at));
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                press(id, event.getX(at), event.getY(at));
                break;
            case MotionEvent.ACTION_MOVE:
                for (int i = 0; i < event.getPointerCount(); i++) {
                    move(event.getPointerId(i), event.getX(i), event.getY(i));
                }
                break;
            case MotionEvent.ACTION_POINTER_UP:
                fingers.remove(id);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                fingers.clear();
                break;
            default:
                return true;
        }
        if (isPassedOn && below != null) {
            below.dispatchTouchEvent(event);
        }
        tell();
        return true;
    }

    private void press(int id, float x, float y) {
        Finger finger = new Finger();
        finger.first = find(x, y, false);
        finger.now = finger.first;
        finger.fromX = x;
        finger.fromY = y;
        if (finger.first == null && x < getWidth() * 0.45f) {
            // The stick comes to the thumb, unless there is one already.
            Control stick = control("stick");
            finger.first = stick.isShown && !isHeld(stick) ? stick : null;
        } else if (finger.first != null && finger.first.bit == STICK) {
            finger.fromX = finger.first.x * getWidth();
            finger.fromY = finger.first.y * getHeight();
        } else if (finger.first == null) {
            finger.looks = true;
        }
        finger.x = x;
        finger.y = y;
        fingers.put(id, finger);
        if (finger.now != null) {
            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        }
    }

    private void move(int id, float x, float y) {
        Finger finger = fingers.get(id);
        if (finger == null) {
            return;
        }
        finger.x = x;
        finger.y = y;
        if (finger.first != null && isButton(finger.first)) {
            Control under = find(x, y, false);
            under = under != null && isButton(under) ? under : null;
            if (under != null && under != finger.now && under != finger.first) {
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            }
            finger.now = under;
        }
    }

    private static boolean isButton(Control control) {
        return control.bit != STICK && control.bit != CROSS;
    }

    private Control control(String id) {
        for (Control control : controls) {
            if (control.id.equals(id)) {
                return control;
            }
        }
        throw new IllegalArgumentException(id);
    }

    private boolean isHeld(Control control) {
        for (int i = 0; i < fingers.size(); i++) {
            if (fingers.valueAt(i).first == control || fingers.valueAt(i).now == control) {
                return true;
            }
        }
        return false;
    }

    /** The control under a point: the one whose middle is nearest, by its own size. */
    private Control find(float x, float y, boolean withHidden) {
        Control best = null;
        float least = 1;
        for (Control control : controls) {
            if (!control.isShown && !withHidden) {
                continue;
            }
            float half = control.size * dp / 2 + 5 * dp;
            float away = (float) Math.hypot((x - control.x * getWidth()) / half,
                    (y - control.y * getHeight()) / (control.isWide() ? half * 0.8f : half));
            if (away <= least) {
                best = control;
                least = away;
            }
        }
        return best;
    }

    void releaseAll() {
        fingers.clear();
        tell();
    }

    private void tell() {
        int bits = 0;
        float[] left = {0, 0};
        float[] right = {0, 0};
        for (int i = 0; i < fingers.size(); i++) {
            Finger finger = fingers.valueAt(i);
            if (finger.looks) {
                right = push(finger, LOOK * dp);
            } else if (finger.first != null && finger.first.bit == STICK) {
                left = push(finger, finger.first.size * dp * 0.42f);
            } else if (finger.first != null && finger.first.bit == CROSS) {
                bits |= cross(finger);
            } else {
                bits |= finger.first == null ? 0 : finger.first.bit;
                bits |= finger.now == null ? 0 : finger.now.bit;
            }
        }
        invalidate();
        listener.onTouchPad(bits & 0xFFFF, (bits & BRAKE) != 0 ? 255 : 0, (bits & GAS) != 0 ? 255 : 0,
                Math.round(left[0] * 32767), Math.round(-left[1] * 32767), Math.round(right[0] * 32767), Math.round(-right[1] * 32767));
    }

    /** How far a finger pushes a stick with this reach, from -1 to 1, down and right being positive. */
    private static float[] push(Finger finger, float reach) {
        float x = (finger.x - finger.fromX) / reach;
        float y = (finger.y - finger.fromY) / reach;
        float far = (float) Math.hypot(x, y);
        if (far < DEAD) {
            return new float[] {0, 0};
        }
        float scale = Math.min(1, (far - DEAD) / (1 - DEAD)) / far;
        return new float[] {x * scale, y * scale};
    }

    private int cross(Finger finger) {
        float x = finger.x - finger.first.x * getWidth();
        float y = finger.y - finger.first.y * getHeight();
        if (Math.hypot(x, y) < finger.first.size * dp * 0.12f) {
            return 0;
        }
        int bits = 0;
        if (Math.abs(x) > Math.abs(y) * 0.45f) {
            bits |= x < 0 ? LEFT : RIGHT;
        }
        if (Math.abs(y) > Math.abs(x) * 0.45f) {
            bits |= y < 0 ? UP : DOWN;
        }
        return bits;
    }

    /** One finger chooses a control and moves it. */
    private boolean edit(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                choose(find(event.getX(), event.getY(), true));
                break;
            case MotionEvent.ACTION_MOVE:
                if (chosen != null) {
                    float halfX = chosen.size * dp / 2 / getWidth();
                    float halfY = chosen.size * dp * (chosen.isWide() ? 0.25f : 0.5f) / getHeight();
                    chosen.x = Math.max(halfX, Math.min(1 - halfX, event.getX() / getWidth()));
                    chosen.y = Math.max(halfY, Math.min(1 - halfY, event.getY() / getHeight()));
                    invalidate();
                }
                break;
            default:
                break;
        }
        return true;
    }

    // Drawing

    @Override
    protected void onDraw(Canvas canvas) {
        for (Control control : controls) {
            if (control.isShown || isEditing) {
                draw(canvas, control);
            }
        }
    }

    private void draw(Canvas canvas, Control control) {
        float x = control.x * getWidth();
        float y = control.y * getHeight();
        float half = control.size * dp / 2;
        boolean held = isHeld(control);
        int strength = control.isShown ? 255 : 90;
        fill.setColor(held ? 0xB0D9A62E : 0x73101010);
        fill.setAlpha(fill.getAlpha() * strength / 255);
        line.setStrokeWidth((control == chosen ? 3 : 1.6f) * dp);
        line.setColor(control == chosen ? Ui.GOLD_LIGHT : control.color);
        line.setAlpha(control == chosen ? 255 : 170 * strength / 255);
        switch (control.bit) {
            case STICK:
                drawStick(canvas, control, x, y, half);
                return;
            case CROSS:
                drawCross(canvas, control, x, y, half);
                return;
            default:
                break;
        }
        if (control.isWide()) {
            box.set(x - half, y - half * 0.5f, x + half, y + half * 0.5f);
            cutCorners(box, half * 0.24f);
            canvas.drawPath(path, fill);
            canvas.drawPath(path, line);
        } else {
            canvas.drawCircle(x, y, half, fill);
            canvas.drawCircle(x, y, half - line.getStrokeWidth() / 2, line);
        }
        boolean isPedal = control.bit == GAS || control.bit == BRAKE;
        // The pedals say what they do in large letters, the others which button they are: the game's menus name those.
        String large = isPedal ? control.does.toUpperCase(Locale.ROOT) : control.name;
        String small = isPedal ? control.name : control.does;
        words.setColor(held ? 0xFF140D02 : control.color);
        words.setAlpha(strength);
        float size = half * (isPedal ? 0.52f : control.isWide() ? 0.40f : control.name.length() > 1 ? 0.62f : 0.80f);
        words.setTextSize(size);
        float room = half * 1.6f;
        if (words.measureText(large) > room) words.setTextSize(size * room / words.measureText(large));  // the word stays inside its button
        canvas.drawText(large, x, y + size * (control.isWide() ? 0.06f : 0.18f), words);
        words.setColor(held ? 0xFF140D02 : Ui.WHITE);
        words.setAlpha(210 * strength / 255);
        words.setTextSize(half * (control.isWide() ? 0.31f : 0.36f));
        canvas.drawText(small, x, y + half * (control.isWide() ? 0.36f : 0.62f), words);
    }

    private void drawStick(Canvas canvas, Control control, float x, float y, float half) {
        float knobX = 0;
        float knobY = 0;
        for (int i = 0; i < fingers.size(); i++) {
            Finger finger = fingers.valueAt(i);
            if (finger.first == control) {
                x = finger.fromX;
                y = finger.fromY;
                float[] pushed = push(finger, half * 0.84f);
                knobX = pushed[0] * half * 0.62f;
                knobY = pushed[1] * half * 0.62f;
            }
        }
        int plain = fill.getColor();
        fill.setColor(0x59101010);
        canvas.drawCircle(x, y, half, fill);
        canvas.drawCircle(x, y, half - line.getStrokeWidth() / 2, line);
        fill.setColor(plain == 0x73101010 ? 0x99606264 : plain);
        canvas.drawCircle(x + knobX, y + knobY, half * 0.44f, fill);
        canvas.drawCircle(x + knobX, y + knobY, half * 0.44f, line);
    }

    private void drawCross(Canvas canvas, Control control, float x, float y, float half) {
        int bits = 0;
        for (int i = 0; i < fingers.size(); i++) {
            if (fingers.valueAt(i).first == control) {
                bits = cross(fingers.valueAt(i));
            }
        }
        float arm = half * 0.34f;
        path.reset();
        path.moveTo(x - arm, y - half);
        float[][] corners = {{arm, -half}, {arm, -arm}, {half, -arm}, {half, arm}, {arm, arm}, {arm, half}, {-arm, half}, {-arm, arm},
            {-half, arm}, {-half, -arm}, {-arm, -arm}};
        for (float[] corner : corners) {
            path.lineTo(x + corner[0], y + corner[1]);
        }
        path.close();
        fill.setColor(0x73101010);
        canvas.drawPath(path, fill);
        canvas.drawPath(path, line);
        int[] ways = {UP, RIGHT, DOWN, LEFT};
        for (int i = 0; i < 4; i++) {
            canvas.save();
            canvas.rotate(90 * i, x, y);
            path.reset();
            path.moveTo(x, y - half * 0.84f);
            path.lineTo(x + half * 0.19f, y - half * 0.52f);
            path.lineTo(x - half * 0.19f, y - half * 0.52f);
            path.close();
            fill.setColor((bits & ways[i]) != 0 ? Ui.GOLD : 0xC8FFFFFF);
            canvas.drawPath(path, fill);
            canvas.restore();
        }
    }

    private void cutCorners(RectF at, float cut) {
        path.reset();
        path.moveTo(at.left + cut, at.top);
        path.lineTo(at.right, at.top);
        path.lineTo(at.right, at.bottom - cut);
        path.lineTo(at.right - cut, at.bottom);
        path.lineTo(at.left, at.bottom);
        path.lineTo(at.left, at.top + cut);
        path.close();
    }
}
