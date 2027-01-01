package com.untamed.recomp;

import android.app.Activity;
import android.app.Dialog;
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
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * The look that every screen shares, after the game's own: race red, gold for what is chosen, dark earth, cut corners
 * and slanted letters. The colours were measured on the disc's banner and in the game's menus. Nothing here is the game's art.
 */
final class Ui {
    static final int COAL = 0xFF0E0D0D;
    static final int RED = 0xFFC4161C;
    static final int RED_LIGHT = 0xFFE8323A;
    static final int RED_DEEP = 0xFF9A0000;
    static final int RED_DARK = 0xFF6A0101;
    static final int GOLD = 0xFFD9A62E;
    static final int GOLD_LIGHT = 0xFFF0CF7C;
    /** Letters on gold. */
    static final int INK = 0xFF140D02;
    static final int WHITE = 0xFFFFFFFF;
    static final int TEXT = 0xFFE2E2E2;
    static final int QUIET = 0xFFB4B7B9;
    static final int WARNING = 0xFFFFC04D;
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

    /** One answer to a question: its words and what it does, or null for nothing. */
    static final class Answer {
        private final String words;
        private final Runnable action;

        Answer(String words, Runnable action) {
            this.words = words;
            this.action = action;
        }
    }

    /** Asks over the darkened screen, on a dark plate. The first answer is the one to expect. Back is the last one, which should do nothing. */
    static Dialog ask(Activity activity, String title, String sentence, Answer... answers) {
        return ask(activity, title, sentence, null, answers);
    }

    /** Asks for a few words. */
    static void askWords(Activity activity, String title, String sentence, String now, String take, java.util.function.Consumer<String> then) {
        android.widget.EditText line = new android.widget.EditText(activity);
        line.setText(now);
        line.setSelectAllOnFocus(true);
        line.setSingleLine(true);
        line.setTextColor(WHITE);
        line.setTextSize(18);
        line.setBackgroundTintList(ColorStateList.valueOf(GOLD));
        line.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        line.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE | android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        line.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(30)});
        line.setContentDescription(title);
        Dialog dialog = ask(activity, title, sentence, line, new Answer(take, () -> then.accept(line.getText().toString())), new Answer("Cancel", null));
        line.requestFocus();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
    }

    private static Dialog ask(Activity activity, String title, String sentence, View extra, Answer... answers) {
        Dialog dialog = new Dialog(activity, R.style.Question);
        LinearLayout page = column(activity);
        int side = dp(activity, 24);
        page.setPadding(side, dp(activity, 18), side, side);
        page.setBackground(new Plate(activity, 14, GOLD, 1, 0xFC221B18, 0xFC100D0C));
        TextView head = heading(activity, title);
        head.setTextSize(22);
        page.addView(head);
        page.addView(text(activity, sentence, 15, TEXT), wide(activity, 8));
        if (extra != null) {
            page.addView(extra, wide(activity, 8));
        }
        Button first = null;
        for (Answer answer : answers) {
            Runnable press = () -> {
                dialog.dismiss();
                if (answer.action != null) {
                    answer.action.run();
                }
            };
            Button button = secondary(activity, answer.words, press);
            button.setMinHeight(dp(activity, 44));
            page.addView(button, wide(activity, first == null ? 16 : 5));
            first = first == null ? button : first;
        }
        ScrollView scroll = new ScrollView(activity);
        scroll.setFocusable(false);
        scroll.addView(page);
        dialog.setContentView(scroll);
        dialog.setTitle(title);
        Window window = dialog.getWindow();
        window.setLayout(Math.min(dp(activity, 520), activity.getResources().getDisplayMetrics().widthPixels * 9 / 10), WRAP);
        window.setDimAmount(0.7f);
        // The bars stay hidden: a window that takes the focus would bring them back.
        window.setFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        dialog.show();
        WindowInsetsController bars = window.getInsetsController();
        if (bars != null) {
            bars.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            bars.hide(WindowInsets.Type.systemBars());
        }
        window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        if (first != null) {
            first.requestFocus();
        }
        return dialog;
    }

    /** A page with the bar at its foot that says what the buttons do. */
    static Backdrop showPage(Activity activity, View content) {
        LinearLayout screen = column(activity);
        screen.addView(content, new LinearLayout.LayoutParams(MATCH, 0, 1));
        LinearLayout bar = row(activity);
        int side = dp(activity, 32);
        bar.setPadding(side, 0, side, 0);
        bar.setBackground(new Plate(activity, 0, 0, 0, 0xF01B1513, 0xFF080707));
        bar.addView(new View(activity), new LinearLayout.LayoutParams(0, 1, 1));
        bar.addView(hint(activity, "B", "Back", activity::onBackPressed));
        bar.addView(hint(activity, "A", "Select", null));
        screen.addView(bar, new LinearLayout.LayoutParams(MATCH, dp(activity, 34)));
        Backdrop backdrop = new Backdrop(activity, false);
        backdrop.addView(screen, MATCH, MATCH);
        backdrop.foot = bar;
        show(activity, backdrop);
        return backdrop;
    }

    /** A controller's button and what it does. One with an action can be touched too, and is nothing for the controller's cross. */
    static View hint(Context context, String button, String does, Runnable action) {
        LinearLayout row = row(context);
        row.setPadding(dp(context, 18), 0, 0, 0);
        TextView letter = text(context, button, 12, INK);
        letter.setTypeface(wordsBold(context));
        letter.setGravity(Gravity.CENTER);
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(button.equals("A") ? GOLD : CHROME);
        letter.setBackground(dot);
        row.addView(letter, new LinearLayout.LayoutParams(dp(context, 20), dp(context, 20)));
        TextView words = text(context, does, 13, WHITE);
        words.setAllCaps(true);
        words.setTypeface(slanted(context));
        words.setPadding(dp(context, 7), 0, 0, 0);
        row.addView(words, new LinearLayout.LayoutParams(WRAP, WRAP));
        if (action != null) {
            row.setMinimumHeight(dp(context, 34));
            row.setOnClickListener(view -> action.run());
            row.setFocusable(false);
        }
        return row;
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
        button.setBackground(states(new Plate(context, 12, 0xFFE8323A, 1, 0xFFD01A20, 0xFFA30E13), new Plate(context, 12, GOLD_LIGHT, 3, RED_LIGHT, 0xFFB81219),
                new Plate(context, 12, GOLD_LIGHT, 3, RED_DEEP, RED_DARK)));
        return button;
    }

    /** Another way on. */
    static Button secondary(Context context, CharSequence what, Runnable action) {
        Button button = button(context, what, action);
        button.setTextColor(WHITE);
        button.setTextSize(15);
        button.setMinHeight(dp(context, 50));
        button.setBackground(states(new Plate(context, 9, 0xFF5A4A40, 1, 0xD92A2320, 0xD9171311),
                new Plate(context, 9, GOLD_LIGHT, 2, 0xFF5B4021, 0xFF38260F),
                new Plate(context, 9, GOLD, 2, 0xFF2C1E0C, 0xFF1C1307)));
        return button;
    }

    /** Shows whether this button of several is the chosen one: gold, as in the game. */
    static void choose(Button button, boolean chosen) {
        Context context = button.getContext();
        Button plain = secondary(context, "", () -> { });
        button.setTextColor(chosen ? INK : QUIET);
        button.setTypeface(chosen ? wordsBold(context) : words(context));
        button.setBackground(chosen ? states(new Plate(context, 9, GOLD_LIGHT, 1, 0xFFE4B441, 0xFFC99526),
                new Plate(context, 9, WHITE, 3, 0xFFF0C558, GOLD), new Plate(context, 9, WHITE, 3, GOLD, 0xFFA87C16)) : plain.getBackground());
    }

    /** One line of the menu. The chosen one is gold, as in the game. */
    static Button entry(Context context, CharSequence what, Runnable action) {
        Button button = button(context, what, action);
        int[][] when = {{android.R.attr.state_pressed}, {android.R.attr.state_focused}, {}};
        button.setTextColor(new ColorStateList(when, new int[] {INK, INK, WHITE}));
        button.setTextSize(15);
        button.setTypeface(wordsBold(context));
        button.setLetterSpacing(0.02f);
        button.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        button.setPadding(dp(context, 14), 0, dp(context, 12), 0);
        button.setMinHeight(dp(context, 34));
        button.setBackground(states(new Plate(context, 7, 0, 0, 0, 0), new Plate(context, 7, 0, 0, 0xFFF0C558, GOLD),
                new Plate(context, 7, 0, 0, GOLD, 0xFFB5871D)));
        return button;
    }

    /** Behind one line of the game's menu: gold for the chosen one. */
    static Drawable line(Context context) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[] {android.R.attr.state_pressed}, new Plate(context, 7, 0, 0, GOLD, 0xFFB5871D));
        states.addState(new int[] {android.R.attr.state_selected}, new Plate(context, 7, 0, 0, 0xFFF0C558, GOLD));
        states.addState(new int[] {}, new Plate(context, 7, 0, 0, 0x8C1C1613, 0x8C120F0D));
        return states;
    }

    static Drawable card(Context context) {
        return new Plate(context, 10, 0xFF5A4A40, 1, 0xE6211A17, 0xE6110E0C);
    }

    /** A plate with two cut corners, its colours from top to bottom. */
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
            paint.setShader(new LinearGradient(0, bounds.top, 0, bounds.bottom, colors, null, Shader.TileMode.CLAMP));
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
        // The app's own click instead of the system's.
        button.setSoundEffectsEnabled(false);
        button.setOnClickListener(view -> {
            Clicks.press(context);
            action.run();
        });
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
        Clicks.prepare(activity);
        content.getViewTreeObserver().addOnGlobalFocusChangeListener((from, to) -> {
            if (from != null && to != null && !content.isInTouchMode() && from.isAttachedToWindow()) {
                Clicks.tick(activity);
            }
        });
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
