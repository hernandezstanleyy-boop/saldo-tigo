package sv.saldotigo;

import android.Manifest;
import android.app.AppOpsManager;
import android.app.usage.NetworkStats;
import android.app.usage.NetworkStatsManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.os.Build;
import android.os.Process;
import android.telephony.TelephonyManager;

/**
 * Lee el contador de datos móviles del propio teléfono (el mismo de Ajustes > Uso de datos).
 * Necesita el permiso especial "Acceso a datos de uso".
 */
final class UsoDatos {

    private UsoDatos() {
    }

    @SuppressWarnings("deprecation")
    static boolean tienePermiso(Context ctx) {
        AppOpsManager ops = (AppOpsManager) ctx.getSystemService(Context.APP_OPS_SERVICE);
        if (ops == null) {
            return false;
        }
        int modo;
        if (Build.VERSION.SDK_INT >= 29) {
            modo = ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.getPackageName());
        } else {
            modo = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.getPackageName());
        }
        if (modo == AppOpsManager.MODE_DEFAULT) {
            return ctx.checkCallingOrSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS)
                    == PackageManager.PERMISSION_GRANTED;
        }
        return modo == AppOpsManager.MODE_ALLOWED;
    }

    /** En Android 9 o menos también hace falta el permiso de teléfono para leer el contador. */
    static boolean necesitaPermisoTelefono() {
        return Build.VERSION.SDK_INT < 29;
    }

    /**
     * Bytes de datos móviles (subida + bajada) usados desde {@code desde} hasta ahora.
     * Devuelve -1 si no se puede medir.
     */
    @SuppressWarnings({"deprecation", "MissingPermission", "HardwareIds"})
    static long bytesMovilesDesde(Context ctx, long desde) {
        if (desde <= 0 || !tienePermiso(ctx)) {
            return -1;
        }
        NetworkStatsManager nsm = (NetworkStatsManager) ctx.getSystemService(Context.NETWORK_STATS_SERVICE);
        if (nsm == null) {
            return -1;
        }
        String subscriberId = null;
        if (necesitaPermisoTelefono()) {
            if (ctx.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
                return -1;
            }
            TelephonyManager tm = (TelephonyManager) ctx.getSystemService(Context.TELEPHONY_SERVICE);
            if (tm != null) {
                subscriberId = tm.getSubscriberId();
            }
        }
        try {
            NetworkStats.Bucket b = nsm.querySummaryForDevice(
                    ConnectivityManager.TYPE_MOBILE, subscriberId, desde, System.currentTimeMillis());
            if (b == null) {
                return 0;
            }
            return Math.max(0, b.getRxBytes()) + Math.max(0, b.getTxBytes());
        } catch (Exception e) {
            return -1;
        }
    }
}
