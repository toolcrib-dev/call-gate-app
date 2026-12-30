package com.callgate.app;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Works out the numbers on the stats screen. Plain Java with no Android classes. */
public final class Stats {
    /** One screened call. Calls that rang carry no number, only why they rang. */
    public static final class Event {
        public final long time;
        public final String number;
        public final String code;
        public final Rules.Verdict verdict;

        public Event(long time, String number, String code, Rules.Verdict verdict) {
            this.time = time;
            this.number = number == null ? "" : number;
            this.code = code == null ? "" : code;
            this.verdict = verdict;
        }
    }

    public static final class Count {
        public final String key;
        public final int n;
        Count(String key, int n) { this.key = key; this.n = n; }
    }

    public enum Period { DAY, WEEK, MONTH }

    /** One bar: the first day it covers and how many calls were blocked. */
    public static final class Bucket {
        public final LocalDate start;
        public final int n;
        Bucket(LocalDate start, int n) { this.start = start; this.n = n; }
    }

    /** Keys used in place of an area code. */
    public static final String HIDDEN = "hidden", OTHER = "other";

    private final LocalDate today;
    private final DayOfWeek weekStart;
    private final TreeMap<LocalDate, Integer> perDay = new TreeMap<LocalDate, Integer>();
    private final int[] perHour = new int[24];
    private final int[] perWeekday = new int[8];
    private final Map<String, Integer> perCode = new HashMap<String, Integer>();
    private final Map<String, Integer> perNumber = new HashMap<String, Integer>();

    public int blocked;
    /** Counted only from the day the app started keeping track of calls that rang. */
    public int trackedBlocked, trackedRang;

    public Stats(List<Event> events, long now, long trackedSince, ZoneId zone, DayOfWeek weekStart) {
        today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate();
        this.weekStart = weekStart;
        for (Event e : events) {
            boolean tracked = e.time >= trackedSince;
            if (e.verdict.rings) {
                if (tracked) trackedRang++;
                continue;
            }
            blocked++;
            if (tracked) trackedBlocked++;
            ZonedDateTime t = Instant.ofEpochMilli(e.time).atZone(zone);
            add(perDay, t.toLocalDate());
            perHour[t.getHour()]++;
            perWeekday[t.getDayOfWeek().getValue()]++;
            add(perCode, e.verdict == Rules.Verdict.HIDDEN ? HIDDEN : e.code.isEmpty() ? OTHER : e.code);
            if (!e.number.isEmpty()) add(perNumber, Rules.tenDigits(e.number) != null ? Rules.tenDigits(e.number) : e.number);
        }
    }

    private static <K> void add(Map<K, Integer> m, K k) {
        Integer n = m.get(k);
        m.put(k, n == null ? 1 : n + 1);
    }

    private LocalDate periodStart(LocalDate d, Period p) {
        if (p == Period.MONTH) return d.withDayOfMonth(1);
        if (p == Period.WEEK) return d.minusDays((d.getDayOfWeek().getValue() - weekStart.getValue() + 7) % 7);
        return d;
    }

    private static LocalDate step(LocalDate d, Period p, int by) {
        return p == Period.MONTH ? d.plusMonths(by) : p == Period.WEEK ? d.plusWeeks(by) : d.plusDays(by);
    }

    private int between(LocalDate from, LocalDate before) {
        int n = 0;
        for (int v : perDay.subMap(from, before).values()) n += v;
        return n;
    }

    /** Blocked so far in the current day, week or month. */
    public int current(Period p) {
        LocalDate s = periodStart(today, p);
        return between(s, step(s, p, 1));
    }

    /** The last {@code count} days, weeks or months, oldest first, ending with the current one. */
    public List<Bucket> buckets(Period p, int count) {
        List<Bucket> out = new ArrayList<Bucket>();
        LocalDate now = periodStart(today, p);
        for (int i = count - 1; i >= 0; i--) {
            LocalDate s = step(now, p, -i);
            out.add(new Bucket(s, between(s, step(s, p, 1))));
        }
        return out;
    }

    /** Most-blocked first. Keys are area codes, or HIDDEN or OTHER. */
    public List<Count> areaCodes() { return sorted(perCode); }

    private static List<Count> sorted(Map<String, Integer> m) {
        List<Count> out = new ArrayList<Count>();
        for (Map.Entry<String, Integer> e : m.entrySet()) out.add(new Count(e.getKey(), e.getValue()));
        Collections.sort(out, new Comparator<Count>() {
            public int compare(Count a, Count b) { return a.n != b.n ? b.n - a.n : a.key.compareTo(b.key); }
        });
        return out;
    }

    /** The number that tried most, or null if none was blocked twice. */
    public Count mostPersistent() {
        List<Count> l = sorted(perNumber);
        return l.isEmpty() || l.get(0).n < 2 ? null : l.get(0);
    }

    /** The day with the most blocked calls. The earliest wins a tie. Null with no calls. */
    public Bucket recordDay() {
        Bucket best = null;
        for (Map.Entry<LocalDate, Integer> e : perDay.entrySet())
            if (best == null || e.getValue() > best.n) best = new Bucket(e.getKey(), e.getValue());
        return best;
    }

    /** The clear winner's index, or -1 when there is a tie or nothing to count. */
    private static int winner(int[] a) {
        int best = 0;
        boolean tie = false;
        for (int i = 1; i < a.length; i++) {
            if (a[i] > a[best]) { best = i; tie = false; }
            else if (a[i] == a[best]) tie = true;
        }
        return tie || a[best] == 0 ? -1 : best;
    }

    public int busiestHour() { return winner(perHour); }
    public int hourCount(int h) { return perHour[h]; }

    public DayOfWeek busiestWeekday() {
        int w = winner(perWeekday);
        return w < 1 ? null : DayOfWeek.of(w);
    }

    /** Most full days in a row with nothing blocked, since the first blocked call. Today doesn't count yet. */
    public int longestQuietDays() {
        long best = 0;
        LocalDate prev = null;
        for (LocalDate d : perDay.keySet()) {
            if (prev != null) best = Math.max(best, ChronoUnit.DAYS.between(prev, d) - 1);
            prev = d;
        }
        if (prev != null) best = Math.max(best, ChronoUnit.DAYS.between(prev, today) - 1);
        return (int) best;
    }

    public LocalDate firstDay() { return perDay.isEmpty() ? null : perDay.firstKey(); }

    /** Share of screened calls that were blocked, 0 to 100, or -1 before any were tracked. */
    public int blockedPercent() {
        int all = trackedBlocked + trackedRang;
        return all == 0 ? -1 : Math.round(100f * trackedBlocked / all);
    }
}
