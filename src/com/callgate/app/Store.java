package com.callgate.app;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Settings and call history, kept only on this phone. */
final class Store {
    private static final int MAX_LIST = 200;
    private static Db db;
    private final SharedPreferences p;

    static final class Entry {
        final long time;
        final String number;
        Entry(long time, String number) { this.time = time; this.number = number; }
    }

    private static final class Db extends SQLiteOpenHelper {
        Db(Context c) { super(c, "calls.db", null, 1); }
        @Override public void onCreate(SQLiteDatabase d) {
            d.execSQL("CREATE TABLE calls (time INTEGER NOT NULL, number TEXT NOT NULL, code TEXT NOT NULL, verdict TEXT NOT NULL)");
            d.execSQL("CREATE INDEX calls_time ON calls (time)");
        }
        @Override public void onUpgrade(SQLiteDatabase d, int from, int to) {}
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

    /** Opens the history. The first time, brings over the blocked list that version 1.0 kept in settings. */
    private SQLiteDatabase history(Context c) {
        if (db == null) db = new Db(c.getApplicationContext());
        SQLiteDatabase d = db.getWritableDatabase();
        if (!p.contains("since")) {
            d.beginTransaction();
            try {
                d.delete("calls", null, null);
                for (String line : p.getString("log", "").split("\n")) {
                    int bar = line.indexOf('|');
                    if (bar <= 0) continue;
                    String number = line.substring(bar + 1);
                    insert(d, Long.parseLong(line.substring(0, bar)), number,
                            number.isEmpty() ? Rules.Verdict.HIDDEN : Rules.Verdict.UNKNOWN);
                }
                d.setTransactionSuccessful();
            } finally {
                d.endTransaction();
            }
            p.edit().putLong("since", System.currentTimeMillis()).remove("log").commit();
        }
        return d;
    }

    private static void insert(SQLiteDatabase d, long time, String number, Rules.Verdict v) {
        String code = v == Rules.Verdict.CONTACT ? null : Rules.areaCode(number);
        ContentValues row = new ContentValues();
        row.put("time", time);
        row.put("number", v.rings ? "" : Rules.clean(number));
        row.put("code", code == null ? "" : code);
        row.put("verdict", v.name());
        d.insertOrThrow("calls", null, row);
    }

    /** Remembers a screened call. For calls that rang, the number itself is not kept. */
    void record(Context c, long time, String number, Rules.Verdict v) {
        if (v == Rules.Verdict.OFF || v == Rules.Verdict.NOT_READY) return;
        insert(history(c), time, number, v);
    }

    /** When the app began counting calls that rang as well as blocked ones. */
    long trackedSince(Context c) {
        history(c);
        return p.getLong("since", 0);
    }

    List<Stats.Event> events(Context c) {
        List<Stats.Event> out = new ArrayList<Stats.Event>();
        Cursor q = history(c).rawQuery("SELECT time, number, code, verdict FROM calls", null);
        try {
            while (q.moveToNext()) out.add(new Stats.Event(q.getLong(0), q.getString(1), q.getString(2),
                    Rules.Verdict.valueOf(q.getString(3))));
        } finally {
            q.close();
        }
        return out;
    }

    /** The blocked list, newest first. */
    List<Entry> blocked(Context c) {
        List<Entry> out = new ArrayList<Entry>();
        Cursor q = history(c).rawQuery("SELECT time, number FROM calls WHERE verdict IN ('UNKNOWN','HIDDEN') AND time > ?"
                + " ORDER BY time DESC LIMIT " + MAX_LIST, new String[] {String.valueOf(p.getLong("cleared", 0))});
        try {
            while (q.moveToNext()) out.add(new Entry(q.getLong(0), q.getString(1)));
        } finally {
            q.close();
        }
        return out;
    }

    /** Empties the list on the main screen. The calls still count in the stats. */
    void clearBlocked() { p.edit().putLong("cleared", System.currentTimeMillis()).commit(); }

    void resetStats(Context c) {
        history(c).delete("calls", null, null);
        p.edit().putLong("since", System.currentTimeMillis()).commit();
    }
}
