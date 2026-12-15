package library;

import java.util.Locale;

final class Checks {
    private Checks() {}

    static String text(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required.");
        }
        return value.strip();
    }

    static String key(String value) {
        return value.strip().toLowerCase(Locale.ROOT);
    }

    static String isbn(String value) {
        String normalized = text(value, "ISBN").replaceAll("[\\s-]", "")
                .toUpperCase(Locale.ROOT);
        if (!normalized.matches("[0-9]{9}[0-9X]|[0-9]{13}")) {
            throw new IllegalArgumentException("Enter a 10- or 13-character ISBN.");
        }
        return normalized;
    }
}
