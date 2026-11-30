package net.crossly.eclipse.core;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The bundled automation-recipe-v1 schema as data: the recipe keys, every trigger/condition/action
 * type in schema order, and each type's branch (title, description, config keys).
 */
public final class RecipeSchema {
    public static final List<String> SLOTS = List.of("trigger", "condition", "action");

    private static volatile RecipeSchema instance;

    private final Map<String, Object> root;
    private final Map<String, List<String>> types = new LinkedHashMap<>();
    private final Map<String, Map<String, Map<String, Object>>> branches = new LinkedHashMap<>();

    @SuppressWarnings("unchecked")
    public RecipeSchema(String schemaText) {
        Json.Result r = Json.parse(schemaText);
        if (r.root == null || r.error != null) throw new IllegalArgumentException("Bad recipe schema: " + r.error);
        root = (Map<String, Object>) r.root.toValue();
        for (String slot : SLOTS) {
            List<String> names = new ArrayList<>();
            Map<String, Map<String, Object>> bySlot = new LinkedHashMap<>();
            Map<String, Object> slotSchema = map(map(root, "properties"), slot);
            Object oneOf = slotSchema == null ? null : slotSchema.get("oneOf");
            if (oneOf instanceof List<?> list) {
                for (Object b : list) {
                    if (!(b instanceof Map)) continue;
                    Map<String, Object> branch = (Map<String, Object>) b;
                    Map<String, Object> typeSchema = map(map(branch, "properties"), "type");
                    Object name = typeSchema == null ? null : typeSchema.get("const");
                    if (name instanceof String s) {
                        names.add(s);
                        bySlot.put(s, branch);
                    }
                }
            }
            types.put(slot, Collections.unmodifiableList(names));
            branches.put(slot, bySlot);
        }
    }

    /** The schema bundled with the plugin (schemas/automation-recipe-v1.json on the classpath). */
    public static RecipeSchema bundled() {
        RecipeSchema s = instance;
        if (s == null) {
            synchronized (RecipeSchema.class) {
                s = instance;
                if (s == null) {
                    try (InputStream in = RecipeSchema.class.getResourceAsStream("/" + FileKind.RECIPE.schemaResource)) {
                        if (in == null) throw new IllegalStateException(FileKind.RECIPE.schemaResource + " is not on the classpath");
                        s = new RecipeSchema(new String(in.readAllBytes(), StandardCharsets.UTF_8));
                    } catch (IOException e) {
                        throw new IllegalStateException(e);
                    }
                    instance = s;
                }
            }
        }
        return s;
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> map(Map<String, Object> m, String key) {
        if (m == null) return null;
        Object v = m.get(key);
        return v instanceof Map ? (Map<String, Object>) v : null;
    }

    public static List<String> strings(Object o) {
        List<String> out = new ArrayList<>();
        if (o instanceof List<?> l) for (Object x : l) if (x instanceof String s) out.add(s);
        return out;
    }

    public Map<String, Object> root() {
        return root;
    }

    /** The top-level recipe properties, in schema order. */
    public Set<String> recipeKeys() {
        Map<String, Object> p = map(root, "properties");
        return p == null ? Set.of() : new LinkedHashSet<>(p.keySet());
    }

    public List<String> requiredRecipeKeys() {
        return strings(root.get("required"));
    }

    /** Every type the slot accepts, in schema order. */
    public List<String> types(String slot) {
        return types.getOrDefault(slot, List.of());
    }

    /** The oneOf branch for a type, or null when unknown. */
    public Map<String, Object> branch(String slot, String type) {
        Map<String, Map<String, Object>> m = branches.get(slot);
        return m == null ? null : m.get(type);
    }

    /** The config schema of a type (null when the type takes no config). */
    public Map<String, Object> configSchema(String slot, String type) {
        return map(map(branch(slot, type), "properties"), "config");
    }

    /** The config keys of a type, or null when the type is unknown. */
    public Set<String> configKeys(String slot, String type) {
        if (branch(slot, type) == null) return null;
        Map<String, Object> props = map(configSchema(slot, type), "properties");
        return props == null ? Set.of() : new LinkedHashSet<>(props.keySet());
    }
}
