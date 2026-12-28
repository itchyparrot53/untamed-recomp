package com.untamed.recomp;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Chooses the graphics driver: the phone's own, one of the Turnip drivers, or one from a file. */
public final class DriverActivity extends Activity {
    private static final int PICK = 1;

    private Prefs prefs;
    private LinearLayout page;
    private String notice = "";
    private boolean isBusy;

    private interface Work {
        String run() throws IOException;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = new Prefs(this);
        page = Ui.column(this);
        int side = Ui.dp(this, 32);
        page.setPadding(side, Ui.dp(this, 20), side, Ui.dp(this, 20));
        ScrollView scroll = new ScrollView(this);
        scroll.setFocusable(false);
        scroll.addView(page);
        Backdrop backdrop = new Backdrop(this, false);
        backdrop.addView(scroll, Ui.MATCH, Ui.MATCH);
        Ui.show(this, backdrop);
        show();
    }

    private void show() {
        page.removeAllViews();
        page.addView(Ui.heading(this, "Graphics driver"));
        page.addView(Ui.text(this, "The driver turns the game's drawing into work for the graphics chip. Another one can be much faster, "
                + "or worse. Try one race with each. It counts from the next start of the game.", 14, Ui.TEXT), Ui.wide(this, 4));
        if (!notice.isEmpty()) {
            TextView view = Ui.text(this, notice, 14, Ui.WARNING);
            view.setBackground(Ui.card(this));
            int inside = Ui.dp(this, 10);
            view.setPadding(inside, inside, inside, inside);
            view.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            page.addView(view, Ui.wide(this, 10));
        }
        page.addView(Ui.label(this, "On this device"), Ui.wide(this, 16));
        Button first = addChoice(Drivers.SYSTEM, "The phone's own driver");
        Set<String> here = new HashSet<>();
        List<Drivers.Driver> installed = Drivers.installed(this);
        for (Drivers.Driver driver : installed) {
            here.add(driver.id);
            addChoice(driver.id, driver.name);
        }
        if (Drivers.isPossible()) {
            boolean isTitled = false;
            for (Drivers.Offer offer : Drivers.OFFERS) {
                if (here.contains(offer.id) || android.os.Build.VERSION.SDK_INT < offer.minSdk) {
                    continue;
                }
                if (!isTitled) {
                    page.addView(Ui.label(this, "Get from its maker (about 3 MB each)"), Ui.wide(this, 18));
                    isTitled = true;
                }
                page.addView(Ui.secondary(this, "Get " + offer.name, () -> work("Getting " + offer.name + "…", () -> {
                    Drivers.fetch(this, offer);
                    return offer.id;
                })), Ui.wide(this, 8));
                page.addView(Ui.text(this, offer.about, 13, Ui.QUIET), Ui.wide(this, 2));
            }
            page.addView(Ui.secondary(this, "Add one from a file (.zip)", this::pick), Ui.wide(this, 16));
        } else {
            page.addView(Ui.text(this, "Other drivers are only made for Adreno chips, which this device does not have.", 14, Ui.QUIET),
                    Ui.wide(this, 12));
        }
        if (!prefs.driver().isEmpty()) {
            page.addView(Ui.secondary(this, "Remove the chosen driver", () -> {
                Drivers.remove(this, prefs.driver());
                prefs.setDriver(Drivers.SYSTEM);
                notice = "";
                show();
            }), Ui.wide(this, 8));
        }
        page.addView(Ui.secondary(this, "Back to the main screen", this::finish), Ui.wide(this, 8));
        first.requestFocus();
    }

    private Button addChoice(String id, String name) {
        boolean chosen = prefs.driver().equals(id);
        Button button = Ui.secondary(this, (chosen ? "✓  " : "") + name, () -> {
            prefs.setDriver(id);
            notice = "";
            show();
        });
        Ui.choose(button, chosen);
        page.addView(button, Ui.wide(this, 8));
        return button;
    }

    private void pick() {
        try {
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), PICK);
        } catch (ActivityNotFoundException e) {
            notice = "This device has no Files app to choose with.";
            show();
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == PICK && result == RESULT_OK && data != null && data.getData() != null) {
            work("Reading the file…", () -> {
                try (InputStream in = getContentResolver().openInputStream(data.getData())) {
                    if (in == null) {
                        throw new IOException("no data");
                    }
                    return Drivers.install(this, Drivers.readUpTo(in, 96 << 20), null);
                } catch (SecurityException e) {
                    throw new IOException(e);
                }
            });
        }
    }

    private void work(String what, Work work) {
        if (isBusy) {
            return;
        }
        isBusy = true;
        notice = what;
        show();
        new Thread(() -> {
            String id = null;
            String problem = "";
            try {
                id = work.run();
            } catch (GameBuild.Problem e) {
                problem = e.getMessage();
            } catch (IOException e) {
                android.util.Log.w("untamed", "driver", e);
                problem = "That did not work. Check the internet connection, or get the driver's .zip yourself and add it from the file.";
            }
            String added = id;
            String found = problem;
            runOnUiThread(() -> {
                isBusy = false;
                notice = found;
                if (added != null) {
                    prefs.setDriver(added);
                }
                if (!isDestroyed()) {
                    show();
                }
            });
        }, "driver").start();
    }
}
