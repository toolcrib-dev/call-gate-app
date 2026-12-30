package com.callgate.app;

import android.Manifest;
import android.app.AlertDialog;
import android.app.role.RoleManager;
import android.content.ActivityNotFoundException;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.provider.Settings;
import android.text.InputFilter;
import android.text.InputType;
import android.text.format.DateUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.util.List;
import java.util.Map;

public class MainActivity extends Page {
    private static final int REQ_CONTACTS = 1, REQ_ROLE = 2;
    private Store store;
    private RoleManager roles;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        roles = getSystemService(RoleManager.class);
    }

    @Override
    protected void onResume() {
        super.onResume();
        draw();
    }

    private boolean isScreener() { return roles != null && roles.isRoleHeld(RoleManager.ROLE_CALL_SCREENING); }

    @Override
    void fill() {
        drawStatus();
        drawStats();
        drawAreaCodes();
        drawChecker();
        drawBlocked();
    }

    private void drawStats() {
        heading("Stats");
        Stats s = stats(store);
        page.addView(text("Blocked: " + s.current(Stats.Period.DAY) + " today, " + s.current(Stats.Period.WEEK)
                + " this week, " + s.current(Stats.Period.MONTH) + " this month", 15));
        page.addView(button("See all stats", new View.OnClickListener() {
            public void onClick(View v) { startActivity(new Intent(MainActivity.this, StatsActivity.class)); }
        }));
    }

    private void drawStatus() {
        boolean contacts = Contacts.canRead(this), role = isScreener(), on = store.enabled();
        boolean ready = contacts && role;
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(16));
        int good = dark ? 0xFF1D3B31 : 0xFFDDF1E8, bad = dark ? 0xFF4A3414 : 0xFFFFEBCB;
        bg.setColor(ready && on ? good : bad);
        card.setBackground(bg);
        page.addView(card);

        String head = !ready ? "Setup is not finished" : on ? "Blocking unknown callers" : "Blocking is off";
        String body = !ready ? "Every call still rings until the steps below are done."
                : on ? "Only your contacts and the area codes you turn on will ring."
                : "Every call rings.";
        TextView h = text(head, 20);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(h);
        card.addView(text(body, 15));

        if (!contacts) card.addView(button("Let it read your contacts", new View.OnClickListener() {
            public void onClick(View v) { requestPermissions(new String[] {Manifest.permission.READ_CONTACTS}, REQ_CONTACTS); }
        }));
        if (!role) card.addView(button("Make this the call screening app", new View.OnClickListener() {
            public void onClick(View v) { askForRole(); }
        }));
        if (ready) {
            Switch s = new Switch(this);
            s.setText("Block unknown callers");
            s.setTextSize(16);
            s.setMinHeight(dp(52));
            s.setChecked(on);
            s.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                public void onCheckedChanged(CompoundButton v, boolean c) { store.setEnabled(c); redraw(); }
            });
            card.addView(s);
        }
    }

    private void drawAreaCodes() {
        heading("Area codes that can ring");
        for (final Map.Entry<String, Boolean> e : store.areaCodes().entrySet()) {
            final String code = e.getKey();
            LinearLayout row = row();
            Switch s = new Switch(this);
            s.setText(code);
            s.setTextSize(18);
            s.setMinHeight(dp(52));
            s.setChecked(e.getValue());
            s.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                public void onCheckedChanged(CompoundButton v, boolean c) { store.setAreaCode(code, c); redraw(); }
            });
            row.addView(s, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            Button del = flat("Remove");
            del.setContentDescription("Remove area code " + code);
            del.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { store.removeAreaCode(code); draw(); }
            });
            row.addView(del);
            page.addView(row);
        }
        if (store.areaCodes().isEmpty()) page.addView(text("None. Only contacts can ring.", 15));

        LinearLayout row = row();
        final EditText in = new EditText(this);
        in.setHint("Area code, like 312");
        in.setInputType(InputType.TYPE_CLASS_NUMBER);
        in.setFilters(new InputFilter[] {new InputFilter.LengthFilter(3)});
        row.addView(in, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        row.addView(button("Add", new View.OnClickListener() {
            public void onClick(View v) {
                String code = in.getText().toString();
                if (!Rules.isValidAreaCode(code)) { in.setError("Enter a 3-digit US area code"); return; }
                store.setAreaCode(code, true);
                draw();
            }
        }));
        page.addView(row);
    }

    private void drawChecker() {
        heading("Test a number");
        LinearLayout row = row();
        final EditText in = new EditText(this);
        in.setHint("Phone number");
        in.setInputType(InputType.TYPE_CLASS_PHONE);
        row.addView(in, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        final TextView out = text("See what would happen if this number called.", 15);
        row.addView(button("Test", new View.OnClickListener() {
            public void onClick(View v) {
                String n = in.getText().toString();
                if (Rules.clean(n).replace("+", "").isEmpty()) { in.setError("Enter a number"); return; }
                Rules.Verdict r = isScreener() ? Contacts.check(MainActivity.this, store, n) : Rules.Verdict.NOT_READY;
                out.setText((r.rings ? "Would ring: " : "Would be blocked: ") + r.reason + ".");
            }
        }));
        page.addView(row);
        page.addView(out);
    }

    private void drawBlocked() {
        List<Store.Entry> log = store.blocked(this);
        heading("Blocked calls");
        if (log.isEmpty()) { page.addView(text("None yet.", 15)); return; }
        page.addView(text("Tap a call to allow it or call back.", 15));
        for (final Store.Entry e : log) {
            CharSequence when = DateUtils.formatDateTime(this, e.time, DateUtils.FORMAT_SHOW_DATE
                    | DateUtils.FORMAT_SHOW_TIME | DateUtils.FORMAT_ABBREV_ALL);
            TextView t = text(pretty(e.number) + "\n" + when, 16);
            t.setPadding(0, dp(10), 0, dp(10));
            t.setMinHeight(dp(56));
            if (!e.number.isEmpty()) t.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { showActions(e.number); }
            });
            page.addView(t);
        }
        page.addView(text("Clearing this list doesn't change your stats.", 14));
        page.addView(button("Clear this list", new View.OnClickListener() {
            public void onClick(View v) { store.clearBlocked(); draw(); }
        }));
    }

    private void showActions(final String number) {
        final String code = Rules.areaCode(number);
        final boolean offerCode = code != null && !store.allowedAreaCodes().contains(code);
        String[] items = offerCode
                ? new String[] {"Add to contacts", "Call back", "Allow all of area code " + code}
                : new String[] {"Add to contacts", "Call back"};
        new AlertDialog.Builder(this).setTitle(pretty(number)).setItems(items, new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface d, int i) {
                if (i == 0) open(new Intent(ContactsContract.Intents.Insert.ACTION, ContactsContract.Contacts.CONTENT_URI)
                        .putExtra(ContactsContract.Intents.Insert.PHONE, number));
                else if (i == 1) open(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)));
                else { store.setAreaCode(code, true); draw(); }
            }
        }).show();
    }

    private void askForRole() {
        if (roles == null || !roles.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
            Toast.makeText(this, "This phone does not support call screening apps.", Toast.LENGTH_LONG).show();
            return;
        }
        startActivityForResult(roles.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING), REQ_ROLE);
    }

    @Override
    protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (req == REQ_ROLE && !isScreener()) {
            // Android stops showing its prompt after repeated refusals. This screen always works.
            Toast.makeText(this, "Open \"Caller ID & spam app\" and pick Call Gate.", Toast.LENGTH_LONG).show();
            open(new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS));
        }
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
        boolean ok = res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED;
        if (!ok && res.length > 0 && !shouldShowRequestPermissionRationale(Manifest.permission.READ_CONTACTS)) {
            Toast.makeText(this, "Open Permissions, then Contacts, and tap Allow.", Toast.LENGTH_LONG).show();
            open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null)));
        }
        draw();
    }

    private void open(Intent i) {
        try { startActivity(i); }
        catch (ActivityNotFoundException e) { Toast.makeText(this, "No app can do that.", Toast.LENGTH_SHORT).show(); }
    }
}
