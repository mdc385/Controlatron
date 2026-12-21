package com.mouha.switchpad.rust;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Bundle;

/**
 * Small invisible activity used as the PackageInstaller status receiver.
 *
 * Android blocks background activity starts (Android 10 and newer), so a
 * broadcast receiver cannot reopen the app after the update. Android's
 * installer is on screen while it sends this PendingIntent, so starting an
 * activity through it is allowed: this activity shows the install
 * confirmation and reopens Controlatron after the update.
 */
public class UpdateActivity extends Activity {

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Intent in = getIntent();
        int status = in == null ? Integer.MIN_VALUE
                : in.getIntExtra(PackageInstaller.EXTRA_STATUS, Integer.MIN_VALUE);
        UpdateBridge.log("install status=" + status);
        try {
            if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent confirm = in.getParcelableExtra(Intent.EXTRA_INTENT);
                if (confirm != null) {
                    confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(confirm);
                }
            } else if (status == PackageInstaller.STATUS_SUCCESS) {
                UpdateBridge.onInstallSuccess(this);
                Intent launch = getPackageManager().getLaunchIntentForPackage(getPackageName());
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    startActivity(launch);
                }
            } else {
                String msg = in == null ? null
                        : in.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
                UpdateBridge.onInstallFailed(msg == null ? ("status " + status) : msg, status);
            }
        } catch (Throwable t) {
            UpdateBridge.log("install activity failed: " + t);
        }
        finish();
    }
}
