package com.parham.bonbastwidget;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Alarms are cleared on reboot and on app update; re-arm them and refresh once. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(action)
                && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            return;
        }
        if (!UpdateScheduler.hasWidgets(context)) return;
        UpdateScheduler.schedule(context);
        final PendingResult pending = goAsync();
        PriceRepository.refresh(context, PriceRepository.Mode.IF_STALE, error -> pending.finish());
    }
}
