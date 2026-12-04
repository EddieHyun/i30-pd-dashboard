package com.veloster.carplayhub;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import com.veloster.carplayhub.usb.UsbBundle;
import com.veloster.carplayhub.usb.UsbInstaller;
import java.io.File;

/**
 * A USB stick mounted: when it carries an i30-update bundle newer than the installed apps, open USB 업데이트 to offer it
 * (nothing installs without a tap there), once per bundle. A stick without the folder, or with an update already
 * installed or already offered, is left alone. If the head unit does not send this broadcast, 내 앱 → USB 업데이트 does
 * the same by hand.
 */
public final class UsbMountReceiver extends BroadcastReceiver {
    /** The mounted volume's directory: only a MEDIA_MOUNTED file: URI whose path (as given, or resolved) is one of the
     *  USB mount points My Apps reads anyway (UsbInstaller.ROOTS), and then that entry itself; anything else under /mnt or
     *  /storage (the map card, the internal storage) is ignored (from upstream dc129be, narrowed). */
    static String mountRoot(Intent intent) {
        if (intent == null || !Intent.ACTION_MEDIA_MOUNTED.equals(intent.getAction())) return null;
        Uri data = intent.getData();
        if (data == null || !"file".equals(data.getScheme()) || data.getPath() == null) return null;
        String path = data.getPath();
        if (path.contains("..")) return null;
        String given = new File(path).getPath();   // no trailing slash
        try { path = new File(path).getCanonicalPath(); } catch (java.io.IOException e) { return null; }
        for (String r : UsbInstaller.ROOTS) if (r.equals(path) || r.equals(given)) return r;
        return null;
    }
    @Override public void onReceive(final Context context, Intent intent) {
        final String root = mountRoot(intent);
        if (root == null || !new File(new File(root, UsbBundle.FOLDER), UsbBundle.MANIFEST).isFile()) return;
        final PendingResult pending = goAsync();
        new Thread(new Runnable() { public void run() {
            try {
                UsbInstaller.Offer o = new UsbInstaller(context).find(root);
                if (o != null && UsbInstaller.firstOffer(context, o))
                    context.startActivity(new Intent(context, UsbUpdateActivity.class).putExtra(UsbUpdateActivity.EXTRA_ROOT, root)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
            } catch (RuntimeException e) {
                com.veloster.diagnostics.ErrorLog.record("usb_update_mount", e);
            } finally { pending.finish(); }
        }}, "usb-update-mount").start();
    }
}
