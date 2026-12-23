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
        try {
            if (d.getCallDirection() == Call.Details.DIRECTION_INCOMING) {
                Uri h = d.getHandle();
                boolean shown = d.getHandlePresentation() == TelecomManager.PRESENTATION_ALLOWED;
                String number = h == null || !shown ? "" : h.getSchemeSpecificPart();
                Store store = new Store(this);
                block = !Contacts.check(this, store, number).rings;
                if (block) store.addBlocked(System.currentTimeMillis(), number);
            }
        } catch (RuntimeException e) {
            // If anything goes wrong, let the phone ring rather than lose a real call.
            Log.e("CallGate", "Screening failed, call allowed", e);
            block = false;
        }
        respondToCall(d, new CallResponse.Builder()
                .setDisallowCall(block)
                .setRejectCall(block)
                .setSkipCallLog(false)
                .setSkipNotification(block)
                .build());
    }
}
