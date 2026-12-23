package com.callgate.app;

import java.util.Collection;

/** The screening decision. Plain Java with no Android classes, so it can be tested anywhere. */
public final class Rules {
    public enum Verdict {
        OFF(true, "blocking is off"),
        NOT_READY(true, "setup is not finished"),
        CONTACT(true, "in your contacts"),
        AREA_CODE(true, "allowed area code"),
        HIDDEN(false, "hidden number"),
        UNKNOWN(false, "not a contact or an allowed area code");

        public final boolean rings;
        public final String reason;
        Verdict(boolean rings, String reason) { this.rings = rings; this.reason = reason; }
    }

    private Rules() {}

    /** Keeps the digits and a leading +. Drops anything after an @ (Wi-Fi calls can look like that). */
    public static String clean(String raw) {
        if (raw == null) return "";
        int at = raw.indexOf('@');
        if (at >= 0) raw = raw.substring(0, at);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c >= '0' && c <= '9') b.append(c);
            else if (c == '+' && b.length() == 0) b.append(c);
        }
        return b.toString();
    }

    /** The 10-digit US/Canada number, or null when the number is foreign, short or malformed. */
    public static String tenDigits(String raw) {
        String n = clean(raw);
        if (n.startsWith("+")) {
            // +312... is the Netherlands, not area code 312, so only +1 counts here.
            return n.length() == 12 && n.startsWith("+1") ? n.substring(2) : null;
        }
        if (n.length() == 11 && n.startsWith("1")) return n.substring(1);
        return n.length() == 10 ? n : null;
    }

    public static String areaCode(String raw) {
        String t = tenDigits(raw);
        return t == null ? null : t.substring(0, 3);
    }

    /** US/Canada area codes are three digits and never start with 0 or 1. */
    public static boolean isValidAreaCode(String s) {
        return s != null && s.matches("[2-9][0-9]{2}");
    }

    public static Verdict decide(boolean enabled, boolean canReadContacts, String number,
                                 boolean isContact, Collection<String> allowedAreaCodes) {
        if (!enabled) return Verdict.OFF;
        // Without contacts access a contact could be blocked by mistake, so nothing is blocked.
        if (!canReadContacts) return Verdict.NOT_READY;
        if (clean(number).replace("+", "").isEmpty()) return Verdict.HIDDEN;
        if (isContact) return Verdict.CONTACT;
        String code = areaCode(number);
        if (code != null && allowedAreaCodes.contains(code)) return Verdict.AREA_CODE;
        return Verdict.UNKNOWN;
    }
}
