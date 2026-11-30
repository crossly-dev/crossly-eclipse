package net.crossly.eclipse.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A small, error-tolerant JSON (and JSONC: comments, trailing commas) parser that keeps every node's
 * offset and length in the source text, the way jsonc-parser's parseTree does for crossly-vscode.
 * A document with a syntax error still yields the tree up to the error, so hover and diagnostics keep
 * working while the user types. No Eclipse dependencies: unit-tested in plain Java.
 */
public final class Json {

    public enum Type { OBJECT, ARRAY, PROPERTY, STRING, NUMBER, BOOLEAN, NULL }

    /** A node of the parse tree. A PROPERTY's children are its key (a STRING) and, once parsed, its value. */
    public static final class Node {
        public final Type type;
        public final int offset;
        public int length;
        public Object value; // STRING: String, NUMBER: Double/Long, BOOLEAN: Boolean
        public Node parent;
        public final List<Node> children = new ArrayList<>();

        Node(Type type, int offset, Node parent) {
            this.type = type;
            this.offset = offset;
            this.parent = parent;
        }

        public int end() {
            return offset + length;
        }

        /** The key node of a PROPERTY. */
        public Node key() {
            return type == Type.PROPERTY && !children.isEmpty() ? children.get(0) : null;
        }

        /** The value node of a PROPERTY, or null while it is missing. */
        public Node valueNode() {
            return type == Type.PROPERTY && children.size() > 1 ? children.get(1) : null;
        }

        /** An OBJECT's property with this key (the last one, as JSON.parse would), or null. */
        public Node property(String name) {
            if (type != Type.OBJECT) return null;
            Node found = null;
            for (Node p : children) {
                Node k = p.key();
                if (k != null && name.equals(k.value)) found = p;
            }
            return found;
        }

        /** The value of an OBJECT's property, or null. */
        public Node get(String name) {
            Node p = property(name);
            return p == null ? null : p.valueNode();
        }

        public String stringValue() {
            return type == Type.STRING ? (String) value : null;
        }

        /** The plain Java value: Map (insertion-ordered), List, String, Number, Boolean or null. */
        public Object toValue() {
            switch (type) {
                case OBJECT: {
                    Map<String, Object> m = new LinkedHashMap<>();
                    for (Node p : children) {
                        Node k = p.key();
                        Node v = p.valueNode();
                        if (k != null && v != null) m.put((String) k.value, v.toValue());
                    }
                    return m;
                }
                case ARRAY: {
                    List<Object> l = new ArrayList<>();
                    for (Node c : children) l.add(c.toValue());
                    return l;
                }
                case NULL:
                    return null;
                default:
                    return value;
            }
        }

        @Override
        public String toString() {
            return type + "@" + offset + "+" + length;
        }
    }

    /** The result of a parse: the root (null for an empty or unparseable document) and the first error. */
    public static final class Result {
        public final Node root;
        public final String error;
        public final int errorOffset;

        Result(Node root, String error, int errorOffset) {
            this.root = root;
            this.error = error;
            this.errorOffset = errorOffset;
        }
    }

    private static final class SyntaxError extends RuntimeException {
        private static final long serialVersionUID = 1L;
        final int at;

        SyntaxError(String message, int at) {
            super(message, null, false, false);
            this.at = at;
        }
    }

    private final String text;
    private int pos;
    private Node root;

    private Json(String text) {
        this.text = text;
    }

    public static Result parse(String text) {
        Json p = new Json(text == null ? "" : text);
        try {
            p.skipWs();
            if (p.pos >= p.text.length()) return new Result(null, null, -1);
            p.root = p.value(null);
            p.skipWs();
            if (p.pos < p.text.length()) throw new SyntaxError("Unexpected content after the JSON value", p.pos);
            return new Result(p.root, null, -1);
        } catch (SyntaxError e) {
            p.closeOpen(e.at);
            return new Result(p.root, e.getMessage(), e.at);
        }
    }

    // Nodes still open when an error stops the parse: their length runs to the error.
    private final List<Node> open = new ArrayList<>();

    private void closeOpen(int at) {
        for (Node n : open) n.length = Math.max(0, Math.min(text.length(), Math.max(at, n.offset)) - n.offset);
        open.clear();
    }

    private Node value(Node parent) {
        skipWs();
        if (pos >= text.length()) throw new SyntaxError("Unexpected end of input", pos);
        char c = text.charAt(pos);
        switch (c) {
            case '{':
                return object(parent);
            case '[':
                return array(parent);
            case '"':
                return string(parent);
            case 't':
                return literal(parent, "true", Type.BOOLEAN, Boolean.TRUE);
            case 'f':
                return literal(parent, "false", Type.BOOLEAN, Boolean.FALSE);
            case 'n':
                return literal(parent, "null", Type.NULL, null);
            default:
                if (c == '-' || (c >= '0' && c <= '9')) return number(parent);
                throw new SyntaxError("Unexpected character '" + c + "'", pos);
        }
    }

    private Node add(Node parent, Node child) {
        if (parent != null) parent.children.add(child);
        else if (root == null) root = child;
        return child;
    }

    private Node object(Node parent) {
        Node obj = add(parent, new Node(Type.OBJECT, pos, parent));
        open.add(obj);
        pos++; // {
        skipWs();
        if (peek() == '}') {
            pos++;
        } else {
            while (true) {
                skipWs();
                if (peek() != '"') throw new SyntaxError("Expected a property name", pos);
                Node prop = add(obj, new Node(Type.PROPERTY, pos, obj));
                open.add(prop);
                Node key = string(prop);
                prop.length = key.length;
                skipWs();
                if (peek() != ':') throw new SyntaxError("Expected ':'", pos);
                pos++;
                Node v = value(prop);
                prop.length = v.end() - prop.offset;
                open.remove(prop);
                skipWs();
                char c = peek();
                if (c == ',') {
                    pos++;
                    skipWs();
                    if (peek() == '}') { // trailing comma (JSONC)
                        pos++;
                        break;
                    }
                    continue;
                }
                if (c == '}') {
                    pos++;
                    break;
                }
                throw new SyntaxError("Expected ',' or '}'", pos);
            }
        }
        obj.length = pos - obj.offset;
        open.remove(obj);
        return obj;
    }

    private Node array(Node parent) {
        Node arr = add(parent, new Node(Type.ARRAY, pos, parent));
        open.add(arr);
        pos++; // [
        skipWs();
        if (peek() == ']') {
            pos++;
        } else {
            while (true) {
                value(arr);
                skipWs();
                char c = peek();
                if (c == ',') {
                    pos++;
                    skipWs();
                    if (peek() == ']') {
                        pos++;
                        break;
                    }
                    continue;
                }
                if (c == ']') {
                    pos++;
                    break;
                }
                throw new SyntaxError("Expected ',' or ']'", pos);
            }
        }
        arr.length = pos - arr.offset;
        open.remove(arr);
        return arr;
    }

    private Node string(Node parent) {
        int start = pos;
        pos++; // "
        StringBuilder sb = new StringBuilder();
        while (true) {
            if (pos >= text.length()) throw new SyntaxError("Unterminated string", start);
            char c = text.charAt(pos++);
            if (c == '"') break;
            if (c == '\n') throw new SyntaxError("Unterminated string", start);
            if (c == '\\') {
                if (pos >= text.length()) throw new SyntaxError("Unterminated string", start);
                char e = text.charAt(pos++);
                switch (e) {
                    case '"': sb.append('"'); break;
                    case '\\': sb.append('\\'); break;
                    case '/': sb.append('/'); break;
                    case 'b': sb.append('\b'); break;
                    case 'f': sb.append('\f'); break;
                    case 'n': sb.append('\n'); break;
                    case 'r': sb.append('\r'); break;
                    case 't': sb.append('\t'); break;
                    case 'u':
                        if (pos + 4 > text.length()) throw new SyntaxError("Bad unicode escape", pos);
                        try {
                            sb.append((char) Integer.parseInt(text.substring(pos, pos + 4), 16));
                        } catch (NumberFormatException ex) {
                            throw new SyntaxError("Bad unicode escape", pos);
                        }
                        pos += 4;
                        break;
                    default:
                        throw new SyntaxError("Bad escape '\\" + e + "'", pos - 2);
                }
            } else {
                sb.append(c);
            }
        }
        Node n = add(parent, new Node(Type.STRING, start, parent));
        n.length = pos - start;
        n.value = sb.toString();
        return n;
    }

    private Node literal(Node parent, String word, Type type, Object value) {
        if (!text.startsWith(word, pos)) throw new SyntaxError("Unexpected token", pos);
        Node n = add(parent, new Node(type, pos, parent));
        n.length = word.length();
        n.value = value;
        pos += word.length();
        return n;
    }

    private Node number(Node parent) {
        int start = pos;
        if (peek() == '-') pos++;
        while (pos < text.length()) {
            char c = text.charAt(pos);
            if ((c >= '0' && c <= '9') || c == '.' || c == 'e' || c == 'E' || c == '+' || c == '-') pos++;
            else break;
        }
        String s = text.substring(start, pos);
        Object v;
        try {
            v = s.contains(".") || s.contains("e") || s.contains("E") ? (Object) Double.valueOf(s) : (Object) Long.valueOf(s);
        } catch (NumberFormatException e) {
            throw new SyntaxError("Bad number", start);
        }
        Node n = add(parent, new Node(Type.NUMBER, start, parent));
        n.length = pos - start;
        n.value = v;
        return n;
    }

    private char peek() {
        return pos < text.length() ? text.charAt(pos) : '\0';
    }

    private void skipWs() {
        while (pos < text.length()) {
            char c = text.charAt(pos);
            if (c == ' ' || c == '\t' || c == '\n' || c == '\r' || c == '﻿') {
                pos++;
            } else if (c == '/' && pos + 1 < text.length() && text.charAt(pos + 1) == '/') {
                while (pos < text.length() && text.charAt(pos) != '\n') pos++;
            } else if (c == '/' && pos + 1 < text.length() && text.charAt(pos + 1) == '*') {
                int close = text.indexOf("*/", pos + 2);
                pos = close < 0 ? text.length() : close + 2;
            } else {
                break;
            }
        }
    }

    // ---- Navigation ----

    /** The innermost node whose span contains {@code offset} (end exclusive, except for an empty span). */
    public static Node nodeAt(Node root, int offset) {
        if (root == null || offset < root.offset || offset > root.end()) return null;
        Node cur = root;
        outer:
        while (true) {
            for (Node c : cur.children) {
                if (offset >= c.offset && offset < c.end()) {
                    cur = c;
                    continue outer;
                }
            }
            return cur;
        }
    }

    /** The JSON path to a node: property names and array indices, as jsonc-parser's getNodePath. */
    public static List<Object> pathOf(Node node) {
        List<Object> path = new ArrayList<>();
        Node n = node;
        while (n != null && n.parent != null) {
            Node p = n.parent;
            if (p.type == Type.PROPERTY) {
                if (p.key() != null) path.add(p.key().value);
                n = p.parent; // the object holding the property
            } else if (p.type == Type.ARRAY) {
                path.add(p.children.indexOf(n));
                n = p;
            } else {
                n = p;
            }
        }
        Collections.reverse(path);
        return path;
    }

    /** The node at a path of property names and array indices, or null. */
    public static Node find(Node root, List<?> path) {
        Node n = root;
        for (Object seg : path) {
            if (n == null) return null;
            if (seg instanceof Integer i && n.type == Type.ARRAY) {
                n = i >= 0 && i < n.children.size() ? n.children.get(i) : null;
            } else if (seg instanceof String s && n.type == Type.OBJECT) {
                n = n.get(s);
            } else {
                return null;
            }
        }
        return n;
    }

    /** A JSON string literal for {@code s}. */
    public static String quote(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        return sb.append('"').toString();
    }
}
