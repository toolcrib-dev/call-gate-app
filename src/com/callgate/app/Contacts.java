package com.callgate.app;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.ContactsContract.PhoneLookup;
import java.util.LinkedHashSet;
import java.util.Set;

final class Contacts {
    private Contacts() {}

    static boolean canRead(Context c) {
        return c.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED;
    }

    /** Looks the number up with and without +1, so it doesn't matter how the contact was saved. */
    static boolean contains(Context c, String number) {
        Set<String> forms = new LinkedHashSet<String>();
        forms.add(Rules.clean(number));
        String ten = Rules.tenDigits(number);
        if (ten != null) {
            forms.add("+1" + ten);
            forms.add("1" + ten);
            forms.add(ten);
        }
        for (String f : forms) {
            if (f.isEmpty() || f.equals("+")) continue;
            Uri uri = Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(f));
            Cursor cur = c.getContentResolver().query(uri, new String[] {PhoneLookup._ID}, null, null, null);
            if (cur == null) throw new IllegalStateException("contacts unavailable");
            try {
                if (cur.moveToFirst()) return true;
            } finally {
                cur.close();
            }
        }
        return false;
    }

    static Rules.Verdict check(Context c, Store s, String number) {
        boolean can = canRead(c);
        boolean contact = can && s.enabled() && contains(c, number);
        return Rules.decide(s.enabled(), can, number, contact, s.allowedAreaCodes());
    }
}
