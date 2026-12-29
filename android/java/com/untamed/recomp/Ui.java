package com.untamed.recomp;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The look that every screen shares, after the game's own: race red, gold for what is chosen, steel, cut corners and
 * slanted letters. The colours were measured on the disc's banner and in the game's menus. Nothing here is the game's art.
 */
final class Ui {
    static final int COAL = 0xFF0E0D0D;
    static final int RED = 0xFFC4161C;
    static final int RED_LIGHT = 0xFFE8323A;
    static final int RED_DEEP = 0xFF9A0000;
    static final int RED_DARK = 0xFF6A0101;
    static final int GOLD = 0xFFD9A62E;
    static final int GOLD_LIGHT = 0xFFF0CF7C;
    static final int WHITE = 0xFFFFFFFF;
    static final int TEXT = 0xFFE2E2E2;
    static final int QUIET = 0xFFB4B7B9;
    static final int WARNING = 0xFFFFC04D;
    static final int STEEL = 0xFF585959;
    static final int CHROME = 0xFFA5A8AA;

    static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private Ui() {
    }

    static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    static TextView text(Context context, CharSequence what, float size, int color) {
        TextView view = new TextView(context);
        view.setText(what);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(words(context));
        // Saira has much air above and below its letters.
        view.setIncludeFontPadding(false);
        view.setLineSpacing(0, 0.88f);
        return view;
    }

    /** A small gold line over a group or a step. */
    static TextView label(Context context, CharSequence what) {
        TextView view = text(context, what, 11, GOLD_LIGHT);
        view.setTypeface(slanted(context));
        view.setLetterSpacing(0.08f);
        view.setAllCaps(true);
        return view;
    }

    static TextView heading(Context context, CharSequence what) {
        TextView view = text(context, what, 25, Color.WHITE);
        view.setTypeface(heavy(context));
        view.setAllCaps(true);
        view.setLetterSpacing(0.03f);
        view.setAccessibilityHeading(true);
        return view;
    }

    static LinearLayout column(Context context) {
        LinearLayout view = new LinearLayout(context);
        view.setOrientation(LinearLayout.VERTICAL);
        return view;
    }

    static LinearLayout row(Context context) {
        LinearLayout view = new LinearLayout(context);
        view.setGravity(Gravity.CENTER_VERTICAL);
        return view;
    }

    static LinearLayout.LayoutParams wide(Context context, float top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(MATCH, WRAP);
        params.topMargin = dp(context, top);
        return params;
    }

    /** Shows a question. The words of a question keep the system's letters unless they are told, whatever the theme says. */
    static AlertDialog ask(AlertDialog.Builder question) {
        AlertDialog shown = question.show();
        TextView words = shown.findViewById(android.R.id.message);
        if (words != null) {
            words.setTypeface(words(shown.getContext()));
        }
        return shown;
    }

    /** The letters are Saira, squared like those of the game's menus: upright for words, slanted for labels, heavy for titles. */
    static Typeface words(Context context) {
        return context.getResources().getFont(R.font.words);
    }

    static Typeface wordsBold(Context context) {
        return context.getResources().getFont(R.font.words_bold);
    }

    static Typeface slanted(Context context) {
        return context.getResources().getFont(R.font.slanted);
    }

    static Typeface heavy(Context context) {
        return context.getResources().getFont(R.font.heavy);
    }

    /** The one large button of a screen. */
    static Button primary(Context context, CharSequence what, Runnable action) {
        Button button = button(context, what, action);
        button.setTextColor(Color.WHITE);
        button.setTextSize(20);
        button.setTypeface(heavy(context));
        button.setLetterSpacing(0.04f);
        button.setShadowLayer(1, 0, dp(context, 1.5f), Color.BLACK);
        button.setMinHeight(dp(context, 64));
        int[] red = {RED_LIGHT, RED, RED_DEEP, RED_DARK};
        button.setBackground(states(new Plate(context, 12, CHROME, 1, red), new Plate(context, 12, WHITE, 3, red),
                new Plate(context, 12, WHITE, 3, RED, RED_DEEP, RED_DARK, 0xFF460000)));
        return button;
    }

    /** Another way on. */
    static Button secondary(Context context, CharSequence what, Runnable action) {
        Button button = button(context, what, action);
        button.setTextColor(WHITE);
        button.setTextSize(15);
        button.setMinHeight(dp(context, 50));
        button.setBackground(states(new Plate(context, 9, STEEL, 1, 0xF23C3D3E, 0xF2303131, 0xF2262727, 0xF21C1C1D),
                new Plate(context, 9, WHITE, 2, 0xFF585959, 0xFF4A4B4C, 0xFF3A3B3C, 0xFF2F2F2F),
                new Plate(context, 9, GOLD, 2, 0xFF2F2F2F, 0xFF262727, 0xFF1C1C1D, 0xFF141414)));
        return button;
    }

    /** Shows whether this button of several is the chosen one: gold, as in the game. */
    static void choose(Button button, boolean chosen) {
        Context context = button.getContext();
        Button plain = secondary(context, "", () -> { });
        button.setTextColor(chosen ? 0xFF140D02 : QUIET);
        button.setTypeface(chosen ? wordsBold(context) : words(context));
        button.setBackground(chosen ? states(new Plate(context, 9, 0xFFF6E08A, 1, 0xFFF0CF7C, GOLD, 0xFFC08F20, 0xFFA87C16),
                new Plate(context, 9, WHITE, 3, 0xFFF6E08A, 0xFFE2B443, GOLD, 0xFFB0841C), new Plate(context, 9, WHITE, 3, GOLD, 0xFFA87C16)) : plain.getBackground());
    }

    /** One line of the menu. The chosen one is gold, as in the game. */
    static Button entry(Context context, CharSequence what, Runnable action) {
        Button button = button(context, what, action);
        int[][] when = {{android.R.attr.state_pressed}, {android.R.attr.state_focused}, {}};
        button.setTextColor(new ColorStateList(when, new int[] {0xFF140D02, 0xFF140D02, WHITE}));
        button.setTextSize(15);
        button.setTypeface(wordsBold(context));
        button.setLetterSpacing(0.02f);
        button.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        button.setPadding(dp(context, 14), 0, dp(context, 12), 0);
        button.setMinHeight(dp(context, 34));
        button.setBackground(states(new Plate(context, 7, 0, 0, 0, 0), new Plate(context, 7, WHITE, 1.5f, 0xFFF6E08A, GOLD, 0xFFA87C16),
                new Plate(context, 7, WHITE, 1.5f, GOLD, 0xFFA87C16, 0xFF8B6200)));
        return button;
    }

    /** Behind one line of the game's menu: gold for the chosen one. */
    static Drawable line(Context context) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[] {android.R.attr.state_pressed}, new Plate(context, 7, WHITE, 1.5f, GOLD, 0xFFA87C16, 0xFF8B6200));
        states.addState(new int[] {android.R.attr.state_selected}, new Plate(context, 7, WHITE, 1.5f, 0xFFF6E08A, GOLD, 0xFFA87C16));
        states.addState(new int[] {}, new Plate(context, 7, 0, 0, 0x33FFFFFF, 0x1AFFFFFF));
        return states;
    }

    static Drawable card(Context context) {
        return new Plate(context, 10, STEEL, 1, 0xE61A1A1B, 0xE6121213);
    }

    /** A plate with two cut corners, its colours from top to bottom. Four colours make the edge of a gloss in the middle. */
    private static final class Plate extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final float cut;
        private final float width;
        private final int line;
        private final int[] colors;

        Plate(Context context, float cut, int line, float width, int... colors) {
            this.cut = dp(context, cut);
            this.line = line;
            this.width = dp(context, width);
            this.colors = colors;
        }

        @Override
        protected void onBoundsChange(Rect bounds) {
            float in = width / 2;
            float left = bounds.left + in;
            float top = bounds.top + in;
            float right = bounds.right - in;
            float bottom = bounds.bottom - in;
            path.reset();
            path.moveTo(left + cut, top);
            path.lineTo(right, top);
            path.lineTo(right, bottom - cut);
            path.lineTo(right - cut, bottom);
            path.lineTo(left, bottom);
            path.lineTo(left, top + cut);
            path.close();
        }

        @Override
        public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.BLACK);
            paint.setShader(new LinearGradient(0, bounds.top, 0, bounds.bottom, colors,
                    colors.length == 4 ? new float[] {0, 0.49f, 0.5f, 1} : null, Shader.TileMode.CLAMP));
            canvas.drawPath(path, paint);
            paint.setShader(null);
            if (line != 0) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(width);
                paint.setColor(line);
                canvas.drawPath(path, paint);
            }
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(ColorFilter filter) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    private static Button button(Context context, CharSequence what, Runnable action) {
        Button button = new Button(context);
        button.setText(what);
        button.setTypeface(wordsBold(context));
        button.setIncludeFontPadding(false);
        button.setAllCaps(false);
        button.setStateListAnimator(null);
        button.setMinHeight(0);
        button.setMinimumHeight(0);
        button.setOnClickListener(view -> action.run());
        return button;
    }

    private static Drawable states(Drawable plain, Drawable focused, Drawable pressed) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[] {android.R.attr.state_pressed}, pressed);
        states.addState(new int[] {android.R.attr.state_focused}, focused);
        states.addState(new int[] {}, plain);
        return states;
    }

    /** The whole screen, with the bars hidden and nothing under a camera hole. */
    static void show(Activity activity, View content) {
        content.setOnApplyWindowInsetsListener((view, insets) -> {
            android.graphics.Insets cut = insets.getInsets(WindowInsets.Type.displayCutout());
            view.setPadding(cut.left, cut.top, cut.right, cut.bottom);
            return insets;
        });
        activity.setContentView(content);
        activity.getWindow().setDecorFitsSystemWindows(false);
        WindowInsetsController bars = activity.getWindow().getInsetsController();
        if (bars != null) {
            bars.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            bars.hide(WindowInsets.Type.systemBars());
        }
    }

    static android.widget.Switch toggle(Context context, String name, boolean on) {
        android.widget.Switch view = new android.widget.Switch(context);
        view.setText(name);
        view.setTextSize(16);
        view.setTextColor(WHITE);
        view.setMinHeight(dp(context, 44));
        int[][] states = {{android.R.attr.state_checked}, {}};
        view.setThumbTintList(new android.content.res.ColorStateList(states, new int[] {GOLD, 0xFFB9BDC4}));
        view.setTrackTintList(new android.content.res.ColorStateList(states, new int[] {0xFF9A0000, 0xFF3A3B3C}));
        view.setChecked(on);
        return view;
    }
}
