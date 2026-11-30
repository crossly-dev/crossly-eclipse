package net.crossly.eclipse.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hover docs for recipe files, drawn from the schema itself: hover a trigger, condition or action
 * "type" value for its title, description and config keys, or a key for its description. A port of
 * crossly-vscode's src/hover.js that renders the small HTML subset Eclipse hovers display.
 */
public final class Hover {
    private Hover() {}

    /** Hover text (HTML) and the span it is about. */
    public record Info(int start, int end, String html) {}

    /** The hover at {@code offset} in a recipe or bundle document, or null. */
    public static Info at(String text, int offset, RecipeSchema schema) {
        Json.Node root = Json.parse(text).root;
        Json.Node node = Json.nodeAt(root, offset);
        if (node == null) return null;
        boolean atKey;
        if (node.type == Json.Type.OBJECT || node.type == Json.Type.ARRAY || node.type == Json.Type.PROPERTY) return null;
        atKey = node.parent != null && node.parent.type == Json.Type.PROPERTY && node.parent.key() == node;
        List<Object> path = Json.pathOf(node);
        String html = describe(root, path, atKey, schema);
        return html == null ? null : new Info(node.offset, node.end(), html);
    }

    static String describe(Json.Node root, List<Object> path, boolean atKey, RecipeSchema schema) {
        if (path.isEmpty()) return null;
        List<Object> prefix = List.of();
        if ("recipes".equals(path.get(0)) && path.size() > 1 && path.get(1) instanceof Integer) {
            prefix = path.subList(0, 2);
            path = path.subList(2, path.size());
        } else if ("recipes".equals(path.get(0)) && path.size() == 1) {
            return "A bundle: <code>{ \"schemaVersion\": 1, \"recipes\": [ &#8230; ] }</code>, each entry one automation recipe.";
        }
        if (path.isEmpty()) return null;

        Map<String, Object> props = RecipeSchema.map(schema.root(), "properties");
        if (path.size() == 1 && path.get(0) instanceof String key) {
            Map<String, Object> p = RecipeSchema.map(props, key);
            if (p == null) return null;
            if (RecipeSchema.SLOTS.contains(key) && !atKey) return null;
            return describeProperty(key, p, schema.requiredRecipeKeys().contains(key));
        }

        Object slotSeg = path.get(0);
        if (!(slotSeg instanceof String slot) || !RecipeSchema.SLOTS.contains(slot)) return null;

        List<Object> typePath = new ArrayList<>(prefix);
        typePath.add(slot);
        typePath.add("type");
        Json.Node typeNode = Json.find(root, typePath);
        String type = typeNode == null ? null : typeNode.stringValue();
        Map<String, Object> branch = type == null ? null : schema.branch(slot, type);

        if (path.size() == 2 && "type".equals(path.get(1))) {
            if (atKey) {
                int n = schema.types(slot).size();
                return "<b>type</b>: which " + slot + " this is. One of " + n + " values; hover the value for its documentation.";
            }
            if (branch == null) return type == null ? null : "<code>" + esc(type) + "</code> is not a known " + slot + " type.";
            return describeBranch(slot, type, branch);
        }
        if (branch == null) return null;
        if (path.size() == 2 && "config".equals(path.get(1))) return describeBranch(slot, type, branch);
        if (path.size() == 3 && "config".equals(path.get(1)) && path.get(2) instanceof String key) {
            Map<String, Object> cfg = schema.configSchema(slot, type);
            Map<String, Object> p = RecipeSchema.map(RecipeSchema.map(cfg, "properties"), key);
            if (p == null) return "<code>" + esc(key) + "</code> is not a config key of <code>" + esc(type) + "</code>.";
            return describeProperty(key, p, RecipeSchema.strings(cfg.get("required")).contains(key));
        }
        return null;
    }

    /** HTML for one trigger/condition/action branch. */
    public static String describeBranch(String slot, String type, Map<String, Object> branch) {
        StringBuilder sb = new StringBuilder();
        Object title = branch.get("title");
        sb.append("<b>").append(esc(title instanceof String s ? s : type)).append("</b> &#183; ").append(slot)
                .append(" <code>").append(esc(type)).append("</code>");
        if (branch.get("description") instanceof String d) sb.append("<p>").append(md(d)).append("</p>");
        Map<String, Object> cfg = RecipeSchema.map(RecipeSchema.map(branch, "properties"), "config");
        Map<String, Object> cfgProps = RecipeSchema.map(cfg, "properties");
        if (cfgProps != null && !cfgProps.isEmpty()) {
            Set<String> req = Set.copyOf(RecipeSchema.strings(cfg.get("required")));
            sb.append("<p><b>config</b></p><dl>");
            for (String k : cfgProps.keySet()) {
                Map<String, Object> p = RecipeSchema.map(cfgProps, k);
                sb.append("<dt><code>").append(esc(k)).append("</code>");
                if (req.contains(k)) sb.append(" (required)");
                String t = typeLine(p);
                if (!t.isEmpty()) sb.append(" ").append(t);
                sb.append("</dt>");
                if (p != null && p.get("description") instanceof String d) sb.append("<dd>").append(md(d)).append("</dd>");
            }
            sb.append("</dl>");
        } else {
            sb.append("<p><i>No config.</i></p>");
        }
        return sb.toString();
    }

    static String describeProperty(String name, Map<String, Object> s, boolean required) {
        StringBuilder sb = new StringBuilder("<b>").append(esc(name)).append("</b>");
        if (required) sb.append(" (required)");
        String t = typeLine(s);
        if (!t.isEmpty()) sb.append(" ").append(t);
        if (s.get("title") instanceof String title && !title.equals(name)) sb.append("<p>").append(md(title)).append("</p>");
        if (s.get("description") instanceof String d) sb.append("<p>").append(md(d)).append("</p>");
        Object min = s.get("minLength");
        Object max = s.get("maxLength");
        if (min != null || max != null) {
            sb.append("<p>Length ").append(min == null ? "0" : String.valueOf(min)).append(" to ")
                    .append(max == null ? "&#8734;" : String.valueOf(max)).append(".</p>");
        }
        return sb.toString();
    }

    static String typeLine(Map<String, Object> s) {
        if (s == null) return "";
        if (s.containsKey("const")) return "<code>" + esc(literal(s.get("const"))) + "</code>";
        if (s.get("enum") instanceof List<?> e) {
            List<String> parts = new ArrayList<>();
            for (Object x : e) parts.add("<code>" + esc(literal(x)) + "</code>");
            return String.join(" | ", parts);
        }
        if ("array".equals(s.get("type")) && RecipeSchema.map(s, "items") != null) return "array of " + typeLine(RecipeSchema.map(s, "items"));
        Object type = s.get("type");
        if (type instanceof String t) return "<code>" + esc(t) + "</code>";
        if (type instanceof List<?> l) return "<code>" + esc(String.join(" | ", RecipeSchema.strings(l))) + "</code>";
        return "";
    }

    private static String literal(Object v) {
        if (v instanceof String s) return Json.quote(s);
        if (v instanceof Double d && d == Math.rint(d) && !Double.isInfinite(d)) return String.valueOf(d.longValue());
        return String.valueOf(v);
    }

    public static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private static final Pattern CODE = Pattern.compile("`([^`]+)`");

    /** Escapes, then turns `code` spans into <code> (the only markdown the schema descriptions use). */
    static String md(String s) {
        Matcher m = CODE.matcher(esc(s));
        StringBuilder sb = new StringBuilder();
        while (m.find()) m.appendReplacement(sb, Matcher.quoteReplacement("<code>" + m.group(1) + "</code>"));
        m.appendTail(sb);
        return sb.toString();
    }
}
