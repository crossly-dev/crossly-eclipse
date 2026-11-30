package net.crossly.eclipse.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * "Did you mean" for Crossly recipes: a mistyped trigger/condition/action {@code type}, config key or
 * recipe key gets the closest valid name and a replacement for the quick fix ({@code "listing.sol"} to
 * {@code "listing.sold"}). The JSON language server still reports the underlying schema error; this adds
 * the suggestion. Same checks as crossly-jetbrains' CrosslyDidYouMeanInspection.
 */
public final class Problems {
    private Problems() {}

    /** A suggestion: the span to replace (a string literal or a property key, quotes included). */
    public record Problem(int start, int end, String message, String original, String replacement) {
        /** The replacement text, as a JSON string literal. */
        public String replacementLiteral() {
            return Json.quote(replacement);
        }
    }

    /** The suggestions for a recipe or bundle document. Other kinds have none. */
    public static List<Problem> find(String text, FileKind kind, RecipeSchema schema) {
        List<Problem> out = new ArrayList<>();
        if (kind != FileKind.RECIPE && kind != FileKind.BUNDLE) return out;
        Json.Node root = Json.parse(text).root;
        if (root == null || root.type != Json.Type.OBJECT) return out;
        if (kind == FileKind.RECIPE) checkRecipe(root, schema, out);
        Json.Node recipes = root.get("recipes");
        if (recipes != null && recipes.type == Json.Type.ARRAY && root.get("trigger") == null) {
            for (Json.Node r : recipes.children) if (r.type == Json.Type.OBJECT) checkRecipe(r, schema, out);
        }
        return out;
    }

    private static void checkRecipe(Json.Node recipe, RecipeSchema schema, List<Problem> out) {
        Set<String> keys = schema.recipeKeys();
        for (Json.Node p : recipe.children) {
            Json.Node key = p.key();
            if (key == null) continue;
            String name = key.stringValue();
            if (keys.contains(name)) continue;
            String suggestion = DidYouMean.closest(name, keys);
            if (suggestion != null) {
                out.add(new Problem(key.offset, key.end(), "Unknown recipe key \"" + name + "\". Did you mean \"" + suggestion + "\"?", name, suggestion));
            }
        }
        for (String slot : RecipeSchema.SLOTS) {
            Json.Node block = recipe.get(slot);
            if (block == null || block.type != Json.Type.OBJECT) continue;
            Json.Node typeNode = block.get("type");
            if (typeNode == null || typeNode.type != Json.Type.STRING) continue;
            String type = typeNode.stringValue();
            List<String> types = schema.types(slot);
            if (!types.contains(type)) {
                String suggestion = DidYouMean.closest(type, types);
                if (suggestion != null) {
                    out.add(new Problem(typeNode.offset, typeNode.end(), "Unknown " + slot + " type \"" + type + "\". Did you mean \"" + suggestion + "\"?", type, suggestion));
                }
                continue;
            }
            Set<String> known = schema.configKeys(slot, type);
            Json.Node config = block.get("config");
            if (known == null || config == null || config.type != Json.Type.OBJECT) continue;
            for (Json.Node p : config.children) {
                Json.Node key = p.key();
                if (key == null) continue;
                String name = key.stringValue();
                if (known.contains(name)) continue;
                String suggestion = DidYouMean.closest(name, known);
                if (suggestion != null) {
                    out.add(new Problem(key.offset, key.end(), "Unknown config key \"" + name + "\" for " + type + ". Did you mean \"" + suggestion + "\"?", name, suggestion));
                }
            }
        }
    }
}
