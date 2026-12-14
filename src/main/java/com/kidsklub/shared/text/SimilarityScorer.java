package com.kidsklub.shared.text;

import org.apache.commons.text.similarity.JaroWinklerSimilarity;

/** String similarity for fuzzy duplicate warnings (threshold 0.85 in catalog). */
public final class SimilarityScorer {

    private static final JaroWinklerSimilarity JARO_WINKLER = new JaroWinklerSimilarity();

    private SimilarityScorer() {}

    public static double similarity(String left, String right) {
        if (left == null || right == null) {
            return 0.0;
        }
        if (left.isBlank() || right.isBlank()) {
            return 0.0;
        }
        return JARO_WINKLER.apply(left, right);
    }
}