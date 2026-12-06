package libreria.util;

import java.util.Map;
import java.util.Locale;

/** Small JSON writer for platform responses; strings never become HTML. */
public final class Json {
    private Json() {}
    public static String escribir(Object value) {
        if (value == null) return "null";
        if (value instanceof Boolean || value instanceof Number) return value.toString();
        if (value instanceof Map<?, ?> map) {
            var parts = new java.util.ArrayList<String>();
            map.forEach((key, item) -> parts.add(escribir(String.valueOf(key)) + ":" + escribir(item)));
            return "{" + String.join(",", parts) + "}";
        }
        if (value instanceof Iterable<?> items) {
            var parts = new java.util.ArrayList<String>();
            items.forEach(item -> parts.add(escribir(item)));
            return "[" + String.join(",", parts) + "]";
        }
        StringBuilder out = new StringBuilder("\"");
        for (char c : value.toString().toCharArray()) {
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> { if (c < 32) out.append(String.format(Locale.ROOT, "\\u%04x", (int)c)); else out.append(c); }
            }
        }
        return out.append('"').toString();
    }
}
