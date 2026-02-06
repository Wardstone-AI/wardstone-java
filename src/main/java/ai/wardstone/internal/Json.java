package ai.wardstone.internal;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal JSON parser for the limited shapes needed by the SDK.
 * Keeps the SDK zero-dependency (no Gson/Jackson required).
 */
public final class Json {

    private static final int MAX_NESTING_DEPTH = 128;
    private static final int MAX_NUMBER_LENGTH = 30;
    private static final int MAX_STRING_LENGTH = 1_048_576; // 1 MB per string value
    private static final int MAX_CONTAINER_ENTRIES = 10_000;

    private final String input;
    private int pos;
    private int depth;

    private Json(String input) {
        this.input = input;
        this.pos = 0;
        this.depth = 0;
    }

    /** Parse a JSON string into a Map, List, String, Number, Boolean, or null. */
    public static Object parse(String json) {
        if (json == null || json.isEmpty()) {
            throw new IllegalArgumentException("Empty JSON input");
        }
        Json parser = new Json(json);
        Object result = parser.parseValue();
        parser.skipWhitespace();
        if (parser.pos < parser.input.length()) {
            throw new IllegalArgumentException("Unexpected trailing content at position " + parser.pos);
        }
        return result;
    }

    /** Serialize a Map/List/String/Number/Boolean/null to a JSON string. */
    public static String stringify(Object value) {
        return stringifyValue(value, 0);
    }

    @SuppressWarnings("unchecked")
    private static String stringifyValue(Object value, int depth) {
        if (depth > MAX_NESTING_DEPTH) {
            throw new IllegalArgumentException("JSON stringify: maximum nesting depth exceeded (" + MAX_NESTING_DEPTH + ")");
        }
        if (value == null) {
            return "null";
        }
        if (value instanceof String) {
            return stringifyString((String) value);
        }
        if (value instanceof Boolean) {
            return value.toString();
        }
        if (value instanceof Number) {
            double d = ((Number) value).doubleValue();
            if (!Double.isFinite(d)) {
                throw new IllegalArgumentException("Cannot serialize non-finite number: " + value);
            }
            return value.toString();
        }
        if (value instanceof Map) {
            return stringifyMap((Map<String, Object>) value, depth);
        }
        if (value instanceof List) {
            return stringifyList((List<Object>) value, depth);
        }
        return stringifyString(value.toString());
    }

    private static String stringifyString(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 2);
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"':  sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        sb.append('"');
        return sb.toString();
    }

    private static String stringifyMap(Map<String, Object> map, int depth) {
        StringBuilder sb = new StringBuilder();
        sb.append('{');
        boolean first = true;
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            if (!first) sb.append(',');
            first = false;
            sb.append(stringifyString(entry.getKey()));
            sb.append(':');
            sb.append(stringifyValue(entry.getValue(), depth + 1));
        }
        sb.append('}');
        return sb.toString();
    }

    private static String stringifyList(List<Object> list, int depth) {
        StringBuilder sb = new StringBuilder();
        sb.append('[');
        boolean first = true;
        for (Object item : list) {
            if (!first) sb.append(',');
            first = false;
            sb.append(stringifyValue(item, depth + 1));
        }
        sb.append(']');
        return sb.toString();
    }

    // --- Parser ---

    private Object parseValue() {
        skipWhitespace();
        if (pos >= input.length()) {
            throw error("Unexpected end of input");
        }
        char c = input.charAt(pos);
        switch (c) {
            case '{':
            case '[':
                if (++depth > MAX_NESTING_DEPTH) {
                    throw error("Maximum nesting depth exceeded (" + MAX_NESTING_DEPTH + ")");
                }
                try {
                    return c == '{' ? parseObject() : parseArray();
                } finally {
                    depth--;
                }
            case '"': return parseString();
            case 't': case 'f': return parseBoolean();
            case 'n': return parseNull();
            default:
                if (c == '-' || (c >= '0' && c <= '9')) {
                    return parseNumber();
                }
                throw error("Unexpected character: '" + c + "'");
        }
    }

    private Map<String, Object> parseObject() {
        expect('{');
        Map<String, Object> map = new LinkedHashMap<>();
        skipWhitespace();
        if (pos < input.length() && input.charAt(pos) == '}') {
            pos++;
            return map;
        }
        while (true) {
            if (map.size() >= MAX_CONTAINER_ENTRIES) {
                throw error("Object has too many keys (max " + MAX_CONTAINER_ENTRIES + ")");
            }
            skipWhitespace();
            String key = parseString();
            skipWhitespace();
            expect(':');
            Object value = parseValue();
            map.put(key, value);
            skipWhitespace();
            if (pos >= input.length()) {
                throw error("Unexpected end of object");
            }
            if (input.charAt(pos) == '}') {
                pos++;
                return map;
            }
            expect(',');
        }
    }

    private List<Object> parseArray() {
        expect('[');
        List<Object> list = new ArrayList<>();
        skipWhitespace();
        if (pos < input.length() && input.charAt(pos) == ']') {
            pos++;
            return list;
        }
        while (true) {
            if (list.size() >= MAX_CONTAINER_ENTRIES) {
                throw error("Array has too many elements (max " + MAX_CONTAINER_ENTRIES + ")");
            }
            list.add(parseValue());
            skipWhitespace();
            if (pos >= input.length()) {
                throw error("Unexpected end of array");
            }
            if (input.charAt(pos) == ']') {
                pos++;
                return list;
            }
            expect(',');
        }
    }

    private String parseString() {
        expect('"');
        StringBuilder sb = new StringBuilder();
        while (pos < input.length()) {
            if (sb.length() > MAX_STRING_LENGTH) {
                throw error("String value too long (max " + MAX_STRING_LENGTH + " characters)");
            }
            char c = input.charAt(pos++);
            if (c == '"') {
                return sb.toString();
            }
            if (c == '\\') {
                if (pos >= input.length()) {
                    throw error("Unexpected end of string escape");
                }
                char esc = input.charAt(pos++);
                switch (esc) {
                    case '"':  sb.append('"'); break;
                    case '\\': sb.append('\\'); break;
                    case '/':  sb.append('/'); break;
                    case 'b':  sb.append('\b'); break;
                    case 'f':  sb.append('\f'); break;
                    case 'n':  sb.append('\n'); break;
                    case 'r':  sb.append('\r'); break;
                    case 't':  sb.append('\t'); break;
                    case 'u':
                        if (pos + 4 > input.length()) {
                            throw error("Incomplete unicode escape");
                        }
                        String hex = input.substring(pos, pos + 4);
                        pos += 4;
                        try {
                            sb.append((char) Integer.parseInt(hex, 16));
                        } catch (NumberFormatException e) {
                            throw error("Invalid unicode escape: \\u" + hex);
                        }
                        break;
                    default:
                        throw error("Unknown escape: \\" + esc);
                }
            } else {
                sb.append(c);
            }
        }
        throw error("Unterminated string");
    }

    private Number parseNumber() {
        int start = pos;
        if (pos < input.length() && input.charAt(pos) == '-') pos++;
        if (pos >= input.length()) throw error("Unexpected end of number");

        if (input.charAt(pos) == '0') {
            pos++;
        } else if (input.charAt(pos) >= '1' && input.charAt(pos) <= '9') {
            while (pos < input.length() && input.charAt(pos) >= '0' && input.charAt(pos) <= '9') pos++;
        } else {
            throw error("Invalid number");
        }

        boolean isFloat = false;
        if (pos < input.length() && input.charAt(pos) == '.') {
            isFloat = true;
            pos++;
            if (pos >= input.length() || input.charAt(pos) < '0' || input.charAt(pos) > '9') {
                throw error("Invalid number: decimal point must be followed by digits");
            }
            while (pos < input.length() && input.charAt(pos) >= '0' && input.charAt(pos) <= '9') pos++;
        }
        if (pos < input.length() && (input.charAt(pos) == 'e' || input.charAt(pos) == 'E')) {
            isFloat = true;
            pos++;
            if (pos < input.length() && (input.charAt(pos) == '+' || input.charAt(pos) == '-')) pos++;
            if (pos >= input.length() || input.charAt(pos) < '0' || input.charAt(pos) > '9') {
                throw error("Invalid number: exponent must contain digits");
            }
            while (pos < input.length() && input.charAt(pos) >= '0' && input.charAt(pos) <= '9') pos++;
        }

        String numStr = input.substring(start, pos);
        if (numStr.length() > MAX_NUMBER_LENGTH) {
            throw error("Number literal too long");
        }
        if (isFloat) {
            double d = Double.parseDouble(numStr);
            if (!Double.isFinite(d)) {
                throw error("Number value out of range: " + numStr);
            }
            return d;
        }
        try {
            long val = Long.parseLong(numStr);
            if (val >= Integer.MIN_VALUE && val <= Integer.MAX_VALUE) {
                return (int) val;
            }
            return val;
        } catch (NumberFormatException e) {
            throw error("Number value out of range: " + numStr);
        }
    }

    private Boolean parseBoolean() {
        if (input.startsWith("true", pos)) {
            pos += 4;
            return Boolean.TRUE;
        }
        if (input.startsWith("false", pos)) {
            pos += 5;
            return Boolean.FALSE;
        }
        throw error("Expected 'true' or 'false'");
    }

    private Object parseNull() {
        if (input.startsWith("null", pos)) {
            pos += 4;
            return null;
        }
        throw error("Expected 'null'");
    }

    private void skipWhitespace() {
        while (pos < input.length()) {
            char c = input.charAt(pos);
            if (c != ' ' && c != '\t' && c != '\n' && c != '\r') break;
            pos++;
        }
    }

    private void expect(char expected) {
        skipWhitespace();
        if (pos >= input.length() || input.charAt(pos) != expected) {
            throw error("Expected '" + expected + "'");
        }
        pos++;
    }

    private IllegalArgumentException error(String msg) {
        return new IllegalArgumentException("JSON parse error at position " + pos + ": " + msg);
    }

    private Json() {
        this.input = "";
    }
}
