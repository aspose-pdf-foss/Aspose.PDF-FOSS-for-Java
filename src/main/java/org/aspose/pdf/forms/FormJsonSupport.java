package org.aspose.pdf.forms;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal zero-dependency JSON support for AcroForm export/import
 * ({@link Form#exportJson}, {@link Form#importJson}). Emits and parses the field
 * schema {@code [{"Name":..,"Flags":..,"Value":..}, ...]} used by the
 * Aspose-compatible form-JSON API.
 */
public final class FormJsonSupport {

    private FormJsonSupport() {
    }

    /** JSON-escapes a string value. */
    public static String escape(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder b = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                case '\b': b.append("\\b"); break;
                case '\f': b.append("\\f"); break;
                default:
                    if (c < 0x20) {
                        b.append(String.format("\\u%04x", (int) c));
                    } else {
                        b.append(c);
                    }
            }
        }
        return b.toString();
    }

    /** One exported field object. */
    public static final class FieldEntry {
        final String name;
        final int flags;
        final String value;

        public FieldEntry(String name, int flags, String value) {
            this.name = name;
            this.flags = flags;
            this.value = value;
        }
    }

    /** Serializes field entries to a JSON array (indented or single-line). */
    public static String toJson(List<FieldEntry> entries, boolean indented) {
        if (entries.isEmpty()) {
            return "[]";
        }
        StringBuilder b = new StringBuilder();
        if (indented) {
            b.append("[\n");
            for (int i = 0; i < entries.size(); i++) {
                FieldEntry e = entries.get(i);
                b.append("  {\n");
                b.append("    \"Name\": \"").append(escape(e.name)).append("\",\n");
                b.append("    \"Flags\": ").append(e.flags).append(",\n");
                b.append("    \"Value\": \"").append(escape(e.value)).append("\"\n");
                b.append("  }").append(i + 1 < entries.size() ? ",\n" : "\n");
            }
            b.append("]");
        } else {
            b.append("[");
            for (int i = 0; i < entries.size(); i++) {
                FieldEntry e = entries.get(i);
                if (i > 0) {
                    b.append(",");
                }
                b.append("{\"Name\":\"").append(escape(e.name)).append("\",")
                        .append("\"Flags\":").append(e.flags).append(",")
                        .append("\"Value\":\"").append(escape(e.value)).append("\"}");
            }
            b.append("]");
        }
        return b.toString();
    }

    /** Serializes one XFA field as its nested SOM path and terminal value. */
    static String xfaFieldToJson(String fullName, int flags, String value, boolean indented) {
        String[] path = fullName.split("\\.");
        StringBuilder out = new StringBuilder();
        out.append('[');
        appendXfaField(out, path, 0, flags, value, indented, 1);
        if (indented) out.append('\n');
        return out.append(']').toString();
    }

    private static void appendXfaField(StringBuilder out, String[] path, int index,
                                       int flags, String value, boolean pretty, int depth) {
        if (pretty) { out.append('\n'); for (int i = 0; i < depth; i++) out.append("  "); }
        out.append('{');
        if (pretty) out.append('\n');
        if (pretty) for (int i = 0; i < depth + 1; i++) out.append("  ");
        out.append("\"Name\":").append(pretty ? " \"" : "\"").append(escape(path[index])).append('"');
        out.append(','); if (pretty) out.append('\n');
        if (pretty) for (int i = 0; i < depth + 1; i++) out.append("  ");
        if (index + 1 < path.length) {
            out.append("\"ChildFields\":").append(pretty ? " [" : "[");
            appendXfaField(out, path, index + 1, flags, value, pretty, depth + 2);
            if (pretty) { out.append('\n'); for (int i = 0; i < depth + 1; i++) out.append("  "); }
            out.append(']');
        } else {
            out.append("\"Flags\":").append(pretty ? " " : "").append(flags).append(',');
            if (pretty) { out.append('\n'); for (int i = 0; i < depth + 1; i++) out.append("  "); }
            out.append("\"Value\":").append(pretty ? " \"" : "\"").append(escape(value)).append('"');
        }
        if (pretty) { out.append('\n'); for (int i = 0; i < depth; i++) out.append("  "); }
        out.append('}');
    }

    /** Serializes dynamic XFA dataset elements, retaining sibling instance indices. */
    public static String xfaDataToJson(org.w3c.dom.Document datasets, boolean indented) {
        if (datasets == null) return "[]";
        org.w3c.dom.NodeList roots = datasets.getElementsByTagNameNS("http://www.xfa.org/schema/xfa-data/1.0/", "data");
        if (roots.getLength() == 0) return "[]";
        StringBuilder out = new StringBuilder("[");
        appendXfaChildren(out, roots.item(0), indented, 1);
        if (indented && out.length() > 1) out.append('\n');
        return out.append(']').toString();
    }

    private static void appendXfaChildren(StringBuilder out, org.w3c.dom.Node parent,
                                          boolean pretty, int depth) {
        if (depth > 256) throw new IllegalArgumentException("XFA data nesting exceeds 256 levels");
        java.util.Map<String, Integer> indices = new java.util.HashMap<>();
        boolean first = true;
        for (org.w3c.dom.Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node.getNodeType() != org.w3c.dom.Node.ELEMENT_NODE) continue;
            String local = node.getLocalName() != null ? node.getLocalName() : node.getNodeName();
            int index = indices.getOrDefault(local, 0);
            indices.put(local, index + 1);
            if (!first) out.append(',');
            first = false;
            if (pretty) { out.append('\n'); for (int i = 0; i < depth; i++) out.append("  "); }
            out.append("{\"Name\":").append(pretty ? " \"" : "\"")
                    .append(escape(local)).append('[').append(index).append("]\",");
            boolean hasChildren = false;
            for (org.w3c.dom.Node child = node.getFirstChild(); child != null; child = child.getNextSibling()) {
                if (child.getNodeType() == org.w3c.dom.Node.ELEMENT_NODE) { hasChildren = true; break; }
            }
            if (pretty) out.append(' ');
            if (hasChildren) {
                out.append("\"ChildFields\":").append(pretty ? " [" : "[");
                appendXfaChildren(out, node, pretty, depth + 1);
                if (pretty) { out.append('\n'); for (int i = 0; i < depth; i++) out.append("  "); }
                out.append(']');
            } else {
                out.append("\"Value\":").append(pretty ? " \"" : "\"")
                        .append(escape(node.getTextContent())).append('"');
            }
            out.append('}');
        }
    }

    // ─── Minimal JSON parser (objects, arrays, strings, numbers, literals) ───

    /** Parses a JSON document into Java objects (Map/List/String/Double/Boolean/null). */
    public static Object parse(String json) {
        return new Parser(json).parseValue();
    }

    private static final class Parser {
        private final String s;
        private int i;

        Parser(String s) {
            this.s = s;
        }

        Object parseValue() {
            skipWs();
            char c = peek();
            switch (c) {
                case '{': return parseObject();
                case '[': return parseArray();
                case '"': return parseString();
                case 't': expect("true"); return Boolean.TRUE;
                case 'f': expect("false"); return Boolean.FALSE;
                case 'n': expect("null"); return null;
                default: return parseNumber();
            }
        }

        private Map<String, Object> parseObject() {
            Map<String, Object> m = new LinkedHashMap<>();
            i++; // {
            skipWs();
            if (peek() == '}') { i++; return m; }
            while (true) {
                skipWs();
                String key = parseString();
                skipWs();
                i++; // :
                Object val = parseValue();
                m.put(key, val);
                skipWs();
                char c = peek();
                i++; // , or }
                if (c == '}') break;
            }
            return m;
        }

        private List<Object> parseArray() {
            List<Object> a = new ArrayList<>();
            i++; // [
            skipWs();
            if (peek() == ']') { i++; return a; }
            while (true) {
                a.add(parseValue());
                skipWs();
                char c = peek();
                i++; // , or ]
                if (c == ']') break;
            }
            return a;
        }

        private String parseString() {
            StringBuilder b = new StringBuilder();
            i++; // opening quote
            while (i < s.length()) {
                char c = s.charAt(i++);
                if (c == '"') break;
                if (c == '\\' && i < s.length()) {
                    char e = s.charAt(i++);
                    switch (e) {
                        case '"': b.append('"'); break;
                        case '\\': b.append('\\'); break;
                        case '/': b.append('/'); break;
                        case 'n': b.append('\n'); break;
                        case 'r': b.append('\r'); break;
                        case 't': b.append('\t'); break;
                        case 'b': b.append('\b'); break;
                        case 'f': b.append('\f'); break;
                        case 'u':
                            b.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                            i += 4;
                            break;
                        default: b.append(e);
                    }
                } else {
                    b.append(c);
                }
            }
            return b.toString();
        }

        private Object parseNumber() {
            int start = i;
            while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) {
                i++;
            }
            return Double.parseDouble(s.substring(start, i));
        }

        private void expect(String lit) {
            i += lit.length();
        }

        private char peek() {
            return i < s.length() ? s.charAt(i) : '\0';
        }

        private void skipWs() {
            while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
                i++;
            }
        }
    }
}
