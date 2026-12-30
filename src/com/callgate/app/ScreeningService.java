package com.callgate.app;

import android.net.Uri;
import android.telecom.Call;
import android.telecom.CallScreeningService;
import android.telecom.TelecomManager;
import android.util.Log;

/** Android hands each incoming call to this service before the phone rings. */
public class ScreeningService extends CallScreeningService {
    @Override
    public void onScreenCall(Call.Details d) {
        boolean block = false;
        String number = "";
        Rules.Verdict verdict = null;
        try {
            if (d.getCallDirection() == Call.Details.DIRECTION_INCOMING) {
                Uri h = d.getHandle();
                boolean shown = d.getHandlePresentation() == TelecomManager.PRESENTATION_ALLOWED;
                number = h == null || !shown ? "" : h.getSchemeSpecificPart();
                verdict = Contacts.check(this, new Store(this), number);
                block = !verdict.rings;
            }
        } catch (RuntimeException e) {
            // If anything goes wrong, let the phone ring rather than lose a real call.
            Log.e("CallGate", "Screening failed, call allowed", e);
            block = false;
            verdict = null;
        }
        respondToCall(d, new CallResponse.Builder()
                .setDisallowCall(block)
                .setRejectCall(block)
                .setSkipCallLog(false)
                .setSkipNotification(block)
                .build());
        if (verdict == null) return;
        try {
            // After the answer, so slow or broken stats can never hold up a call.
            new Store(this).record(this, System.currentTimeMillis(), number, verdict);
        } catch (RuntimeException e) {
            Log.e("CallGate", "Could not save the call to the stats", e);
        }
    }
}
