package br.ufrn.sigbarbershop.http.json;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal strict JSON parser (RFC 8259). Produces {@code LinkedHashMap} (key order kept),
 * {@code ArrayList}, {@code String}, {@code Long} (integers that fit) or {@code BigDecimal}
 * (other numbers), {@code Boolean} and {@code null}.
 */
public final class JsonParser {

    private static final int MAX_DEPTH = 512;

    private final String src;
    private int pos;

    private JsonParser(String src) {
        this.src = src;
    }

    //@ requires text != null;
    public static /*@ nullable @*/ Object parse(String text) {
        if (text == null) {
            throw new JsonParseException("Input is null", 0);
        }
        JsonParser p = new JsonParser(text);
        p.skipWs();
        Object value = p.value(0);
        p.skipWs();
        if (p.pos != text.length()) {
            throw new JsonParseException("Unexpected trailing content", p.pos);
        }
        return value;
    }

    private /*@ nullable @*/ Object value(int depth) {
        if (depth > MAX_DEPTH) {
            throw new JsonParseException("Nesting too deep", pos);
        }
        if (pos >= src.length()) {
            throw new JsonParseException("Unexpected end of input", pos);
        }
        char c = src.charAt(pos);
        switch (c) {
            case '{':
                return object(depth);
            case '[':
                return array(depth);
            case '"':
                return string();
            case 't':
                literal("true");
                return Boolean.TRUE;
            case 'f':
                literal("false");
                return Boolean.FALSE;
            case 'n':
                literal("null");
                return null;
            default:
                if (c == '-' || (c >= '0' && c <= '9')) {
                    return number();
                }
                throw new JsonParseException("Unexpected character '" + c + "'", pos);
        }
    }

    private Map<String, Object> object(int depth) {
        Map<String, Object> map = new LinkedHashMap<>();
        pos++;
        skipWs();
        if (peek() == '}') {
            pos++;
            return map;
        }
        while (true) {
            skipWs();
            if (peek() != '"') {
                throw new JsonParseException("Expected string key", pos);
            }
            String key = string();
            skipWs();
            expect(':');
            skipWs();
            map.put(key, value(depth + 1));
            skipWs();
            char c = next();
            if (c == '}') {
                return map;
            }
            if (c != ',') {
                throw new JsonParseException("Expected ',' or '}'", pos - 1);
            }
        }
    }

    private List<Object> array(int depth) {
        List<Object> list = new ArrayList<>();
        pos++;
        skipWs();
        if (peek() == ']') {
            pos++;
            return list;
        }
        while (true) {
            skipWs();
            list.add(value(depth + 1));
            skipWs();
            char c = next();
            if (c == ']') {
                return list;
            }
            if (c != ',') {
                throw new JsonParseException("Expected ',' or ']'", pos - 1);
            }
        }
    }

    private String string() {
        pos++; // opening quote
        StringBuilder sb = new StringBuilder();
        while (true) {
            if (pos >= src.length()) {
                throw new JsonParseException("Unterminated string", pos);
            }
            char c = src.charAt(pos++);
            if (c == '"') {
                return sb.toString();
            }
            if (c < 0x20) {
                throw new JsonParseException("Unescaped control character in string", pos - 1);
            }
            if (c != '\\') {
                sb.append(c);
                continue;
            }
            if (pos >= src.length()) {
                throw new JsonParseException("Unterminated escape", pos);
            }
            char e = src.charAt(pos++);
            switch (e) {
                case '"': sb.append('"'); break;
                case '\\': sb.append('\\'); break;
                case '/': sb.append('/'); break;
                case 'b': sb.append('\b'); break;
                case 'f': sb.append('\f'); break;
                case 'n': sb.append('\n'); break;
                case 'r': sb.append('\r'); break;
                case 't': sb.append('\t'); break;
                case 'u': sb.append(unicode()); break;
                default:
                    throw new JsonParseException("Invalid escape '\\" + e + "'", pos - 2);
            }
        }
    }

    /** Reads XXXX after "\\u"; surrogate pairs are appended as two chars and validated. */
    private String unicode() {
        char first = hex4();
        if (Character.isHighSurrogate(first)) {
            if (pos + 1 < src.length() && src.charAt(pos) == '\\' && src.charAt(pos + 1) == 'u') {
                int start = pos;
                pos += 2;
                char second = hex4();
                if (!Character.isLowSurrogate(second)) {
                    throw new JsonParseException("Invalid low surrogate", start);
                }
                return new String(new char[] {first, second});
            }
            throw new JsonParseException("Unpaired high surrogate", pos);
        }
        if (Character.isLowSurrogate(first)) {
            throw new JsonParseException("Unpaired low surrogate", pos - 6);
        }
        return String.valueOf(first);
    }

    private char hex4() {
        if (pos + 4 > src.length()) {
            throw new JsonParseException("Incomplete \\u escape", pos);
        }
        int v = 0;
        for (int i = 0; i < 4; i++) {
            int d = Character.digit(src.charAt(pos + i), 16);
            if (d < 0) {
                throw new JsonParseException("Invalid hex digit in \\u escape", pos + i);
            }
            v = v * 16 + d;
        }
        pos += 4;
        return (char) v;
    }

    private Object number() {
        int start = pos;
        if (src.charAt(pos) == '-') {
            pos++;
        }
        if (pos >= src.length()) {
            throw new JsonParseException("Invalid number", start);
        }
        if (src.charAt(pos) == '0') {
            pos++;
        } else if (isDigit()) {
            digits();
        } else {
            throw new JsonParseException("Invalid number", start);
        }
        boolean integral = true;
        if (pos < src.length() && src.charAt(pos) == '.') {
            integral = false;
            pos++;
            if (!isDigit()) {
                throw new JsonParseException("Digits expected after decimal point", pos);
            }
            digits();
        }
        if (pos < src.length() && (src.charAt(pos) == 'e' || src.charAt(pos) == 'E')) {
            integral = false;
            pos++;
            if (pos < src.length() && (src.charAt(pos) == '+' || src.charAt(pos) == '-')) {
                pos++;
            }
            if (!isDigit()) {
                throw new JsonParseException("Digits expected in exponent", pos);
            }
            digits();
        }
        String text = src.substring(start, pos);
        if (integral) {
            try {
                return Long.valueOf(text);
            } catch (NumberFormatException e) {
                return new BigDecimal(text);
            }
        }
        return new BigDecimal(text);
    }

    private boolean isDigit() {
        return pos < src.length() && src.charAt(pos) >= '0' && src.charAt(pos) <= '9';
    }

    private void digits() {
        while (isDigit()) {
            pos++;
        }
    }

    private void literal(String word) {
        if (!src.startsWith(word, pos)) {
            throw new JsonParseException("Invalid literal", pos);
        }
        pos += word.length();
    }

    private void skipWs() {
        while (pos < src.length()) {
            char c = src.charAt(pos);
            if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
                pos++;
            } else {
                break;
            }
        }
    }

    private char peek() {
        if (pos >= src.length()) {
            throw new JsonParseException("Unexpected end of input", pos);
        }
        return src.charAt(pos);
    }

    private char next() {
        char c = peek();
        pos++;
        return c;
    }

    private void expect(char c) {
        if (peek() != c) {
            throw new JsonParseException("Expected '" + c + "'", pos);
        }
        pos++;
    }
}
