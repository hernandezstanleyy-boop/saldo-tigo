package sv.saldotigo;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lee el texto de la página de consumos de Mi Tigo y saca cada paquete:
 * <pre>
 *   PREMIO 4.5GB
 *   4.21 GB disponibles de 4.5 GB
 *   Vence en 1 día 16 horas
 * </pre>
 * No usa nada de Android, así se puede probar en cualquier computadora.
 */
public final class PaquetesParser {

    /** Un paquete tal como lo muestra Mi Tigo. */
    public static final class Paquete {
        public final String nombre;
        /** Bytes que quedaban cuando se leyó la página. */
        public final long restante;
        public final long total;
        /** Momento en que vence (milisegundos desde 1970), o 0 si la página no lo decía. */
        public final long venceMs;
        /** Si cuenta para el número grande del widget. */
        public final boolean incluido;

        public Paquete(String nombre, long restante, long total, long venceMs, boolean incluido) {
            this.nombre = nombre;
            this.restante = restante;
            this.total = total;
            this.venceMs = venceMs;
            this.incluido = incluido;
        }

        public Paquete conIncluido(boolean nuevo) {
            return new Paquete(nombre, restante, total, venceMs, nuevo);
        }
    }

    private static final Pattern DISPONIBLE = Pattern.compile(
            "(\\d[\\d.,]*)\\s*(gb|mb|kb)\\s+(?:disponibles?|restantes?)\\s+de\\s+(\\d[\\d.,]*)\\s*(gb|mb|kb)",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern VENCE = Pattern.compile("\\bvence\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern DIAS = Pattern.compile("(\\d+)\\s*d(?:[ií]as?)?\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern HORAS = Pattern.compile("(\\d+)\\s*h(?:oras?)?\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern MINUTOS = Pattern.compile("(\\d+)\\s*min(?:utos?)?\\b", Pattern.CASE_INSENSITIVE);

    /** Paquetes que solo sirven para ciertas apps: no cuentan por defecto en el número grande. */
    private static final String[] DE_APPS = {
            "whatsapp", "redes", "facebook", "instagram", "tiktok", "youtube",
            "messenger", "waze", "twitter", "snapchat", "netflix", "spotify"
    };

    private static final long DIA_MS = 24L * 60 * 60 * 1000;
    private static final long HORA_MS = 60L * 60 * 1000;
    private static final long MIN_MS = 60L * 1000;

    private PaquetesParser() {
    }

    /** true si el nombre sugiere que el paquete es solo para redes sociales o apps. */
    public static boolean esDeApps(String nombre) {
        String n = nombre.toLowerCase(Locale.ROOT);
        for (String clave : DE_APPS) {
            if (n.contains(clave)) {
                return true;
            }
        }
        return false;
    }

    /** Devuelve los paquetes encontrados en el texto (vacío si no hay ninguno). */
    public static List<Paquete> leer(String texto, long ahora) {
        List<Paquete> lista = new ArrayList<>();
        if (texto == null || texto.isEmpty()) {
            return lista;
        }
        String t = texto.replace(' ', ' ').replace("\r", "");

        List<int[]> posiciones = new ArrayList<>();
        List<long[]> cantidades = new ArrayList<>();
        Matcher m = DISPONIBLE.matcher(t);
        while (m.find()) {
            long restante = SaldoParser.aBytes(m.group(1), m.group(2));
            long total = SaldoParser.aBytes(m.group(3), m.group(4));
            if (restante >= 0 && total > 0) {
                posiciones.add(new int[]{m.start(), m.end()});
                cantidades.add(new long[]{restante, total});
            }
        }

        int finAnterior = 0;
        for (int i = 0; i < posiciones.size(); i++) {
            int inicio = posiciones.get(i)[0];
            int fin = posiciones.get(i)[1];
            int siguiente = i + 1 < posiciones.size() ? posiciones.get(i + 1)[0] : t.length();

            String nombre = buscarNombre(t.substring(finAnterior, inicio));
            if (nombre == null) {
                nombre = "Paquete " + (i + 1);
            }
            long vence = buscarVence(t.substring(fin, siguiente), ahora);
            long restante = cantidades.get(i)[0];
            long total = cantidades.get(i)[1];

            if (!repetido(lista, nombre, restante, total)) {
                lista.add(new Paquete(nombre, restante, total, vence, !esDeApps(nombre)));
            }
            finAnterior = fin;
        }
        return lista;
    }

    /** El nombre es la última línea con texto antes de "X disponibles de Y", sin contar las de "Vence". */
    private static String buscarNombre(String antes) {
        String[] lineas = antes.split("\n");
        for (int i = lineas.length - 1; i >= 0; i--) {
            String l = lineas[i].trim();
            if (l.isEmpty() || VENCE.matcher(l).find()) {
                continue;
            }
            return l.length() > 80 ? l.substring(0, 80) : l;
        }
        return null;
    }

    /** "Vence en 1 día 16 horas" justo después del paquete → momento exacto. */
    private static long buscarVence(String despues, long ahora) {
        String[] lineas = despues.split("\n");
        int vistas = 0;
        for (String linea : lineas) {
            String l = linea.trim();
            if (l.isEmpty()) {
                continue;
            }
            if (++vistas > 2) {
                break;
            }
            if (VENCE.matcher(l).find()) {
                return duracionAMs(l, ahora);
            }
        }
        return 0;
    }

    private static long duracionAMs(String linea, long ahora) {
        long ms = 0;
        boolean algo = false;
        Matcher d = DIAS.matcher(linea);
        if (d.find()) {
            ms += Long.parseLong(d.group(1)) * DIA_MS;
            algo = true;
        }
        Matcher h = HORAS.matcher(linea);
        if (h.find()) {
            ms += Long.parseLong(h.group(1)) * HORA_MS;
            algo = true;
        }
        Matcher mi = MINUTOS.matcher(linea);
        if (mi.find()) {
            ms += Long.parseLong(mi.group(1)) * MIN_MS;
            algo = true;
        }
        return algo ? ahora + ms : 0;
    }

    private static boolean repetido(List<Paquete> lista, String nombre, long restante, long total) {
        for (Paquete p : lista) {
            if (p.nombre.equals(nombre) && p.restante == restante && p.total == total) {
                return true;
            }
        }
        return false;
    }
}
