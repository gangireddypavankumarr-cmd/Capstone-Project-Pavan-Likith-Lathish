package com.farm.seedadviosory.utils;

import com.farm.seedadviosory.data.model.RecommendationResponse;

import java.util.List;

/**
 * Calculates a 1–3 star trust/confidence rating for a recommendation item.
 *
 * Stars reflect how much documented evidence backs the recommendation:
 *
 *  3 stars — HIGH suitability, LLM used, ≥3 match reasons, evidence present
 *  2 stars — MODERATE suitability, or some evidence missing
 *  1 star  — LOW suitability, rule-based fallback, little evidence
 *
 * Also produces a one-line explanation shown below the stars.
 */
public class ConfidenceScoreCalculator {

    public static class Result {
        public final int stars;          // 1, 2, or 3
        public final String label;       // e.g. "High confidence"
        public final String explanation; // one sentence explaining the rating
        public final String source;      // "AI + ICAR" or "ICAR Rules"

        public Result(int stars, String label, String explanation, String source) {
            this.stars = stars;
            this.label = label;
            this.explanation = explanation;
            this.source = source;
        }
    }

    /**
     * Compute the confidence result for a single recommendation item.
     *
     * @param item        the recommendation item
     * @param llmUsed     whether the LLM was used for this recommendation batch
     */
    public static Result compute(RecommendationResponse.RecommendationItem item, boolean llmUsed) {
        if (item == null) return new Result(1, "Low confidence", "No data available.", "ICAR Rules");

        int score = 0;

        // 1. Suitability (0–3 pts)
        if ("HIGH".equalsIgnoreCase(item.getSuitability()))        score += 3;
        else if ("MODERATE".equalsIgnoreCase(item.getSuitability())) score += 2;
        else                                                        score += 0;

        // 2. LLM-generated reason (0–2 pts)
        if (llmUsed && item.getReason() != null && !item.getReason().isBlank()) score += 2;

        // 3. Match reasons count (0–2 pts)
        List<String> reasons = item.getMatchReasons();
        if (reasons != null) {
            if (reasons.size() >= 3) score += 2;
            else if (reasons.size() >= 1) score += 1;
        }

        // 4. ICAR evidence present (0–1 pt)
        if (item.getSourceOrganization() != null || item.getSourceDocument() != null) score += 1;
        if (item.getEvidence() != null && !item.getEvidence().isEmpty()) score += 1;

        // 5. Advantages documented (0–1 pt)
        if (item.getAdvantages() != null && !item.getAdvantages().isEmpty()) score += 1;

        // Map raw score (0–10) to stars
        int stars;
        String label;
        String explanation;
        if (score >= 7) {
            stars = 3;
            label = "High confidence";
            explanation = llmUsed
                    ? "Recommended by AI reasoning over ICAR documented evidence with strong field match."
                    : "Strong match with ICAR documented characteristics for your farm conditions.";
        } else if (score >= 4) {
            stars = 2;
            label = "Moderate confidence";
            explanation = "Partial match with documented characteristics. Some conditions lack specific evidence.";
        } else {
            stars = 1;
            label = "Low confidence";
            explanation = "Limited documented evidence for this variety under your specific conditions.";
        }

        String source = llmUsed ? "AI + ICAR" : "ICAR Rules";
        return new Result(stars, label, explanation, source);
    }

    /** Render stars as a string, e.g. "★★★" or "★★☆" */
    public static String starsString(int stars) {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= 3; i++) {
            sb.append(i <= stars ? "★" : "☆");
        }
        return sb.toString();
    }
}
