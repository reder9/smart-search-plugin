package io.jenkins.plugins.smartsearch.engine;

import edu.umd.cs.findbugs.annotations.CheckForNull;
import edu.umd.cs.findbugs.annotations.NonNull;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Multi-token fuzzy, word-boundary, acronym, and typo-tolerant scorer for Jenkins entities.
 */
public final class SmartSearchScorer {

    private SmartSearchScorer() {}

    /**
     * Scores a single query token against a candidate string.
     * Returns 0 if the token does not match.
     */
    public static int scoreSingleToken(@CheckForNull String candidate, @NonNull String lowerToken) {
        if (candidate == null || candidate.isEmpty() || lowerToken.isEmpty()) {
            return 0;
        }
        String lower = candidate.toLowerCase(Locale.ROOT);

        if (lower.equals(lowerToken)) {
            return 1000;
        }
        if (lower.startsWith(lowerToken)) {
            int lengthBonus = Math.max(0, 40 - Math.min(40, lower.length() - lowerToken.length()));
            return 840 + lengthBonus;
        }

        List<String> words = splitWords(lower);
        for (int i = 0; i < words.size(); i++) {
            String w = words.get(i);
            if (w.equals(lowerToken)) {
                return 820 - Math.min(40, i * 8);
            }
            if (w.startsWith(lowerToken)) {
                return 740 - Math.min(40, i * 8);
            }
        }

        // Acronym / initials match (e.g., "dab" -> "docker-agent-builder", "ppv" -> "python-plugin-verification")
        if (lowerToken.length() >= 2 && words.size() >= lowerToken.length()) {
            StringBuilder initials = new StringBuilder(words.size());
            for (String w : words) {
                if (!w.isEmpty()) {
                    initials.append(w.charAt(0));
                }
            }
            String acronym = initials.toString();
            if (acronym.equals(lowerToken)) {
                return 720;
            }
            if (acronym.startsWith(lowerToken) || acronym.contains(lowerToken)) {
                return 670;
            }
        }

        int subIdx = lower.indexOf(lowerToken);
        if (subIdx >= 0) {
            return 560 - Math.min(60, subIdx * 2);
        }

        // Subsequence match (e.g., "dkrbldr" or "bldcomp" -> "build-comparator")
        if (lowerToken.length() >= 3 && isSubsequence(lower, lowerToken)) {
            return 410;
        }

        // 1-edit distance typo tolerance against individual words (for tokens >= 4 chars, e.g. "pythn" -> "python")
        if (lowerToken.length() >= 4) {
            for (String w : words) {
                if (Math.abs(w.length() - lowerToken.length()) <= 1 && isWithinOneEdit(w, lowerToken)) {
                    return 380;
                }
            }
        }

        return 0;
    }

    /**
     * Evaluates all query terms against a weighted set of fields.
     * Every query term must match at least one field (AND semantics across terms).
     */
    public static int scoreMultiField(@NonNull List<WeightedField> fields, @NonNull List<String> terms) {
        if (terms.isEmpty()) {
            return 100;
        }
        int total = 0;
        for (String term : terms) {
            int bestForTerm = 0;
            for (WeightedField wf : fields) {
                int raw = scoreSingleToken(wf.value, term);
                if (raw > 0) {
                    int weighted = (int) Math.round(raw * wf.weight);
                    if (weighted > bestForTerm) {
                        bestForTerm = weighted;
                    }
                }
            }
            if (bestForTerm <= 0) {
                return 0;
            }
            total += bestForTerm;
        }
        return total / terms.size();
    }

    private static List<String> splitWords(@NonNull String lower) {
        List<String> words = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if (Character.isLetterOrDigit(c)) {
                current.append(c);
            } else if (current.length() > 0) {
                words.add(current.toString());
                current.setLength(0);
            }
        }
        if (current.length() > 0) {
            words.add(current.toString());
        }
        return words;
    }

    private static boolean isSubsequence(@NonNull String text, @NonNull String subseq) {
        int ti = 0;
        int si = 0;
        while (ti < text.length() && si < subseq.length()) {
            if (text.charAt(ti) == subseq.charAt(si)) {
                si++;
            }
            ti++;
        }
        return si == subseq.length();
    }

    private static boolean isWithinOneEdit(@NonNull String a, @NonNull String b) {
        int la = a.length();
        int lb = b.length();
        if (Math.abs(la - lb) > 1) {
            return false;
        }
        int edits = 0;
        int i = 0;
        int j = 0;
        while (i < la && j < lb) {
            if (a.charAt(i) == b.charAt(j)) {
                i++;
                j++;
            } else {
                edits++;
                if (edits > 1) {
                    return false;
                }
                // Check transposition (e.g., "adimn" -> "admin")
                if (la == lb && i + 1 < la && a.charAt(i + 1) == b.charAt(j) && a.charAt(i) == b.charAt(j + 1)) {
                    i += 2;
                    j += 2;
                } else if (la > lb) {
                    i++;
                } else if (lb > la) {
                    j++;
                } else {
                    i++;
                    j++;
                }
            }
        }
        if (i < la || j < lb) {
            edits++;
        }
        return edits <= 1;
    }

    public static final class WeightedField {
        final String value;
        final double weight;

        public WeightedField(@CheckForNull String value, double weight) {
            this.value = value;
            this.weight = weight;
        }
    }
}
