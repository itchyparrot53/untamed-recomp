package com.untamed.recomp;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * The app's menu over the running game: a panel on the left, for a finger and for a controller alike. It is the app's
 * own, not one of the game's pages, and shows what a change does to the picture beside it. {@link GameActivity} says
 * what is on its pages, and gives it the keys while it is open.
 */
final class GameMenu extends FrameLayout {
    /** One line of a page. */
    static final class Row {
        final String name;
        /** What it says about itself at the bottom, for the chosen line. */
        final String about;
        /** Pressing the line, or null for one that has only values. */
        final Runnable action;
        /** The values to choose from, or null. */
        final String[] values;
        final IntSupplier current;
        final IntConsumer choose;

        private Row(String name, String about, Runnable action, String[] values, IntSupplier current, IntConsumer choose) {
            this.name = name;
            this.about = about;
            this.action = action;
            this.values = values;
            this.current = current;
            this.choose = choose;
        }

        static Row press(String name, String about, Runnable action) {
            return new Row(name, about, action, null, null, null);
        }

        static Row values(String name, String about, String[] values, IntSupplier current, IntConsumer choose) {
            return new Row(name, about, null, values, current, choose);
        }
    }

    /** A page is made again each time it is shown, since a value can change what else is on it. */
    static final class Page {
        final String title;
        final Supplier<List<Row>> rows;
        private int at;

        Page(String title, Supplier<List<Row>> rows) {
            this.title = title;
            this.rows = rows;
        }
    }

    private static final int FIRST_REPEAT = 400;
    private static final int NEXT_REPEAT = 130;

    private final Runnable onClosed;
    private final TextView title;
    private final LinearLayout list;
    private final ScrollView scroll;
    private final TextView about;
    private final Deque<Page> pages = new ArrayDeque<>();
    private List<Row> rows = new ArrayList<>();
    private final Runnable repeat = this::repeatPush;
    private int pushed;

    GameMenu(Context context, Runnable onClosed) {
        super(context);
        this.onClosed = onClosed;
        setBackgroundColor(0x59000000);
        setVisibility(GONE);
        // A touch beside the panel closes the menu.
        setOnClickListener(view -> close());
        setSoundEffectsEnabled(false);

        LinearLayout panel = Ui.column(context);
        int inside = Ui.dp(context, 14);
        panel.setPadding(inside, inside, inside, inside);
        panel.setBackground(Ui.card(context));
        panel.setClickable(true);
        title = Ui.heading(context, "");
        title.setTextSize(21);
        panel.addView(title);
        list = Ui.column(context);
        scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFocusable(false);
        scroll.addView(list);
        LinearLayout.LayoutParams middle = new LinearLayout.LayoutParams(Ui.MATCH, 0, 1);
        middle.topMargin = Ui.dp(context, 8);
        panel.addView(scroll, middle);
        about = Ui.text(context, "", 12.5f, Ui.QUIET);
        about.setMinHeight(Ui.dp(context, 44));
        about.setGravity(Gravity.BOTTOM);
        panel.addView(about, Ui.wide(context, 8));
        LayoutParams place = new LayoutParams(Ui.dp(context, 370), Ui.MATCH, Gravity.START);
        int edge = Ui.dp(context, 12);
        place.setMargins(edge, edge, edge, edge);
        addView(panel, place);
    }

    boolean isOpen() {
        return getVisibility() == VISIBLE;
    }

    void open(Page first) {
        pages.clear();
        setVisibility(VISIBLE);
        push(first);
    }

    void push(Page page) {
        page.at = 0;
        pages.push(page);
        show();
    }

    /** To the page before, or out of the menu. */
    void back() {
        if (pages.size() > 1) {
            pages.pop();
            show();
        } else {
            close();
        }
    }

    void close() {
        if (isOpen()) {
            stopPush();
            setVisibility(GONE);
            pages.clear();
            onClosed.run();
        }
    }

    /** Makes the lines of the page again. */
    private void show() {
        Page page = pages.peek();
        title.setText(page.title);
        rows = page.rows.get();
        page.at = Math.min(page.at, rows.size() - 1);
        list.removeAllViews();
        for (int i = 0; i < rows.size(); i++) {
            list.addView(createRow(i), Ui.wide(getContext(), i == 0 ? 0 : 3));
        }
        mark();
    }

    private View createRow(int at) {
        Row row = rows.get(at);
        LinearLayout view = Ui.row(getContext());
        view.setBackground(Ui.line(getContext()));
        view.setMinimumHeight(Ui.dp(getContext(), 42));
        int side = Ui.dp(getContext(), 12);
        view.setPadding(side, 0, row.values == null ? side : 0, 0);
        TextView name = Ui.text(getContext(), row.name, 15, Ui.WHITE);
        name.setTypeface(Ui.wordsBold(getContext()));
        view.addView(name, new LinearLayout.LayoutParams(0, Ui.WRAP, 1));
        if (row.values != null) {
            view.addView(createArrow("‹", at, -1));
            TextView value = Ui.text(getContext(), row.values[row.current.getAsInt()], 14, Ui.GOLD_LIGHT);
            value.setTypeface(Ui.wordsBold(getContext()));
            value.setGravity(Gravity.CENTER);
            value.setMinWidth(Ui.dp(getContext(), 74));
            value.setMaxWidth(Ui.dp(getContext(), 150));
            value.setMaxLines(2);
            view.addView(value);
            view.addView(createArrow("›", at, 1));
        }
        view.setContentDescription(row.values == null ? row.name : row.name + ": " + row.values[row.current.getAsInt()]);
        view.setOnClickListener(clicked -> {
            pages.peek().at = at;
            press();
        });
        return view;
    }

    private View createArrow(String sign, int at, int by) {
        TextView arrow = Ui.text(getContext(), sign, 24, Ui.WHITE);
        arrow.setGravity(Gravity.CENTER);
        arrow.setMinWidth(Ui.dp(getContext(), 40));
        arrow.setMinHeight(Ui.dp(getContext(), 42));
        arrow.setContentDescription(by < 0 ? "Previous" : "Next");
        arrow.setOnClickListener(clicked -> {
            pages.peek().at = at;
            change(by);
        });
        return arrow;
    }

    /** Shows which line is chosen, in the game's gold. */
    private void mark() {
        int at = pages.peek().at;
        for (int i = 0; i < list.getChildCount(); i++) {
            LinearLayout view = (LinearLayout) list.getChildAt(i);
            view.setSelected(i == at);
            for (int j = 0; j < view.getChildCount(); j++) {
                boolean isValue = rows.get(i).values != null && j == 2;
                ((TextView) view.getChildAt(j)).setTextColor(i == at ? 0xFF140D02 : isValue ? Ui.GOLD_LIGHT : Color.WHITE);
            }
        }
        about.setText(rows.get(at).about);
        View chosen = list.getChildAt(at);
        chosen.post(() -> chosen.requestRectangleOnScreen(new android.graphics.Rect(0, 0, chosen.getWidth(), chosen.getHeight())));
    }

    private void press() {
        Row row = rows.get(pages.peek().at);
        if (row.action != null) {
            mark();
            row.action.run();
        } else {
            change(1);
        }
    }

    /** The next or the last value of the chosen line. After the last comes the first. */
    private void change(int by) {
        Row row = rows.get(pages.peek().at);
        if (row.values != null) {
            row.choose.accept(Math.floorMod(row.current.getAsInt() + by, row.values.length));
            if (isOpen()) {
                show();
            }
        }
    }

    private void go(int by) {
        Page page = pages.peek();
        page.at = Math.floorMod(page.at + by, rows.size());
        mark();
    }

    // The controller

    /** A key of a controller or a keyboard. Buttons act when they come up, so the game never sees one still held. */
    void onKey(KeyEvent event) {
        boolean isDown = event.getAction() == KeyEvent.ACTION_DOWN;
        switch (event.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_UP:
                if (isDown) {
                    go(-1);
                }
                break;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (isDown) {
                    go(1);
                }
                break;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                if (isDown) {
                    change(-1);
                }
                break;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (isDown) {
                    change(1);
                }
                break;
            case KeyEvent.KEYCODE_BUTTON_A:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_DPAD_CENTER:
                if (!isDown) {
                    press();
                }
                break;
            case KeyEvent.KEYCODE_BUTTON_B:
            case KeyEvent.KEYCODE_ESCAPE:
                if (!isDown) {
                    back();
                }
                break;
            default:
                break;
        }
    }

    /** The stick or a cross that is an axis, which repeats while it is held. */
    void onStick(MotionEvent event) {
        float x = strongest(event, MotionEvent.AXIS_X, MotionEvent.AXIS_HAT_X);
        float y = strongest(event, MotionEvent.AXIS_Y, MotionEvent.AXIS_HAT_Y);
        int now = Math.max(Math.abs(x), Math.abs(y)) < 0.5f ? 0
                : Math.abs(y) >= Math.abs(x) ? (y < 0 ? TouchPad.UP : TouchPad.DOWN) : x < 0 ? TouchPad.LEFT : TouchPad.RIGHT;
        if (now != pushed) {
            stopPush();
            pushed = now;
            if (now != 0) {
                applyPush();
                postDelayed(repeat, FIRST_REPEAT);
            }
        }
    }

    private static float strongest(MotionEvent event, int one, int other) {
        float a = event.getAxisValue(one);
        float b = event.getAxisValue(other);
        return Math.abs(a) >= Math.abs(b) ? a : b;
    }

    private void applyPush() {
        if (pushed == TouchPad.UP || pushed == TouchPad.DOWN) {
            go(pushed == TouchPad.UP ? -1 : 1);
        } else {
            change(pushed == TouchPad.LEFT ? -1 : 1);
        }
    }

    private void repeatPush() {
        if (isOpen() && pushed != 0) {
            applyPush();
            postDelayed(repeat, NEXT_REPEAT);
        }
    }

    private void stopPush() {
        pushed = 0;
        removeCallbacks(repeat);
    }
}
