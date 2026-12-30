package com.callgate.app;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;

public class StatsActivity extends Page {
    private static final int TOP_CODES = 10, SECONDS_PER_CALL = 30, ENOUGH_CALLS = 5;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MMM d", Locale.US);
    private static final DateTimeFormatter LONG_DAY = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US);
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US);
    private static final DateTimeFormatter SHORT_MONTH = DateTimeFormatter.ofPattern("MMM", Locale.US);

    private Store store;
    private Stats.Period period = Stats.Period.DAY;
    private boolean allCodes;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        if (getActionBar() != null) getActionBar().setDisplayHomeAsUpEnabled(true);
    }

    @Override
    void fill() {
        Stats s = stats(store);
        drawTotals(s);
        if (s.blocked == 0) {
            page.addView(text("Nothing blocked yet. The rest shows up after the first blocked call.", 15));
            return;
        }
        drawChart(s);
        drawCodes(s);
        drawFun(s);
        Button reset = flat("Reset stats");
        reset.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { confirmReset(); } });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(28);
        page.addView(reset, lp);
    }

    private void drawTotals(Stats s) {
        heading("Calls blocked");
        LinearLayout r = row();
        r.setBaselineAligned(false);
        tile(r, s.current(Stats.Period.DAY), "Today");
        tile(r, s.current(Stats.Period.WEEK), "This week");
        tile(r, s.current(Stats.Period.MONTH), "This month");
        tile(r, s.blocked, "All time");
        page.addView(r);
    }

    private void tile(LinearLayout r, int n, String label) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(0, dp(8), 0, dp(8));
        t.addView(text(String.format(Locale.US, "%,d", n), 26));
        t.addView(text(label, 13));
        r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
    }

    private void drawChart(Stats s) {
        heading("Over time");
        LinearLayout tabs = row();
        tab(tabs, "Days", Stats.Period.DAY);
        tab(tabs, "Weeks", Stats.Period.WEEK);
        tab(tabs, "Months", Stats.Period.MONTH);
        page.addView(tabs);

        final List<Stats.Bucket> b = s.buckets(period, period == Stats.Period.DAY ? 14 : 12);
        int[] v = new int[b.size()];
        String[] axis = new String[b.size()];
        for (int i = 0; i < v.length; i++) {
            v[i] = b.get(i).n;
            if (period == Stats.Period.MONTH) { if (i % 2 == 1) axis[i] = SHORT_MONTH.format(b.get(i).start); }
            else if ((v.length - 1 - i) % 4 == 0) axis[i] = DAY.format(b.get(i).start);
        }
        final TextView detail = text(describe(b.get(v.length - 1)), 15);
        detail.setTypeface(Typeface.DEFAULT_BOLD);
        detail.setPadding(0, dp(8), 0, dp(4));
        page.addView(detail);
        BarsView chart = new BarsView(this, v, axis, mark(), ink(), new BarsView.OnPick() {
            public void picked(int i) { detail.setText(describe(b.get(i))); }
        });
        StringBuilder spoken = new StringBuilder("Bar chart. ");
        for (Stats.Bucket x : b) spoken.append(describe(x)).append(". ");
        chart.setContentDescription(spoken);
        page.addView(chart, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(170)));
        page.addView(text("Tap a bar to see its count.", 13));
    }

    private void tab(LinearLayout tabs, String label, final Stats.Period p) {
        Button t = flat(label);
        t.setSelected(p == period);
        if (p == period) {
            t.setTypeface(Typeface.DEFAULT_BOLD);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(12));
            bg.setColor(dark ? 0xFF1D3B31 : 0xFFDDF1E8);
            t.setBackground(bg);
        }
        t.setTextColor(ink());
        t.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { period = p; draw(); }
        });
        tabs.addView(t, new LinearLayout.LayoutParams(0, dp(48), 1));
    }

    private String describe(Stats.Bucket b) {
        String when = period == Stats.Period.DAY ? LONG_DAY.format(b.start)
                : period == Stats.Period.WEEK ? DAY.format(b.start) + " to " + DAY.format(b.start.plusDays(6))
                : MONTH.format(b.start);
        return when + ": " + b.n + " blocked";
    }

    private void drawCodes(Stats s) {
        heading("Blocked by area code");
        List<Stats.Count> codes = s.areaCodes();
        int max = codes.get(0).n, shown = allCodes ? codes.size() : Math.min(TOP_CODES, codes.size());
        for (int i = 0; i < shown; i++) codeRow(codes.get(i), max);
        if (codes.size() > TOP_CODES) page.addView(button(allCodes ? "Show fewer" : "Show all " + codes.size(),
                new View.OnClickListener() { public void onClick(View v) { allCodes = !allCodes; draw(); } }));
    }

    private void codeRow(Stats.Count c, int max) {
        String name = c.key.equals(Stats.HIDDEN) ? "Hidden numbers"
                : c.key.equals(Stats.OTHER) ? "International and odd numbers" : c.key + "  " + Places.of(c.key);
        LinearLayout r = row();
        r.setPadding(0, dp(8), 0, dp(4));
        r.addView(text(name, 15), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView n = text(String.valueOf(c.n), 15);
        n.setGravity(Gravity.END);
        r.addView(n);
        page.addView(r);
        LinearLayout track = row();
        View bar = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setColor(mark());
        g.setCornerRadii(new float[] {0, 0, dp(4), dp(4), dp(4), dp(4), 0, 0});
        bar.setBackground(g);
        track.addView(bar, new LinearLayout.LayoutParams(0, dp(8), c.n));
        track.addView(new View(this), new LinearLayout.LayoutParams(0, dp(8), max - c.n));
        page.addView(track);
    }

    private void drawFun(Stats s) {
        heading("Fun facts");
        int minutes = Math.round(s.blocked * SECONDS_PER_CALL / 60f);
        fact("Time saved", minutes < 1 ? "Under a minute" : minutes < 120 ? "About " + plural(minutes, "minute")
                : "About " + Math.round(minutes / 60f) + " hours", "A guess, at " + SECONDS_PER_CALL + " seconds per blocked call");
        if (s.blockedPercent() >= 0) fact("Share of calls blocked", s.blockedPercent() + "%",
                s.trackedBlocked + " blocked and " + s.trackedRang + " rang since "
                        + DAY.format(day(store.trackedSince(this))));
        Stats.Bucket rec = s.recordDay();
        fact("Worst day", LONG_DAY.format(rec.start), rec.n + " blocked");
        if (s.blocked >= ENOUGH_CALLS) {
            int h = s.busiestHour();
            if (h >= 0) fact("Spammers' favorite hour", hour(h) + " to " + hour((h + 1) % 24), s.hourCount(h) + " blocked");
            if (s.busiestWeekday() != null) fact("Spammers' favorite day",
                    s.busiestWeekday().getDisplayName(TextStyle.FULL, Locale.US), null);
        }
        Stats.Count p = s.mostPersistent();
        if (p != null) fact("Most persistent caller", pretty(p.key), "Blocked " + p.n + " times");
        int q = s.longestQuietDays();
        if (q > 0) fact("Longest quiet stretch", plural(q, "day"), "Full days with nothing blocked");
        page.addView(text("Counting blocked calls since " + DAY.format(s.firstDay()) + ".", 13));
    }

    private void fact(String label, String value, String note) {
        TextView l = text(label, 13);
        l.setPadding(0, dp(12), 0, 0);
        page.addView(l);
        TextView v = text(value, 18);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        page.addView(v);
        if (note != null) page.addView(text(note, 14));
    }

    private static LocalDate day(long time) { return Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).toLocalDate(); }
    private static String hour(int h) { return DateTimeFormatter.ofPattern("h a", Locale.US).format(LocalTime.of(h, 0)); }
    private static String plural(int n, String what) { return n + " " + what + (n == 1 ? "" : "s"); }

    private void confirmReset() {
        new AlertDialog.Builder(this).setTitle("Reset stats?")
                .setMessage("This erases all your stats and the blocked calls list. Your area codes stay the same.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Reset", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int i) { store.resetStats(StatsActivity.this); draw(); }
                }).show();
    }
}
