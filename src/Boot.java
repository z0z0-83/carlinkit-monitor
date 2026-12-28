package org.example.carlinkit.monitor;

import android.content.*;
import android.provider.Settings;

public final class Boot extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i){
        if(!Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()) || !Options.prefs(c).getBoolean("boot",false)
                || !Settings.canDrawOverlays(c))return;
        try{c.startForegroundService(new Intent(c,Monitor.class).setAction("boot"));}
        catch(IllegalStateException|SecurityException ignored){/* Ручной запуск остаётся доступен. */}
    }
}
