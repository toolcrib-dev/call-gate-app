package com.callgate.app;

import android.app.Activity;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.os.Bundle;
import android.telephony.PhoneNumberUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.time.ZoneId;
import java.time.temporal.WeekFields;
import java.util.Locale;

/** A scrolling screen that is redrawn from scratch whenever something changes. */
abstract class Page extends Activity {
    LinearLayout page;
    boolean dark;
    private ScrollView scroll;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(8), dp(20), dp(40));
        scroll = new ScrollView(this);
        scroll.addView(page);
        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        draw();
    }

    /** Adds this screen's views to {@link #page}. */
    abstract void fill();

    final void draw() {
        final int y = scroll.getScrollY();
        page.removeAllViews();
        fill();
        scroll.post(new Runnable() { public void run() { scroll.scrollTo(0, y); } });
    }

    /** Lets a switch finish its own event before the page is rebuilt. */
    final void redraw() { page.post(new Runnable() { public void run() { draw(); } }); }

    final Stats stats(Store store) {
        return new Stats(store.events(this), System.currentTimeMillis(), store.trackedSince(this),
                ZoneId.systemDefault(), WeekFields.of(Locale.getDefault()).getFirstDayOfWeek());
    }

    static String pretty(String n) {
        if (n.isEmpty()) return "Hidden number";
        String ten = Rules.tenDigits(n);
        String f = PhoneNumberUtils.formatNumber(ten != null ? ten : n, Locale.US.getCountry());
        return f == null ? n : f;
    }

    final void heading(String s) {
        TextView t = text(s, 18);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(28), 0, dp(4));
        t.setAccessibilityHeading(true);
        page.addView(t);
    }

    final int ink() { return dark ? 0xFFF1F1F1 : 0xFF1C1C1C; }
    final int mark() { return dark ? 0xFF3FAF8A : 0xFF12805C; }

    final TextView text(String s, int sp) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(ink());
        return t;
    }

    final LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }

    final Button button(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        return b;
    }

    final Button flat(String s) {
        Button b = new Button(this, null, android.R.attr.borderlessButtonStyle);
        b.setText(s);
        b.setAllCaps(false);
        return b;
    }

    final int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
