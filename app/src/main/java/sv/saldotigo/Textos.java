package sv.saldotigo;

import android.content.Context;

/** Textos que se repiten en el widget y en la app. */
final class Textos {

    private Textos() {
    }

    /** "de 5 GB · vence 15/12" */
    static String detalle(Context ctx, SaldoStore.Estado e) {
        if (!e.hayDatos) {
            return ctx.getString(R.string.widget_configurar);
        }
        StringBuilder sb = new StringBuilder();
        if (!e.ilimitado && e.total > 0) {
            sb.append(ctx.getString(R.string.de_total, Formato.bytes(e.total)));
        }
        if (e.vence != null && !e.vence.isEmpty()) {
            if (sb.length() > 0) {
                sb.append(" · ");
            }
            sb.append(ctx.getString(R.string.vence, e.vence));
        }
        return sb.toString();
    }

    /** Línea de abajo del widget: "Tigo 10:32 a. m. · usaste 120 MB" */
    static String estadoCorto(Context ctx, SaldoStore.Estado e) {
        if (e.consultando) {
            return ctx.getString(R.string.consultando);
        }
        if (!e.hayDatos) {
            return "";
        }
        String hora = Formato.hora(e.baseTiempo);
        String base = esDeTigo(e)
                ? ctx.getString(R.string.fuente_tigo_corta, hora)
                : ctx.getString(R.string.fuente_manual_corta, hora);
        if (e.usadoDesde > 0) {
            return ctx.getString(R.string.usaste_corto, base, Formato.bytes(e.usadoDesde));
        }
        return base;
    }

    /** Explicación más larga para la pantalla de la app. */
    static String estadoLargo(Context ctx, SaldoStore.Estado e) {
        if (e.consultando) {
            return ctx.getString(R.string.consultando);
        }
        if (!e.hayDatos) {
            return ctx.getString(R.string.estado_sin_datos);
        }
        String hora = Formato.hora(e.baseTiempo);
        String base = esDeTigo(e)
                ? ctx.getString(R.string.estado_tigo, hora)
                : ctx.getString(R.string.estado_manual, hora);
        if (e.ilimitado) {
            return base;
        }
        if (e.usadoDesde < 0) {
            return ctx.getString(R.string.estado_sin_contador, base);
        }
        return ctx.getString(R.string.estado_usado, base, Formato.bytes(e.usadoDesde));
    }

    private static boolean esDeTigo(SaldoStore.Estado e) {
        return SaldoStore.FUENTE_TIGO.equals(e.fuente);
    }
}
