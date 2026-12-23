package com.callgate.app;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Settings and the blocked-call list, kept only on this phone. */
final class Store {
    private static final int MAX_LOG = 200;
    private final SharedPreferences p;

    static final class Entry {
        final long time;
        final String number;
        Entry(long time, String number) { this.time = time; this.number = number; }
    }

    Store(Context c) { p = c.getSharedPreferences("callgate", Context.MODE_PRIVATE); }

    boolean enabled() { return p.getBoolean("enabled", true); }
    void setEnabled(boolean on) { p.edit().putBoolean("enabled", on).commit(); }

    /** Area code to on/off, in number order. Stored as "312:1,646:0". */
    TreeMap<String, Boolean> areaCodes() {
        TreeMap<String, Boolean> m = new TreeMap<String, Boolean>();
        for (String s : p.getString("codes", "").split(",")) {
            if (s.length() == 5) m.put(s.substring(0, 3), s.charAt(4) == '1');
        }
        return m;
    }

    void setAreaCode(String code, boolean on) {
        TreeMap<String, Boolean> m = areaCodes();
        m.put(code, on);
        saveCodes(m);
    }

    void removeAreaCode(String code) {
        TreeMap<String, Boolean> m = areaCodes();
        m.remove(code);
        saveCodes(m);
    }

    private void saveCodes(Map<String, Boolean> m) {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, Boolean> e : m.entrySet()) {
            if (b.length() > 0) b.append(',');
            b.append(e.getKey()).append(':').append(e.getValue() ? '1' : '0');
        }
        p.edit().putString("codes", b.toString()).commit();
    }

    Set<String> allowedAreaCodes() {
        Set<String> s = new HashSet<String>();
        for (Map.Entry<String, Boolean> e : areaCodes().entrySet()) if (e.getValue()) s.add(e.getKey());
        return s;
    }

    /** Newest first. */
    List<Entry> blocked() {
        List<Entry> out = new ArrayList<Entry>();
        for (String line : p.getString("log", "").split("\n")) {
            int bar = line.indexOf('|');
            if (bar > 0) out.add(new Entry(Long.parseLong(line.substring(0, bar)), line.substring(bar + 1)));
        }
        return out;
    }

    void addBlocked(long time, String number) {
        StringBuilder b = new StringBuilder().append(time).append('|').append(Rules.clean(number));
        int n = 1;
        for (Entry e : blocked()) {
            if (n++ >= MAX_LOG) break;
            b.append('\n').append(e.time).append('|').append(e.number);
        }
        p.edit().putString("log", b.toString()).commit();
    }

    void clearBlocked() { p.edit().remove("log").commit(); }
}
