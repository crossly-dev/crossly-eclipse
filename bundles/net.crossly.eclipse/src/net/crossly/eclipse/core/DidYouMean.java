package net.crossly.eclipse.core;

import java.util.Collection;
import java.util.Locale;

/** The closest valid name to a typo, by edit distance. Same rule as crossly-jetbrains' didYouMean. */
public final class DidYouMean {
    private DidYouMean() {}

    /** The closest candidate to {@code input} if it is close enough to be a plausible typo, else null. */
    public static String closest(String input, Collection<String> candidates) {
        if (input == null || input.isEmpty()) return null;
        String best = null;
        int bestDistance = Integer.MAX_VALUE;
        String in = input.toLowerCase(Locale.ROOT);
        for (String c : candidates) {
            int d = distance(in, c.toLowerCase(Locale.ROOT));
            if (d < bestDistance) {
                bestDistance = d;
                best = c;
            }
        }
        int limit = Math.max(2, input.length() / 3);
        if (best != null && bestDistance <= limit) return best;
        // A prefix such as "price" for "price_drop".
        if (input.length() >= 3) {
            for (String c : candidates) if (c.startsWith(input)) return c;
        }
        return null;
    }

    static int distance(String a, String b) {
        int[] prev = new int[b.length() + 1];
        int[] cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(prev[j] + 1, cur[j - 1] + 1), prev[j - 1] + cost);
            }
            int[] t = prev;
            prev = cur;
            cur = t;
        }
        return prev[b.length()];
    }
}
