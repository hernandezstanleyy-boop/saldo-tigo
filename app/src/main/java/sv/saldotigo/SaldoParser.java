package sv.saldotigo;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lee el texto que responde Tigo (por ejemplo "Te quedan 2.5GB, vence 15/12")
 * y saca cuántos megas quedan y la fecha de vencimiento.
 * No usa nada de Android, así se puede probar en cualquier computadora.
 */
public final class SaldoParser {

    public static final long KB = 1024L;
    public static final long MB = 1024L * KB;
    public static final long GB = 1024L * MB;

    /** Un número seguido de una unidad: "2.5 GB", "1,500MB", "300 megas". No toma "Mbps". */
    private static final Pattern CANTIDAD = Pattern.compile(
            "(\\d[\\d.,]*)\\s*(gigabytes?|gigas?|gb|megabytes?|megas?|mb|kilobytes?|kb)(?![a-z])",
            Pattern.CASE_INSENSITIVE);

    /** Fechas como 15/12, 15-12-2026 o 15/12/26. */
    private static final Pattern FECHA = Pattern.compile(
            "(?<!\\d)(\\d{1,2})[/-](\\d{1,2})(?:[/-](\\d{2,4}))?(?!\\d)");

    private static final String[] PALABRAS_DISPONIBLE = {
            "disponible", "restante", "queda", "tienes", "saldo de datos", "saldo de internet", "saldo internet"
    };

    private static final String[] PALABRAS_VENCE = {
            "venc", "vig", "hasta", "expira", "valid", "válid"
    };

    /** Lo que se pudo leer de una respuesta. */
    public static final class Resultado {
        /** Bytes que quedan, o -1 si la respuesta no traía ninguna cantidad de datos. */
        public final long bytes;
        /** Fecha de vencimiento tal como venía en el texto, o null. */
        public final String vence;
        /** true si no venía ninguna cantidad pero sí la palabra "ilimitado". */
        public final boolean ilimitado;

        Resultado(long bytes, String vence, boolean ilimitado) {
            this.bytes = bytes;
            this.vence = vence;
            this.ilimitado = ilimitado;
        }

        public boolean tieneDatos() {
            return bytes >= 0;
        }

        /** true si la respuesta sirve para mostrar algo en el widget. */
        public boolean sirve() {
            return bytes >= 0 || ilimitado;
        }
    }

    private SaldoParser() {
    }

    public static Resultado leer(String texto) {
        if (texto == null) {
            texto = "";
        }
        String bajo = texto.toLowerCase(Locale.ROOT);

        // Cada elemento: {bytes, inicio, fin}
        List<long[]> cantidades = new ArrayList<>();
        Matcher m = CANTIDAD.matcher(texto);
        while (m.find()) {
            long b = aBytes(m.group(1), m.group(2));
            if (b >= 0) {
                cantidades.add(new long[]{b, m.start(), m.end()});
            }
        }

        long bytes = -1;
        if (cantidades.size() == 1) {
            bytes = cantidades.get(0)[0];
        } else if (cantidades.size() > 1) {
            // Si alguna cantidad dice "disponible", "te quedan", etc., esa es la buena.
            for (int i = 0; i < cantidades.size(); i++) {
                if (marcadaComoDisponible(bajo, cantidades, i)) {
                    bytes = cantidades.get(i)[0];
                    break;
                }
            }
            // Si no, se suman (por ejemplo "Internet 1GB, bono 500MB").
            if (bytes < 0) {
                long suma = 0;
                for (long[] c : cantidades) {
                    suma += c[0];
                }
                bytes = suma;
            }
        }

        boolean ilimitado = bytes < 0 && bajo.contains("ilimitad");
        return new Resultado(bytes, buscarVencimiento(texto, bajo), ilimitado);
    }

    private static boolean marcadaComoDisponible(String bajo, List<long[]> cantidades, int i) {
        long[] c = cantidades.get(i);
        int inicio = (int) c[1];
        int fin = (int) c[2];

        // "2 GB disponibles" (la palabra va pegada; si hay una coma, ya es otra frase)
        String despues = bajo.substring(fin, Math.min(bajo.length(), fin + 16))
                .replaceFirst("^\\s+", "");
        for (String p : PALABRAS_DISPONIBLE) {
            if (despues.startsWith(p)) {
                return true;
            }
        }

        // "te quedan 2 GB", sin otra cantidad en medio
        int limite = Math.max(0, inicio - 40);
        if (i > 0) {
            limite = Math.max(limite, (int) cantidades.get(i - 1)[2]);
        }
        String antes = bajo.substring(limite, inicio);
        for (String p : PALABRAS_DISPONIBLE) {
            if (antes.contains(p)) {
                return true;
            }
        }
        return false;
    }

    private static String buscarVencimiento(String texto, String bajo) {
        Matcher m = FECHA.matcher(texto);
        while (m.find()) {
            int dia = Integer.parseInt(m.group(1));
            int mes = Integer.parseInt(m.group(2));
            if (dia < 1 || dia > 31 || mes < 1 || mes > 12) {
                continue;
            }
            String antes = bajo.substring(Math.max(0, m.start() - 30), m.start());
            for (String p : PALABRAS_VENCE) {
                if (antes.contains(p)) {
                    return m.group(0);
                }
            }
        }
        return null;
    }

    static long aBytes(String numero, String unidad) {
        String u = unidad.toLowerCase(Locale.ROOT);
        long multiplicador;
        if (u.startsWith("g")) {
            multiplicador = GB;
        } else if (u.startsWith("m")) {
            multiplicador = MB;
        } else {
            multiplicador = KB;
        }
        double valor = numeroDecimal(numero, multiplicador == GB);
        if (valor < 0) {
            return -1;
        }
        return Math.round(valor * multiplicador);
    }

    /**
     * Convierte "1,500.25", "1.500,25", "2,5" o "1.536" en número.
     * Devuelve -1 si no se puede.
     *
     * @param unidadGrande true para GB: ahí "1.536" se toma como 1.536 y no como 1536.
     */
    static double numeroDecimal(String s, boolean unidadGrande) {
        if (s == null) {
            return -1;
        }
        s = s.trim();
        while (s.endsWith(".") || s.endsWith(",")) {
            s = s.substring(0, s.length() - 1);
        }
        if (s.isEmpty()) {
            return -1;
        }
        int puntos = contar(s, '.');
        int comas = contar(s, ',');
        String limpio;
        if (puntos > 0 && comas > 0) {
            char decimal = s.lastIndexOf('.') > s.lastIndexOf(',') ? '.' : ',';
            char miles = decimal == '.' ? ',' : '.';
            limpio = s.replace(String.valueOf(miles), "").replace(decimal, '.');
        } else if (puntos + comas == 0) {
            limpio = s;
        } else {
            char sep = puntos > 0 ? '.' : ',';
            int veces = puntos + comas;
            int digitosDespues = s.length() - s.lastIndexOf(sep) - 1;
            boolean sonMiles = veces > 1 || (digitosDespues == 3 && !unidadGrande && !s.startsWith("0"));
            limpio = sonMiles ? s.replace(String.valueOf(sep), "") : s.replace(sep, '.');
        }
        try {
            double v = Double.parseDouble(limpio);
            return v < 0 ? -1 : v;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static int contar(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == c) {
                n++;
            }
        }
        return n;
    }
}
