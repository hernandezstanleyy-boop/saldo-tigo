package sv.saldotigo;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Convierte bytes y horas en texto para mostrar. */
final class Formato {

    private static final Locale ES = Locale.forLanguageTag("es-SV");

    private Formato() {
    }

    /** 2684354560 → "2.5 GB", 524288000 → "500 MB". */
    static String bytes(long b) {
        if (b < 0) {
            return "—";
        }
        if (b >= SaldoParser.GB) {
            return decimal(b / (double) SaldoParser.GB, 2) + " GB";
        }
        double mb = b / (double) SaldoParser.MB;
        return decimal(mb, mb >= 100 ? 0 : 1) + " MB";
    }

    /** 142_000_000 ms → "1 d 16 h", 5 horas 30 min → "5 h 30 min". */
    static String duracion(long ms) {
        long min = Math.max(0, ms) / 60000L;
        long d = min / 1440;
        long h = (min % 1440) / 60;
        long m = min % 60;
        if (d > 0) {
            return h > 0 ? d + " d " + h + " h" : d + " d";
        }
        if (h > 0) {
            return m > 0 ? h + " h " + m + " min" : h + " h";
        }
        return Math.max(1, m) + " min";
    }

    /** Redondea y quita ceros sobrantes: 2.50 → "2.5", 3.00 → "3". */
    static String decimal(double v, int decimales) {
        String s = String.format(Locale.US, "%." + decimales + "f", v);
        if (s.indexOf('.') >= 0) {
            s = s.replaceAll("0+$", "");
            if (s.endsWith(".")) {
                s = s.substring(0, s.length() - 1);
            }
        }
        return s;
    }

    /** "10:32 a. m." si es de hoy, "28/11 10:32 a. m." si es de otro día. */
    static String hora(long tiempo) {
        if (tiempo <= 0) {
            return "";
        }
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(tiempo);
        Calendar hoy = Calendar.getInstance();
        boolean esHoy = c.get(Calendar.YEAR) == hoy.get(Calendar.YEAR)
                && c.get(Calendar.DAY_OF_YEAR) == hoy.get(Calendar.DAY_OF_YEAR);
        String patron = esHoy ? "h:mm a" : "d/M h:mm a";
        return new SimpleDateFormat(patron, ES).format(new Date(tiempo));
    }
}
