package com.callgate.app;

import com.callgate.app.Rules.Verdict;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

public class StatsTest {
    static final ZoneId Z = ZoneId.of("America/New_York");
    static int run, failed;
    static List<Stats.Event> ev = new ArrayList<Stats.Event>();

    static void eq(String what, Object want, Object got) {
        run++;
        if (want == null ? got != null : !want.equals(got)) { failed++; System.out.println("FAIL " + what + ": want " + want + ", got " + got); }
    }
    static long at(String local) { return java.time.LocalDateTime.parse(local).atZone(Z).toInstant().toEpochMilli(); }
    static void call(String local, String number, Verdict v) {
        ev.add(new Stats.Event(at(local), v.rings ? "" : number, v == Verdict.CONTACT ? "" : Rules.areaCode(number), v));
    }
    static Stats stats(String now, String since) { return new Stats(ev, at(now), at(since), Z, DayOfWeek.SUNDAY); }

    public static void main(String[] a) {
        Stats none = stats("2026-12-30T12:00", "2026-12-01T00:00");
        eq("empty total", 0, none.blocked);
        eq("empty percent", -1, none.blockedPercent());
        eq("empty record", null, none.recordDay());
        eq("empty hour", -1, none.busiestHour());
        eq("empty weekday", null, none.busiestWeekday());
        eq("empty quiet", 0, none.longestQuietDays());
        eq("empty codes", 0, none.areaCodes().size());
        eq("empty buckets", 14, none.buckets(Stats.Period.DAY, 14).size());

        call("2026-11-30T22:59", "+12125550100", Verdict.UNKNOWN);   // last month
        call("2026-12-20T00:00", "+12125550100", Verdict.UNKNOWN);   // Sunday
        call("2026-12-26T23:30", "2125550100", Verdict.UNKNOWN);     // Saturday, same caller without +1
        call("2026-12-27T01:10", "+18005550199", Verdict.UNKNOWN);   // Sunday, new week
        call("2026-12-30T09:05", "", Verdict.HIDDEN);
        call("2026-12-30T09:50", "+442071234567", Verdict.UNKNOWN);
        call("2026-12-30T10:00", "", Verdict.CONTACT);
        call("2026-12-30T11:00", "+13125550123", Verdict.AREA_CODE);
        call("2026-12-01T11:00", "+13125550123", Verdict.AREA_CODE); // before tracking began
        Stats s = stats("2026-12-30T12:00", "2026-12-27T00:00");
        eq("total", 6, s.blocked);
        eq("today", 2, s.current(Stats.Period.DAY));
        eq("this week", 3, s.current(Stats.Period.WEEK));
        eq("this month", 5, s.current(Stats.Period.MONTH));
        eq("percent since tracking", 60, s.blockedPercent());
        eq("rang", 2, s.trackedRang);

        List<Stats.Bucket> w = s.buckets(Stats.Period.WEEK, 2);
        eq("week start", LocalDate.of(2026, 12, 20), w.get(0).start);
        eq("last week, Sunday to Saturday", 2, w.get(0).n);
        eq("current week", 3, w.get(1).n);
        List<Stats.Bucket> m = s.buckets(Stats.Period.MONTH, 12);
        eq("months across a year", LocalDate.of(2026, 1, 1), m.get(0).start);
        eq("November", 1, m.get(10).n);
        int days = 0;
        for (Stats.Bucket b : s.buckets(Stats.Period.DAY, 14)) days += b.n;
        eq("14 days", 5, days);

        eq("top code", "212", s.areaCodes().get(0).key);
        eq("top code count", 3, s.areaCodes().get(0).n);
        int all = 0;
        for (Stats.Count c : s.areaCodes()) all += c.n;
        eq("codes add up", s.blocked, all);
        eq("persistent caller, with and without +1", "2125550100", s.mostPersistent().key);
        eq("persistent count", 3, s.mostPersistent().n);
        eq("record day", LocalDate.of(2026, 12, 30), s.recordDay().start);
        eq("busiest hour", 9, s.busiestHour());
        eq("weekday tie", null, s.busiestWeekday());
        eq("quiet stretch", 19, s.longestQuietDays());
        eq("quiet up to yesterday", 40, stats("2027-02-09T08:00", "2026-12-27T00:00").longestQuietDays());
        eq("month rolls over", 0, stats("2027-01-01T00:01", "2026-12-27T00:00").current(Stats.Period.MONTH));

        ev.clear();
        for (String d : new String[] {"2026-10-31T12:00", "2026-11-01T01:30", "2026-11-01T23:30", "2026-11-02T00:30"}) call(d, "+12125550100", Verdict.UNKNOWN);
        Stats dst = stats("2026-11-02T12:00", "2026-10-01T00:00");
        eq("25-hour day", 2, dst.buckets(Stats.Period.DAY, 3).get(1).n);

        eq("place", "New York", Places.of("212"));
        eq("last place in a list", "New York", Places.of("934"));
        eq("toll-free", "Toll-free", Places.of("800"));
        eq("unknown place", "", Places.of("999"));
        System.out.println("Stats: " + run + " checks, " + failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }
}
