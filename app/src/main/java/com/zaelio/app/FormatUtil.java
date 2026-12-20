package com.zaelio.app;

import java.math.BigDecimal;
import java.util.Locale;

final class FormatUtil {
    private FormatUtil() {
    }

    static String formatMs(long millis) {
        long seconds = millis / 1000;
        return String.format(Locale.US, "%02d:%02d:%02d", seconds / 3600, (seconds / 60) % 60, seconds % 60);
    }

    static long toLong(Object value) {
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (Exception e) {
            return 0;
        }
    }

    static double parseDouble(String value) {
        double number = new BigDecimal(value.trim().replace(',', '.')).doubleValue();
        if (Double.isNaN(number) || Double.isInfinite(number)) {
            throw new NumberFormatException("Ungültige Zahl");
        }
        return number;
    }

    static Object parseValue(String value, String type) {
        if (value == null || value.isEmpty()) return null;
        if ("string".equals(type)) return value;
        if (value.trim().isEmpty()) return null;
        if ("float".equals(type)) return parseDouble(value);
        long number = Long.parseLong(value.trim());
        if ("duration".equals(type) && number < 0) throw new NumberFormatException("Ungültige Zahl");
        return number;
    }

    static String adjustNumber(String value, String type, double increment, boolean increase, int decimals) {
        Object parsed = parseValue(value, type);
        if ("int".equals(type)) {
            long current = parsed == null ? 0 : (Long) parsed;
            long step = BigDecimal.valueOf(increment).longValueExact();
            return String.valueOf(increase ? Math.addExact(current, step) : Math.subtractExact(current, step));
        }
        double current = parsed == null ? 0 : (Double) parsed;
        double adjusted = current + (increase ? increment : -increment);
        if (Double.isNaN(adjusted) || Double.isInfinite(adjusted)) throw new NumberFormatException("Ungültige Zahl");
        return String.format(Locale.US, "%." + decimals + "f", adjusted);
    }
}
