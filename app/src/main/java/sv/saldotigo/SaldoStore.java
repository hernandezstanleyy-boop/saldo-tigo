package sv.saldotigo;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Guarda el último saldo conocido y calcula cuánto queda ahora,
 * restando lo que el teléfono ha gastado en datos desde entonces.
 */
final class SaldoStore {

    private static final String PREFS = "saldo_tigo";
    private static final String K_BASE = "base_bytes";
    private static final String K_BASE_TIEMPO = "base_tiempo";
    private static final String K_TOTAL = "total_bytes";
    private static final String K_VENCE = "vence";
    private static final String K_ILIMITADO = "ilimitado";
    private static final String K_FUENTE = "fuente";
    private static final String K_CODIGO = "codigo_ussd";
    private static final String K_RESPUESTA = "respuesta";
    private static final String K_RESPUESTA_TIEMPO = "respuesta_tiempo";
    private static final String K_USSD_FUNCIONA = "ussd_funciona";
    private static final String K_CONSULTANDO_HASTA = "consultando_hasta";

    static final String FUENTE_TIGO = "tigo";
    static final String FUENTE_MANUAL = "manual";
    static final String CODIGO_POR_DEFECTO = "*725#";

    /** Si Tigo dice que hay más que esto por encima de lo calculado, es que compraste un paquete nuevo. */
    private static final long MARGEN_RECARGA = 100L * SaldoParser.MB;

    /** Cuánto tiempo se muestra "Consultando…" como máximo. */
    private static final long DURACION_CONSULTA_MS = 35_000L;

    /** Foto del saldo en este momento. */
    static final class Estado {
        boolean hayDatos;
        boolean ilimitado;
        /** Lo que había la última vez que Tigo respondió o lo escribiste. -1 si no hay. */
        long base = -1;
        /** Lo que queda ahora (base menos lo usado). */
        long restante = -1;
        /** Datos móviles usados desde la base. -1 si el contador no tiene permiso. */
        long usadoDesde = -1;
        /** Tamaño del paquete, para la barra. -1 si no se sabe. */
        long total = -1;
        long baseTiempo;
        String vence;
        String fuente;
        boolean consultando;

        int porcentaje() {
            if (ilimitado || total <= 0 || restante < 0) {
                return -1;
            }
            long p = Math.round(100.0 * restante / total);
            return (int) Math.max(0, Math.min(100, p));
        }
    }

    private SaldoStore() {
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static Estado leer(Context ctx) {
        SharedPreferences p = prefs(ctx);
        Estado e = new Estado();
        e.base = p.getLong(K_BASE, -1);
        e.baseTiempo = p.getLong(K_BASE_TIEMPO, 0);
        e.total = p.getLong(K_TOTAL, -1);
        e.vence = p.getString(K_VENCE, null);
        e.ilimitado = p.getBoolean(K_ILIMITADO, false);
        e.fuente = p.getString(K_FUENTE, null);
        e.consultando = estaConsultando(ctx);
        e.hayDatos = e.base >= 0 || e.ilimitado;
        e.restante = e.base;
        if (e.base >= 0 && !e.ilimitado) {
            long usado = UsoDatos.bytesMovilesDesde(ctx, e.baseTiempo);
            if (usado >= 0) {
                e.usadoDesde = usado;
                e.restante = Math.max(0, e.base - usado);
            }
        }
        return e;
    }

    /** Guarda lo que respondió Tigo (solo si la respuesta trae megas o dice ilimitado). */
    static void guardarDeTigo(Context ctx, SaldoParser.Resultado r) {
        Estado antes = leer(ctx);
        SharedPreferences.Editor ed = prefs(ctx).edit();
        ed.putBoolean(K_ILIMITADO, r.ilimitado);
        ed.putLong(K_BASE, r.bytes);
        ed.putLong(K_BASE_TIEMPO, System.currentTimeMillis());
        ed.putString(K_FUENTE, FUENTE_TIGO);
        if (r.vence != null) {
            ed.putString(K_VENCE, r.vence);
        }
        if (r.bytes >= 0) {
            boolean paqueteNuevo = antes.restante < 0 || r.bytes > antes.restante + MARGEN_RECARGA;
            if (paqueteNuevo || antes.total < r.bytes) {
                ed.putLong(K_TOTAL, r.bytes);
            }
        }
        ed.commit();
    }

    /** Guarda los megas que escribiste a mano. */
    static void guardarManual(Context ctx, long bytes, String vence, boolean paqueteNuevo) {
        Estado antes = leer(ctx);
        SharedPreferences.Editor ed = prefs(ctx).edit();
        ed.putBoolean(K_ILIMITADO, false);
        ed.putLong(K_BASE, bytes);
        ed.putLong(K_BASE_TIEMPO, System.currentTimeMillis());
        ed.putString(K_FUENTE, FUENTE_MANUAL);
        if (vence != null && !vence.isEmpty()) {
            ed.putString(K_VENCE, vence);
        } else if (paqueteNuevo) {
            ed.remove(K_VENCE);
        }
        if (paqueteNuevo || antes.total < bytes) {
            ed.putLong(K_TOTAL, bytes);
        }
        ed.commit();
    }

    static void guardarRespuesta(Context ctx, String texto, boolean sirve) {
        prefs(ctx).edit()
                .putString(K_RESPUESTA, texto)
                .putLong(K_RESPUESTA_TIEMPO, System.currentTimeMillis())
                .putBoolean(K_USSD_FUNCIONA, sirve)
                .commit();
    }

    static String respuesta(Context ctx) {
        return prefs(ctx).getString(K_RESPUESTA, null);
    }

    static long respuestaTiempo(Context ctx) {
        return prefs(ctx).getLong(K_RESPUESTA_TIEMPO, 0);
    }

    /** true si la última consulta por código trajo megas; así el botón del widget sabe si consultar. */
    static boolean ussdFunciona(Context ctx) {
        return prefs(ctx).getBoolean(K_USSD_FUNCIONA, false);
    }

    static void marcarConsultando(Context ctx, boolean si) {
        long hasta = si ? System.currentTimeMillis() + DURACION_CONSULTA_MS : 0;
        prefs(ctx).edit().putLong(K_CONSULTANDO_HASTA, hasta).commit();
    }

    static boolean estaConsultando(Context ctx) {
        return prefs(ctx).getLong(K_CONSULTANDO_HASTA, 0) > System.currentTimeMillis();
    }

    static String codigoUssd(Context ctx) {
        String c = prefs(ctx).getString(K_CODIGO, null);
        return (c == null || c.isEmpty()) ? CODIGO_POR_DEFECTO : c;
    }

    static void guardarCodigo(Context ctx, String codigo) {
        prefs(ctx).edit().putString(K_CODIGO, codigo).commit();
    }
}
