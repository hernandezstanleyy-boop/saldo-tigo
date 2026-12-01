package sv.saldotigo;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Recibe el toque en la flechita del widget.
 * Si el código de Tigo ya funcionó antes, vuelve a consultar; si no, solo recalcula con el contador.
 */
public class RefrescarReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (SaldoStore.ussdFunciona(context)
                && ConsultaUssd.tienePermiso(context)
                && !SaldoStore.estaConsultando(context)) {
            final PendingResult pendiente = goAsync();
            ConsultaUssd.consultar(context, (ok, mensaje) -> pendiente.finish());
        } else {
            SaldoWidget.actualizarTodos(context);
        }
    }
}
