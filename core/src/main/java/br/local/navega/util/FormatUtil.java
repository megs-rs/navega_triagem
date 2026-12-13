package br.local.navega.util;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class FormatUtil {
    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private static final DateTimeFormatter DATE_TIME =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter DATE =
        DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneId.systemDefault());

    private FormatUtil() {
    }

    public static String bytes(long size) {
        if (size < 1024) {
            return size + " B";
        }
        double value = size;
        String[] units = {"KB", "MB", "GB", "TB", "PB"};
        for (String unit : units) {
            value /= 1024.0;
            if (value < 1024.0 || "PB".equals(unit)) {
                return String.format(PT_BR, "%.2f %s", value, unit);
            }
        }
        return size + " B";
    }

    public static String epoch(double seconds) {
        if (seconds <= 0) {
            return "—";
        }
        return DATE_TIME.format(Instant.ofEpochMilli((long) (seconds * 1000.0)));
    }

    public static String epochDate(double seconds) {
        if (seconds <= 0) {
            return "—";
        }
        return DATE.format(Instant.ofEpochMilli((long) (seconds * 1000.0)));
    }

    public static String orDash(String value) {
        return (value == null || value.isBlank()) ? "—" : value;
    }

    public static String orDash(Object value) {
        return value == null ? "—" : value.toString();
    }
}
