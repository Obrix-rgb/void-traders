package dev.obrix.voidtraders;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Yeni sürüm kurulup uygulama ilk kez açılınca indirilen APK'yı siler (yer kaplamasın). */
public final class YenilendiAl extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        try {
            if (context != null) Guncelleme.temizle(context);
        } catch (Exception ignored) {
        }
    }
}
