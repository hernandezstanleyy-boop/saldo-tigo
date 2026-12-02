package sv.saldotigo;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.RemoteViews;

/** El widget de la pantalla de inicio. Se actualiza solo cada 30 minutos. */
public class SaldoWidget extends AppWidgetProvider {

    private static final int COLOR_NORMAL = 0xFFFFFFFF;
    private static final int COLOR_POCO = 0xFFFFB74D;
    private static final long POCOS_MEGAS = 200L * SaldoParser.MB;

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        manager.updateAppWidget(ids, construir(context));
    }

    /** Redibuja todos los widgets que tengas puestos. */
    static void actualizarTodos(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        if (manager == null) {
            return;
        }
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, SaldoWidget.class));
        if (ids != null && ids.length > 0) {
            manager.updateAppWidget(ids, construir(context));
        }
    }

    static RemoteViews construir(Context context) {
        SaldoStore.Estado e = SaldoStore.leer(context);
        RemoteViews v = new RemoteViews(context.getPackageName(), R.layout.widget_saldo);

        String cantidad;
        if (e.ilimitado) {
            cantidad = context.getString(R.string.ilimitado);
        } else if (e.base >= 0) {
            cantidad = Formato.bytes(e.restante);
        } else {
            cantidad = context.getString(R.string.sin_datos);
        }
        v.setTextViewText(R.id.w_cantidad, cantidad);

        int porcentaje = e.porcentaje();
        boolean poco = e.base >= 0 && !e.ilimitado
                && (e.restante < POCOS_MEGAS || (porcentaje >= 0 && porcentaje <= 10));
        v.setTextColor(R.id.w_cantidad, poco ? COLOR_POCO : COLOR_NORMAL);

        String detalle = Textos.detalle(context, e);
        v.setTextViewText(R.id.w_detalle, detalle);
        v.setViewVisibility(R.id.w_detalle, detalle.isEmpty() ? View.GONE : View.VISIBLE);

        if (porcentaje >= 0) {
            v.setViewVisibility(R.id.w_barra, View.VISIBLE);
            v.setProgressBar(R.id.w_barra, 100, porcentaje, false);
        } else {
            v.setViewVisibility(R.id.w_barra, View.GONE);
        }

        String estado = Textos.estadoCorto(context, e);
        v.setTextViewText(R.id.w_estado, estado);
        v.setViewVisibility(R.id.w_estado, estado.isEmpty() ? View.GONE : View.VISIBLE);

        // Tocar el widget abre la app.
        Intent abrir = new Intent(context, MainActivity.class);
        PendingIntent pAbrir = PendingIntent.getActivity(context, 0, abrir,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        v.setOnClickPendingIntent(R.id.w_raiz, pAbrir);

        // Tocar la flechita actualiza: si ya leíste Mi Tigo web, vuelve a abrirlo unos segundos
        // y lee los megas solo; si no, consulta por código o recalcula con el contador.
        PendingIntent pRefrescar;
        if (SaldoStore.urlWeb(context) != null) {
            Intent web = new Intent(context, TigoWebActivity.class);
            web.putExtra(TigoWebActivity.EXTRA_AUTO, true);
            pRefrescar = PendingIntent.getActivity(context, 2, web,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        } else {
            Intent refrescar = new Intent(context, RefrescarReceiver.class);
            pRefrescar = PendingIntent.getBroadcast(context, 1, refrescar,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        }
        v.setOnClickPendingIntent(R.id.w_refrescar, pRefrescar);

        return v;
    }
}
