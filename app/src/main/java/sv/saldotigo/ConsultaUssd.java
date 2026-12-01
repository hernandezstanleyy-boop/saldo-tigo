package sv.saldotigo;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.telephony.SubscriptionManager;
import android.telephony.TelephonyManager;

/**
 * Marca el código de Tigo (por ejemplo *725#) sin abrir el marcador,
 * lee la respuesta y guarda los megas.
 */
final class ConsultaUssd {

    interface Listo {
        void alTerminar(boolean ok, String mensaje);
    }

    private static final long ESPERA_MAXIMA_MS = 30_000L;

    private ConsultaUssd() {
    }

    static boolean tienePermiso(Context ctx) {
        return ctx.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressWarnings("MissingPermission")
    static void consultar(Context ctx, final Listo listo) {
        final Context app = ctx.getApplicationContext();
        if (!tienePermiso(app)) {
            listo.alTerminar(false, app.getString(R.string.ussd_sin_permiso));
            return;
        }
        if (SaldoStore.estaConsultando(app)) {
            listo.alTerminar(false, app.getString(R.string.ussd_ocupado));
            return;
        }
        TelephonyManager tm = (TelephonyManager) app.getSystemService(Context.TELEPHONY_SERVICE);
        if (tm == null) {
            listo.alTerminar(false, app.getString(R.string.ussd_no_disponible));
            return;
        }
        // Con dos SIM, consulta la que se usa para datos.
        int subId = SubscriptionManager.getDefaultDataSubscriptionId();
        if (subId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
            TelephonyManager porSim = tm.createForSubscriptionId(subId);
            if (porSim != null) {
                tm = porSim;
            }
        }

        final String codigo = SaldoStore.codigoUssd(app);
        final Handler handler = new Handler(Looper.getMainLooper());
        final boolean[] terminado = {false};

        SaldoStore.marcarConsultando(app, true);
        SaldoWidget.actualizarTodos(app);

        final Runnable sinRespuesta = new Runnable() {
            @Override
            public void run() {
                if (terminado[0]) {
                    return;
                }
                terminado[0] = true;
                SaldoStore.marcarConsultando(app, false);
                SaldoWidget.actualizarTodos(app);
                listo.alTerminar(false, app.getString(R.string.ussd_sin_respuesta));
            }
        };
        handler.postDelayed(sinRespuesta, ESPERA_MAXIMA_MS);

        TelephonyManager.UssdResponseCallback callback = new TelephonyManager.UssdResponseCallback() {
            @Override
            public void onReceiveUssdResponse(TelephonyManager telephonyManager, String request, CharSequence response) {
                if (terminado[0]) {
                    return;
                }
                terminado[0] = true;
                handler.removeCallbacks(sinRespuesta);

                String texto = response == null ? "" : response.toString();
                SaldoParser.Resultado r = SaldoParser.leer(texto);
                SaldoStore.guardarRespuesta(app, texto, r.sirve());
                if (r.sirve()) {
                    SaldoStore.guardarDeTigo(app, r);
                }
                SaldoStore.marcarConsultando(app, false);
                SaldoWidget.actualizarTodos(app);
                listo.alTerminar(r.sirve(), app.getString(r.sirve() ? R.string.ussd_ok : R.string.ussd_sin_megas));
            }

            @Override
            public void onReceiveUssdResponseFailed(TelephonyManager telephonyManager, String request, int failureCode) {
                if (terminado[0]) {
                    return;
                }
                terminado[0] = true;
                handler.removeCallbacks(sinRespuesta);
                SaldoStore.marcarConsultando(app, false);
                SaldoWidget.actualizarTodos(app);
                listo.alTerminar(false, app.getString(R.string.ussd_fallo, failureCode));
            }
        };

        try {
            tm.sendUssdRequest(codigo, callback, handler);
        } catch (RuntimeException e) {
            terminado[0] = true;
            handler.removeCallbacks(sinRespuesta);
            SaldoStore.marcarConsultando(app, false);
            SaldoWidget.actualizarTodos(app);
            listo.alTerminar(false, app.getString(R.string.ussd_no_disponible));
        }
    }
}
