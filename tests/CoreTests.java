import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import net.crossly.eclipse.core.DidYouMean;
import net.crossly.eclipse.core.FileKind;
import net.crossly.eclipse.core.Hover;
import net.crossly.eclipse.core.Json;
import net.crossly.eclipse.core.Links;
import net.crossly.eclipse.core.Problems;
import net.crossly.eclipse.core.RecipeSchema;

/**
 * Unit tests for the Eclipse-independent core (net.crossly.eclipse.core), run in CI with plain javac/java:
 *   javac -d build/tests bundles/net.crossly.eclipse/src/net/crossly/eclipse/core/*.java tests/CoreTests.java
 *   java -cp build/tests:bundles/net.crossly.eclipse CoreTests
 * RECIPES_DIR (a checkout of crossly-dev/crossly-recipes) adds a corpus check: no false positives.
 */
public class CoreTests {
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        RecipeSchema schema = RecipeSchema.bundled();

        test("schema lists every trigger, condition and action", () -> {
            check(schema.types("trigger").size() >= 29, "triggers: " + schema.types("trigger").size());
            check(schema.types("condition").size() >= 7, "conditions: " + schema.types("condition").size());
            check(schema.types("action").size() >= 42, "actions: " + schema.types("action").size());
            check(schema.types("trigger").contains("listing.sold"), "listing.sold");
            check(schema.recipeKeys().containsAll(List.of("schemaVersion", "name", "trigger", "action")), "recipe keys");
            check(schema.requiredRecipeKeys().contains("trigger"), "required");
        });

        test("file kinds match crossly-vscode's jsonValidation", () -> {
            eq(FileKind.RECIPE, FileKind.of("a.crossly-recipe.json", "/x/a.crossly-recipe.json"));
            eq(FileKind.BUNDLE, FileKind.of("a.crossly-recipes.json", "/x/a.crossly-recipes.json"));
            eq(FileKind.WORKFLOW, FileKind.of("w.crossly-workflow.json", "/x/w.crossly-workflow.json"));
            eq(FileKind.RECIPE, FileKind.of("x.json", "C:\\src\\crossly-recipes\\recipes\\selling\\x.json"));
            eq(FileKind.BUNDLE, FileKind.of("all.json", "/src/crossly-recipes/recipes/all.json"));
            eq(null, FileKind.of("package.json", "/src/app/package.json"));
            eq(FileKind.RECIPE, FileKind.of("r.json", "/x/r.json", "{ \"$schema\": \"https://crossly.net/schemas/automation-recipe-v1.json\" }"));
            eq(null, FileKind.of("r.txt", "/x/r.txt", "https://crossly.net/schemas/automation-recipe-v1.json"));
        });

        test("JSON parser keeps offsets, accepts JSONC and tolerates errors", () -> {
            String text = "{ // c\n  \"a\": [1, 2.5, true, null, \"x\\\"y\"], /* b */ \"b\": {},\n}";
            Json.Result r = Json.parse(text);
            eq(null, r.error);
            Json.Node a = r.root.get("a");
            eq(Json.Type.ARRAY, a.type);
            eq(5, a.children.size());
            eq("x\"y", a.children.get(4).stringValue());
            eq("\"x\\\"y\"", text.substring(a.children.get(4).offset, a.children.get(4).end()));
            eq(List.of("a", 4), Json.pathOf(a.children.get(4)));
            Json.Result partial = Json.parse("{ \"trigger\": { \"type\": \"listing.sold\" }, \"action\": { \"type\": ");
            check(partial.error != null, "partial has an error");
            eq("listing.sold", Json.find(partial.root, List.of("trigger", "type")).stringValue());
            eq(null, Json.parse("").root);
            eq("\"a\\\\b\\\"\"", Json.quote("a\\b\""));
        });

        test("did you mean", () -> {
            eq("listing.sold", DidYouMean.closest("listing.sol", schema.types("trigger")));
            eq("trigger", DidYouMean.closest("triger", schema.recipeKeys()));
            eq(null, DidYouMean.closest("zzzzzzzzzz", schema.recipeKeys()));
            eq(null, DidYouMean.closest("", schema.recipeKeys()));
        });

        test("fixture bad.crossly-recipe.json gets listing.sol -> listing.sold", () -> {
            String text = read(Path.of("tests/fixtures/bad.crossly-recipe.json"));
            List<Problems.Problem> ps = Problems.find(text, FileKind.RECIPE, schema);
            Problems.Problem p = ps.stream().filter(x -> x.original().equals("listing.sol")).findFirst().orElse(null);
            check(p != null, "a problem for listing.sol: " + ps);
            eq("listing.sold", p.replacement());
            eq("\"listing.sol\"", text.substring(p.start(), p.end()));
            check(p.message().contains("Did you mean \"listing.sold\""), p.message());
        });

        test("good fixtures have no problems", () -> {
            eq(List.of(), Problems.find(read(Path.of("tests/fixtures/good.crossly-recipe.json")), FileKind.RECIPE, schema));
            eq(List.of(), Problems.find(read(Path.of("tests/fixtures/bundle.crossly-recipes.json")), FileKind.BUNDLE, schema));
        });

        test("recipe key, config key and bundle entries", () -> {
            String cond = schema.types("condition").get(0);
            String cfgKey = schema.configKeys("condition", cond).iterator().next();
            String typo = cfgKey.substring(0, cfgKey.length() - 1) + "x";
            String recipe = "{\"schemaVersion\":1,\"name\":\"n\",\"triger\":{\"type\":\"listing.sold\"},"
                    + "\"condition\":{\"type\":\"" + cond + "\",\"config\":{\"" + typo + "\":1}},\"action\":{\"type\":\"inbox.send_thank_you\"}}";
            List<Problems.Problem> ps = Problems.find(recipe, FileKind.RECIPE, schema);
            check(ps.stream().anyMatch(p -> p.original().equals("triger") && p.replacement().equals("trigger")), "triger: " + ps);
            check(ps.stream().anyMatch(p -> p.original().equals(typo) && p.replacement().equals(cfgKey)), "config key: " + ps);
            Problems.Problem k = ps.stream().filter(p -> p.original().equals("triger")).findFirst().get();
            eq("\"triger\"", recipe.substring(k.start(), k.end()));

            String bundle = "{\"schemaVersion\":1,\"recipes\":[{\"schemaVersion\":1,\"name\":\"n\",\"trigger\":{\"type\":\"listing.sol\"},\"action\":{\"type\":\"inbox.send_thank_you\"}}]}";
            List<Problems.Problem> bs = Problems.find(bundle, FileKind.BUNDLE, schema);
            eq(1, bs.size());
            eq("listing.sold", bs.get(0).replacement());
            eq(List.of(), Problems.find(bundle, FileKind.WORKFLOW, schema));
        });

        test("hover on a type value, a key and a config key", () -> {
            String text = read(Path.of("tests/fixtures/good.crossly-recipe.json"));
            int at = text.indexOf("listing.sold");
            check(at > 0, "fixture has listing.sold");
            Hover.Info h = Hover.at(text, at + 2, schema);
            check(h != null, "hover on listing.sold");
            Map<String, Object> branch = schema.branch("trigger", "listing.sold");
            check(h.html().contains(Hover.esc((String) branch.get("title"))), h.html());
            check(h.html().contains("trigger <code>listing.sold</code>"), h.html());
            Hover.Info key = Hover.at(text, text.indexOf("\"name\"") + 2, schema);
            check(key != null && key.html().startsWith("<b>name</b>"), String.valueOf(key));
            Hover.Info typeKey = Hover.at(text, text.indexOf("\"type\"") + 2, schema);
            check(typeKey != null && typeKey.html().contains("which trigger this is"), String.valueOf(typeKey));
            eq(null, Hover.at(text, 0, schema));

            String cond = schema.types("condition").get(0);
            String cfgKey = schema.configKeys("condition", cond).iterator().next();
            String withCond = "{\"condition\":{\"type\":\"" + cond + "\",\"config\":{\"" + cfgKey + "\":[]}}}";
            Hover.Info c = Hover.at(withCond, withCond.indexOf(cfgKey) + 1, schema);
            check(c != null && c.html().startsWith("<b>" + cfgKey + "</b>"), String.valueOf(c));
            String unknown = "{\"trigger\":{\"type\":\"listing.sol\"}}";
            Hover.Info u = Hover.at(unknown, unknown.indexOf("listing.sol") + 1, schema);
            check(u != null && u.html().contains("is not a known trigger type"), String.valueOf(u));
            String inBundle = "{\"recipes\":[{\"action\":{\"type\":\"inbox.send_thank_you\"}}]}";
            Hover.Info b = Hover.at(inBundle, inBundle.indexOf("inbox.send") + 1, schema);
            check(b != null && b.html().contains("action <code>inbox.send_thank_you</code>"), String.valueOf(b));
        });

        test("every branch renders a hover", () -> {
            for (String slot : RecipeSchema.SLOTS) {
                for (String t : schema.types(slot)) {
                    String html = Hover.describeBranch(slot, t, schema.branch(slot, t));
                    check(html.contains("<code>" + Hover.esc(t) + "</code>"), slot + " " + t);
                }
            }
        });

        test("MCP configs are valid JSON with npx -y @crossly/mcp and CROSSLY_PAT", () -> {
            for (String s : List.of(Links.MCP_SERVERS_JSON, Links.MCP_MCPSERVERS_JSON)) {
                Json.Result r = Json.parse(s);
                eq(null, r.error);
                check(s.contains("\"@crossly/mcp\"") && s.contains("CROSSLY_PAT"), s);
            }
            check(Json.find(Json.parse(Links.MCP_SERVERS_JSON).root, List.of("servers", "crossly", "command")) != null, "servers.crossly");
            check(Json.find(Json.parse(Links.MCP_MCPSERVERS_JSON).root, List.of("mcpServers", "crossly", "command")) != null, "mcpServers.crossly");
        });

        test("templates name only schema types", () -> {
            String xml = read(Path.of("bundles/net.crossly.eclipse/templates/crossly-templates.xml"));
            for (String name : List.of("crossly-recipe", "crossly-recipe-condition", "crossly-bundle", "crossly-trigger", "crossly-condition", "crossly-action")) {
                check(xml.contains("name=\"" + name + "\""), name);
            }
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\$\\{(trigger|condition|action):choice\\(([^)]*)\\)\\}").matcher(xml);
            int n = 0;
            while (m.find()) {
                n++;
                List<String> values = new ArrayList<>();
                for (String v : m.group(2).split(",")) values.add(v.replaceAll("^'|'$", ""));
                eq(schema.types(m.group(1)), values);
            }
            check(n == 7, "7 type pick lists, found " + n);
        });

        String corpus = System.getenv("RECIPES_DIR");
        if (corpus != null && Files.isDirectory(Path.of(corpus, "recipes"))) {
            test("no suggestions on the crossly-recipes corpus", () -> {
                List<Path> files;
                try (Stream<Path> s = Files.walk(Path.of(corpus, "recipes"))) {
                    files = s.filter(p -> p.toString().endsWith(".json")).toList();
                }
                check(files.size() > 5, "corpus has recipes: " + files.size());
                for (Path f : files) {
                    String unix = f.toAbsolutePath().toString().replace('\\', '/');
                    String fake = unix.replace(Path.of(corpus).toAbsolutePath().toString().replace('\\', '/'), "/x/crossly-recipes");
                    FileKind kind = FileKind.of(f.getFileName().toString(), fake);
                    check(kind != null, "kind of " + fake);
                    List<Problems.Problem> ps = Problems.find(read(f), kind, schema);
                    check(ps.isEmpty(), f + ": " + ps);
                }
            });
        } else {
            System.out.println("SKIP corpus check (set RECIPES_DIR to a crossly-recipes checkout)");
        }

        System.out.println(passed + " passed, " + failures.size() + " failed");
        for (String f : failures) System.out.println("FAIL " + f);
        if (!failures.isEmpty()) System.exit(1);
    }

    interface Body {
        void run() throws Exception;
    }

    static void test(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL " + name + ": " + t);
        }
    }

    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }

    static void eq(Object expected, Object actual) {
        if (expected == null ? actual != null : !expected.equals(actual)) throw new AssertionError("expected " + expected + ", got " + actual);
    }

    static String read(Path p) throws IOException {
        return Files.readString(p, StandardCharsets.UTF_8);
    }
}
