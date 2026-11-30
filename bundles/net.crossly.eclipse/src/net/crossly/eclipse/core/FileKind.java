package net.crossly.eclipse.core;

import java.util.Locale;

/**
 * The Crossly JSON document kinds, matched by file name exactly like crossly-vscode's jsonValidation
 * and crossly-jetbrains' CrosslyFileKind.
 */
public enum FileKind {
    RECIPE("schemas/automation-recipe-v1.json", "https://crossly.net/schemas/automation-recipe-v1.json", "Crossly automation recipe"),
    BUNDLE("schemas/automation-recipe-bundle-v1.json", "https://crossly.net/schemas/automation-recipe-bundle-v1.json", "Crossly automation recipe bundle"),
    WORKFLOW("schemas/workflow-v1.json", "https://crossly.net/schemas/workflow-v1.json", "Crossly workflow");

    public final String schemaResource;
    public final String schemaUrl;
    public final String displayName;

    FileKind(String schemaResource, String schemaUrl, String displayName) {
        this.schemaResource = schemaResource;
        this.schemaUrl = schemaUrl;
        this.displayName = displayName;
    }

    private static final String RECIPES_DIR = "/crossly-recipes/recipes/";

    /** The kind of a file from its name and full path, or null when it is not a Crossly file. */
    public static FileKind of(String name, String path) {
        String lower = name == null ? "" : name.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".crossly-recipe.json")) return RECIPE;
        if (lower.endsWith(".crossly-recipes.json")) return BUNDLE;
        if (lower.endsWith(".crossly-workflow.json")) return WORKFLOW;
        // A checkout of crossly-dev/crossly-recipes: recipes/**/*.json are recipes, recipes/all.json the bundle.
        String unixPath = path == null ? "" : path.replace('\\', '/');
        if (lower.endsWith(".json") && unixPath.contains(RECIPES_DIR)) {
            return unixPath.endsWith(RECIPES_DIR + "all.json") ? BUNDLE : RECIPE;
        }
        return null;
    }

    /**
     * The kind of a document: by name first, else by a "$schema" naming a Crossly schema near the top
     * of a .json/.jsonc file (as crossly-vscode's isRecipeDocument does).
     */
    public static FileKind of(String name, String path, String text) {
        FileKind k = of(name, path);
        if (k != null || text == null) return k;
        String lower = name == null ? "" : name.toLowerCase(Locale.ROOT);
        if (!lower.endsWith(".json") && !lower.endsWith(".jsonc")) return null;
        String head = text.length() > 2000 ? text.substring(0, 2000) : text;
        if (head.contains(BUNDLE.schemaUrl)) return BUNDLE;
        if (head.contains(RECIPE.schemaUrl)) return RECIPE;
        if (head.contains(WORKFLOW.schemaUrl)) return WORKFLOW;
        return null;
    }
}
