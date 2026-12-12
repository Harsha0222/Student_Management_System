package com.sms.web;

import com.sms.model.Student;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class JsonUtil {

    private JsonUtil() {
    }

    public static String studentToJson(Student s) {
        return "{"
                + "\"id\":" + s.getId() + ","
                + "\"name\":\"" + escape(s.getName()) + "\","
                + "\"age\":" + s.getAge() + ","
                + "\"email\":\"" + escape(s.getEmail()) + "\","
                + "\"course\":\"" + escape(s.getCourse()) + "\""
                + "}";
    }

    public static String studentsToJson(List<Student> students) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < students.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(studentToJson(students.get(i)));
        }
        sb.append(']');
        return sb.toString();
    }

    public static String errorJson(String message) {
        return "{\"error\":\"" + escape(message == null ? "Unexpected error" : message) + "\"}";
    }

    public static String escape(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '"':
                    sb.append("\\\"");
                    break;
                case '\\':
                    sb.append("\\\\");
                    break;
                case '\b':
                    sb.append("\\b");
                    break;
                case '\f':
                    sb.append("\\f");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    sb.append("\\r");
                    break;
                case '\t':
                    sb.append("\\t");
                    break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.toString();
    }

    /**
     * Parses a flat JSON object of string/number/boolean/null values.
     */
    public static Map<String, String> parseObject(String json) {
        Map<String, String> map = new LinkedHashMap<>();
        if (json == null) {
            throw new IllegalArgumentException("Empty request body.");
        }
        Parser p = new Parser(json);
        p.skipWhitespace();
        p.expect('{');
        p.skipWhitespace();
        if (p.peek() == '}') {
            p.next();
            return map;
        }

        while (true) {
            p.skipWhitespace();
            String key = p.readString();
            p.skipWhitespace();
            p.expect(':');
            p.skipWhitespace();
            String val = p.readValue();
            map.put(key, val);
            p.skipWhitespace();
            char ch = p.peek();
            if (ch == ',') {
                p.next();
            } else if (ch == '}') {
                p.next();
                break;
            } else {
                throw new IllegalArgumentException("Malformed JSON body.");
            }
        }
        return map;
    }

    private static class Parser {
        private final String src;
        private int pos;

        Parser(String src) {
            this.src = src;
        }

        void skipWhitespace() {
            while (pos < src.length() && Character.isWhitespace(src.charAt(pos))) {
                pos++;
            }
        }

        char peek() {
            if (pos >= src.length()) {
                throw new IllegalArgumentException("Unexpected end of JSON.");
            }
            return src.charAt(pos);
        }

        char next() {
            char c = peek();
            pos++;
            return c;
        }

        void expect(char expected) {
            if (next() != expected) {
                throw new IllegalArgumentException("Expected '" + expected + "' in JSON.");
            }
        }

        String readString() {
            expect('"');
            StringBuilder sb = new StringBuilder();
            while (pos < src.length()) {
                char c = next();
                if (c == '"') {
                    return sb.toString();
                }
                if (c == '\\') {
                    char esc = next();
                    switch (esc) {
                        case '"': sb.append('"'); break;
                        case '\\': sb.append('\\'); break;
                        case '/': sb.append('/'); break;
                        case 'b': sb.append('\b'); break;
                        case 'f': sb.append('\f'); break;
                        case 'n': sb.append('\n'); break;
                        case 'r': sb.append('\r'); break;
                        case 't': sb.append('\t'); break;
                        case 'u':
                            if (pos + 4 > src.length()) {
                                throw new IllegalArgumentException("Invalid unicode escape.");
                            }
                            sb.append((char) Integer.parseInt(src.substring(pos, pos + 4), 16));
                            pos += 4;
                            break;
                        default:
                            throw new IllegalArgumentException("Invalid JSON escape.");
                    }
                } else {
                    sb.append(c);
                }
            }
            throw new IllegalArgumentException("Unterminated JSON string.");
        }

        String readValue() {
            char c = peek();
            if (c == '"') {
                return readString();
            }
            int start = pos;
            while (pos < src.length()) {
                char cur = src.charAt(pos);
                if (cur == ',' || cur == '}' || Character.isWhitespace(cur)) {
                    break;
                }
                pos++;
            }
            String raw = src.substring(start, pos);
            if ("null".equals(raw)) {
                return null;
            }
            return raw;
        }
    }
}
