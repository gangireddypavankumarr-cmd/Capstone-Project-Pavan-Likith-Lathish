package com.anootations.farmerseedadvisory.service;

import com.anootations.farmerseedadvisory.dto.MaizeRecommendationRequest;
import com.anootations.farmerseedadvisory.dto.RecommendationResponse;
import com.anootations.farmerseedadvisory.dto.RecommendationResponse.RecommendationItem;
import com.anootations.farmerseedadvisory.entity.CottonVariety;
import com.anootations.farmerseedadvisory.entity.MaizeVariety;
import com.anootations.farmerseedadvisory.entity.SoybeanVariety;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * RAG Recommendation Pipeline for Maize seed selection.
 *
 * Pipeline:
 *   1. Metadata Filtering — reduces 302 varieties to ~10-20 candidates
 *   2. Context Building — creates a prompt with candidate details
 *   3. LLM Generation — sends prompt to local LLM
 *   4. Response Parsing — extracts structured JSON from LLM output
 *   5. Fallback Scoring — if LLM unavailable, use deterministic scoring
 *
 * The LLM is instructed to:
 *   - Use ONLY retrieved agricultural knowledge
 *   - NOT invent variety characteristics
 *   - Return structured JSON
 */
@Service
public class RecommendationService {

    private static final Logger log = LoggerFactory.getLogger(RecommendationService.class);
    private static final int RECOMMENDATION_MAX_TOKENS = 512;

    @Value("${recommendation.top-k:5}")
    private int topK;

    private final MetadataFilterService metadataFilterService;
    private final LlmService llmService;
    private final Gson gson = new Gson();

    public RecommendationService(
            MetadataFilterService metadataFilterService,
            LlmService llmService
    ) {
        this.metadataFilterService = metadataFilterService;
        this.llmService = llmService;
    }

    // ----------------------------------------------------------------
    // Main recommendation pipeline
    // ----------------------------------------------------------------

    public RecommendationResponse recommend(MaizeRecommendationRequest request) {

        log.info("Starting recommendation for state={}, season={}, irrigation={}",
                request.getState(), request.getSeason(), request.getIrrigation());

        // STEP 1: Metadata Filtering
        List<MaizeVariety> candidates = metadataFilterService.filter(
                request.getState(),
                request.getSeason(),
                request.getIrrigation(),
                request.getMaximumMaturityDays()
        );

        log.info("Metadata filter: {} → {} candidates", "302 varieties", candidates.size());

        if (candidates.isEmpty()) {
            return buildEmptyResponse(request, 0);
        }

        // Limit candidates for context window (top 10 pre-ranked varieties)
        List<MaizeVariety> topCandidates = candidates.stream()
                .limit(10)
                .collect(Collectors.toList());

        // STEP 2: Check LLM availability
        boolean llmAvailable = llmService.isAvailable();
        log.info("LLM available: {}", llmAvailable);

        if (llmAvailable) {
            // STEP 3: Build separate RAG context (retrieved varieties) and farmer question
            String context = buildMaizeContext(topCandidates);
            String question = buildRecommendationQuestion(
                    "maize",
                    request,
                    topCandidates.size(),
                    "MZ001",
                    "DHM-117",
                    "Matches Kharif season",
                    "Suitable for state",
                    "Explain why each variety fits and highlight climate or disease risks."
            );

            // STEP 4: Call external Colab LLM
            String llmResponse = llmService.generate(question, context, RECOMMENDATION_MAX_TOKENS);

            if (llmResponse != null) {
                // STEP 5: Parse LLM response
                RecommendationResponse response = parseLlmResponse(
                        llmResponse, topCandidates, request, candidates.size()
                );
                if (response != null && response.getRecommendations() != null && !response.getRecommendations().isEmpty()) {
                    response.setLlmAvailable(true);
                    return response;
                }
            }

            log.warn("LLM response parsing failed — falling back to deterministic scoring");
        }

        // STEP 6: Fallback — deterministic scoring when LLM unavailable
        return buildDeterministicResponse(request, topCandidates, candidates.size());
    }

    // ----------------------------------------------------------------
    // RAG context and question builders
    // ----------------------------------------------------------------

    private String buildMaizeContext(List<MaizeVariety> candidates) {
        StringBuilder context = new StringBuilder();
        context.append("ICAR Maize Varieties retrieved from the database based on farmer location and conditions:\n\n");

        for (int i = 0; i < candidates.size(); i++) {
            MaizeVariety v = candidates.get(i);
            context.append("--- Variety ").append(i + 1).append(": ").append(v.getVarietyName()).append(" ---\n");
            context.append("ID: ").append(v.getVarietyId()).append("\n");
            if (v.getCategory() != null) context.append("Category: ").append(v.getCategory()).append("\n");
            if (v.getSeason() != null) context.append("Season: ").append(v.getSeason()).append("\n");
            if (v.getMaturityDaysMin() != null && v.getMaturityDaysMax() != null) {
                context.append("Maturity: ").append(v.getMaturityDaysMin()).append("-").append(v.getMaturityDaysMax()).append(" days\n");
            }
            if (v.getYieldValue() != null) context.append("Yield: ").append(v.getYieldValue()).append("\n");
            if (v.getRecommendedRegions() != null) context.append("Recommended regions: ").append(v.getRecommendedRegions()).append("\n");
            if (v.getIrrigationCondition() != null) context.append("Irrigation: ").append(v.getIrrigationCondition()).append("\n");
            if (v.getDroughtTolerance() != null) context.append("Drought tolerance: ").append(v.getDroughtTolerance()).append("\n");
            if (v.getWaterloggingTolerance() != null) context.append("Waterlogging tolerance: ").append(v.getWaterloggingTolerance()).append("\n");
            if (v.getHeatTolerance() != null) context.append("Heat tolerance: ").append(v.getHeatTolerance()).append("\n");
            if (v.getFallArmyworm() != null) context.append("Fall Armyworm: ").append(v.getFallArmyworm()).append("\n");
            if (v.getStemBorer() != null) context.append("Stem Borer: ").append(v.getStemBorer()).append("\n");
            if (v.getTurcicumLeafBlight() != null) context.append("Turcicum Leaf Blight: ").append(v.getTurcicumLeafBlight()).append("\n");
            if (v.getDownyMildew() != null) context.append("Downy Mildew: ").append(v.getDownyMildew()).append("\n");
            if (v.getSpecialTraits() != null) context.append("Special traits: ").append(v.getSpecialTraits()).append("\n");
            if (v.getSourceOrganization() != null) context.append("Source: ").append(v.getSourceOrganization()).append("\n");
            context.append("\n");
        }

        return context.toString();
    }

    private String buildRecommendationQuestion(
            String cropName,
            MaizeRecommendationRequest request,
            int candidateCount,
            String sampleVarietyId,
            String sampleVarietyName,
            String sampleMatch1,
            String sampleMatch2,
            String cropSpecificGuidance
    ) {
        int selectCount = Math.min(topK, candidateCount);

        StringBuilder question = new StringBuilder();

        question.append("You are an agricultural seed recommendation expert.\n");
        question.append("Evaluate EVERY variety in the supplied retrieved context before ranking.\n\n");

        question.append("=== FARMER REQUIREMENTS ===\n");
        if (request.getState() != null)
            question.append("State: ").append(request.getState()).append("\n");
        if (request.getDistrict() != null)
            question.append("District: ").append(request.getDistrict()).append("\n");
        if (request.getSeason() != null)
            question.append("Season: ").append(request.getSeason()).append("\n");
        if (request.getIrrigation() != null)
            question.append("Irrigation: ").append(request.getIrrigation()).append("\n");
        if (request.getSoilType() != null)
            question.append("Soil: ").append(request.getSoilType()).append("\n");
        if (request.hasSoilFertilityData()) {
            question.append("Soil fertility: ").append(request.soilFertilitySummary()).append("\n");
            if (request.isLowFertilitySoil())
                question.append("Soil fertility status: LOW (favour shorter-duration, "
                        + "stress-robust varieties; long-duration high-yield types need "
                        + "higher nutrient inputs)\n");
            if (request.isExtremeSoilPh())
                question.append("Soil pH is outside 6.0-8.5 (acidic or strongly alkaline) "
                        + "— nutrient availability is reduced; note liming/gypsum correction\n");
        }
        if (request.getSoilDrainage() != null && !request.getSoilDrainage().isBlank()) {
            question.append("Soil drainage: ").append(request.getSoilDrainage()).append("\n");
            String d = request.getSoilDrainage().toLowerCase();
            if (d.contains("slow") || d.contains("very slow")) {
                question.append("Drainage implication: field stays wet for 5+ days after rain — "
                        + "favour varieties with waterlogging tolerance; avoid susceptible types.\n");
            } else if (d.contains("quick")) {
                question.append("Drainage implication: field dries rapidly — rainfed varieties "
                        + "or drought-tolerant types are safer during dry spells.\n");
            }
        }
        if (request.getMaximumMaturityDays() > 0)
            question.append("Maximum maturity: ")
                    .append(request.getMaximumMaturityDays()).append(" days\n");
        if (request.getClimateRisks() != null && !request.getClimateRisks().isEmpty())
            question.append("Climate risks: ")
                    .append(String.join(", ", request.getClimateRisks())).append("\n");
        if (request.getPriority() != null)
            question.append("Priority: ").append(request.getPriority()).append("\n");
        if (request.getFarmerDescription() != null &&
                !request.getFarmerDescription().isBlank())
            question.append("Farmer notes: ")
                    .append(request.getFarmerDescription()).append("\n");
        if (request.getDiseaseHistory() != null && !request.getDiseaseHistory().isEmpty())
            question.append("Disease history (observed in this field before): ")
                    .append(String.join(", ", request.getDiseaseHistory())).append("\n")
                    .append("  → Strongly prefer varieties with documented resistance or "
                            + "tolerance to these diseases when available.\n");
        if (request.getFarmerNotes() != null && !request.getFarmerNotes().isBlank())
            question.append("Farmer field notes (past experiences / precautions): ")
                    .append(request.getFarmerNotes()).append("\n")
                    .append("  → Use these notes to understand the field context and history; "
                            + "reference specific concerns the farmer mentioned in your reasoning.\n");

        question.append("\n=== TASK ===\n");
        question.append("1. Examine every candidate in the retrieved context individually.\n");
        question.append("2. Select exactly ").append(selectCount)
                .append(" best candidates, or fewer only if fewer valid candidates exist.\n");
        question.append("3. Use only the exact variety IDs and names in the context.\n");
        question.append("4. Rank selected candidates from best to least suitable.\n");
        question.append("5. Explain how documented characteristics match the farmer's requirements.\n");
        question.append("5a. If soil fertility (N/P/K) or pH data is provided, weigh it in the "
                + "ranking: low fertility favours short-duration, stress-tolerant varieties; "
                + "extreme pH reduces nutrient uptake for nutrient-demanding types.\n");
        question.append("6. Mention advantages only when supported by the context.\n");
        question.append("7. Identify limitations or missing information honestly.\n");
        question.append("8. Never invent yield, maturity, drought tolerance, disease resistance, "
                + "irrigation suitability, or official recommendations.\n");
        question.append("9. If a characteristic is absent, write 'Not documented'.\n");
        question.append("10. Do not copy example IDs, example names, or placeholder text.\n\n");

        question.append("=== OUTPUT FORMAT ===\n");
        question.append("Return ONLY valid JSON. No Markdown or text outside JSON.\n");
        question.append("The root object must contain:\n");
        question.append("- recommendations: array of ranked recommendation objects.\n");
        question.append("- summary: concise comparison and final recommendation.\n");
        question.append("- warnings: array of general cautions.\n\n");

        question.append("Every recommendation object must contain these keys:\n");
        question.append("varietyId, varietyName, score, suitability, reason, "
                + "matchReasons, warnings.\n\n");

        question.append("Field requirements:\n");
        question.append("- varietyId and varietyName: copy exactly from context.\n");
        question.append("- score: numeric value between 0 and 1; use a cautious relative ranking.\n");
        question.append("- suitability: HIGH, MODERATE, or LOW.\n");
        question.append("- reason: explain the farmer-specific match using documented facts.\n");
        question.append("- matchReasons: array of evidence-based matching factors.\n");
        question.append("- warnings: array of documented limitations or missing information.\n\n");

        question.append("IMPORTANT: Do not return just one recommendation when multiple "
                + "valid candidates are supplied. Return the requested number of ranked "
                + "recommendations. Do not use generic placeholder reasons.");

        return question.toString();
    }

    // ----------------------------------------------------------------
    // Parse LLM response
    // ----------------------------------------------------------------

    private RecommendationResponse parseLlmResponse(
            String llmResponse,
            List<MaizeVariety> candidates,
            MaizeRecommendationRequest request,
            int totalCandidates
    ) {
        try {
            JsonObject root = parseJsonObjectWithRecovery(llmResponse);
            if (root == null) {
                log.warn("Could not extract JSON from LLM response");
                return null;
            }

            RecommendationResponse response = new RecommendationResponse();
            List<RecommendationItem> items = new ArrayList<>();

            if (root.has("recommendations")) {
                JsonArray recs = root.getAsJsonArray("recommendations");

                for (int i = 0; i < recs.size(); i++) {
                    JsonObject rec = recs.get(i).getAsJsonObject();
                    RecommendationItem item = new RecommendationItem();

                    String varietyId = safeGetString(rec, "varietyId");
                    item.setVarietyId(varietyId);
                    item.setVarietyName(safeGetString(rec, "varietyName"));
                    item.setScore(safeGetDouble(rec, "score", 0.8));
                    item.setSuitability(safeGetString(rec, "suitability"));
                    item.setReason(safeGetString(rec, "reason"));

                    // Parse matchReasons array
                    List<String> matchReasons = new ArrayList<>();
                    if (rec.has("matchReasons")) {
                        rec.getAsJsonArray("matchReasons")
                                .forEach(r -> matchReasons.add(r.getAsString()));
                    }
                    item.setMatchReasons(matchReasons);

                    // Parse warnings array
                    List<String> itemWarnings = new ArrayList<>();
                    if (rec.has("warnings")) {
                        rec.getAsJsonArray("warnings")
                                .forEach(w -> itemWarnings.add(w.getAsString()));
                    }
                    item.setWarnings(itemWarnings);

                    // Enrich with database fields (LLM only provides explanation; DB has the facts)
                    enrichFromDatabase(item, varietyId, candidates);

                    items.add(item);
                }
            }

            response.setRecommendations(items);

            if (root.has("summary")) {
                response.setSummary(root.get("summary").getAsString());
            }

            // Parse global warnings
            List<String> globalWarnings = new ArrayList<>();
            if (root.has("warnings")) {
                root.getAsJsonArray("warnings").forEach(w -> globalWarnings.add(w.getAsString()));
            }
            // Always add the standard disclaimer
            globalWarnings.add("Recommendations are based on documented agricultural research. Consult your local agricultural extension officer before finalizing seed selection.");
            response.setWarnings(globalWarnings);

            response.setCandidatesFound(totalCandidates);
            response.setModelUsed(llmService.getActiveModel());
            response.setGeneratedAt(LocalDateTime.now());

            return response;

        } catch (Exception e) {
            log.error("Failed to parse LLM JSON response: {}", e.getMessage());
            return null;
        }
    }

    // ----------------------------------------------------------------
    // Enrich item with full database fields
    // ----------------------------------------------------------------

    private void enrichFromDatabase(
            RecommendationItem item,
            String varietyId,
            List<MaizeVariety> candidates
    ) {
        candidates.stream()
                .filter(v -> v.getVarietyId() != null && v.getVarietyId().equals(varietyId))
                .findFirst()
                .ifPresent(v -> {
                    item.setCategory(v.getCategory());
                    item.setSeason(v.getSeason());
                    if (v.getMaturityDaysMin() != null && v.getMaturityDaysMax() != null) {
                        item.setMaturityDays(v.getMaturityDaysMin() + "–" + v.getMaturityDaysMax() + " days");
                    } else if (v.getMaturityDaysMax() != null) {
                        item.setMaturityDays("Up to " + v.getMaturityDaysMax() + " days");
                    }
                    item.setYieldRange(v.getYieldValue());
                    item.setIrrigationCondition(v.getIrrigationCondition());
                    item.setRecommendedRegions(v.getRecommendedRegions());
                    item.setDroughtTolerance(v.getDroughtTolerance());
                    item.setFallArmyworm(v.getFallArmyworm());
                    item.setStemBorer(v.getStemBorer());
                    item.setTurcicumLeafBlight(v.getTurcicumLeafBlight());
                    item.setDownyMildew(v.getDownyMildew());
                    item.setGrainType(v.getGrainType());
                    item.setSpecialTraits(v.getSpecialTraits());
                    item.setSourceOrganization(v.getSourceOrganization());
                    item.setSourceDocument(v.getSourceDocument());

                    if (item.getAdvantages() == null || item.getAdvantages().isEmpty()) {
                        List<String> advantages = new ArrayList<>();
                        if (v.getSpecialTraits() != null && !v.getSpecialTraits().isBlank()) {
                            advantages.add("✓ " + v.getSpecialTraits());
                        }
                        if (v.getYieldValue() != null) {
                            advantages.add("✓ Potential Yield: " + v.getYieldValue());
                        }
                        if (v.getMaturityDaysMax() != null) {
                            advantages.add("✓ Maturity cycle: " + v.getMaturityDaysMin() + "–" + v.getMaturityDaysMax() + " days");
                        }
                        item.setAdvantages(advantages);
                    }

                    if (item.getTradeOffs() == null || item.getTradeOffs().isEmpty()) {
                        item.setTradeOffs(List.of(
                                "⚠ Yield potential depends on actual field conditions and crop management.",
                                "⚠ Verify local seed availability before purchase."
                        ));
                    }
                });
    }

    // ----------------------------------------------------------------
    // Fallback: deterministic scoring when LLM is unavailable
    // ----------------------------------------------------------------

    private RecommendationResponse buildDeterministicResponse(
            MaizeRecommendationRequest request,
            List<MaizeVariety> candidates,
            int totalCandidates
    ) {
        log.info("Building deterministic recommendation (LLM unavailable) for {} candidates", candidates.size());

        List<ScoredVariety> scored = candidates.stream()
                .map(v -> new ScoredVariety(v, score(v, request)))
                .sorted((a, b) -> Double.compare(b.score, a.score))
                .limit(topK)
                .collect(Collectors.toList());

        List<RecommendationItem> items = scored.stream()
                .map(sv -> buildItemFromVariety(sv.variety, sv.score, request))
                .collect(Collectors.toList());

        RecommendationResponse response = new RecommendationResponse();
        response.setRecommendations(items);
        response.setSummary(buildFallbackSummary(request, items.size(), totalCandidates));
        response.setWarnings(List.of(
                "Recommendations generated using metadata matching (AI ranking engine not available).",
                "Consult your local agricultural extension officer before finalizing seed selection."
        ));
        response.setCandidatesFound(totalCandidates);
        response.setModelUsed("metadata-scoring");
        response.setGeneratedAt(LocalDateTime.now());
        response.setLlmAvailable(false);
        return response;
    }

    private double score(MaizeVariety v, MaizeRecommendationRequest request) {
        double score = 0;

        // Region match (0–3 points)
        if (v.getRecommendedRegions() != null && request.getState() != null) {
            if (v.getRecommendedRegions().toLowerCase().contains(request.getState().toLowerCase())) score += 3;
            else if (v.getRecommendedRegions().toLowerCase().contains("all india")) score += 2;
        }

        // Season match (0–2 points)
        if (v.getSeason() != null && request.getSeason() != null) {
            if (v.getSeason().toLowerCase().contains(request.getSeason().toLowerCase())) score += 2;
        }

        // Climate risks (0–1 point each)
        if (request.getClimateRisks() != null) {
            for (String risk : request.getClimateRisks()) {
                String r = risk.toLowerCase();
                if (r.contains("drought") && "good".equalsIgnoreCase(v.getDroughtTolerance())) score += 1;
                if (r.contains("waterlog") && v.getWaterloggingTolerance() != null) score += 0.5;
                if (r.contains("heat") && v.getHeatTolerance() != null) score += 0.5;
                if (r.contains("fall armyworm") && v.getFallArmyworm() != null && v.getFallArmyworm().toLowerCase().contains("resistant")) score += 1;
                if (r.contains("stem borer") && v.getStemBorer() != null && v.getStemBorer().toLowerCase().contains("resistant")) score += 0.5;
            }
        }

        // Soil drainage bonus/penalty
        if (request.getSoilDrainage() != null) {
            String drainStr = request.getSoilDrainage().toLowerCase();
            boolean slowDrain = drainStr.contains("slow") || drainStr.contains("very slow");
            if (slowDrain && v.getWaterloggingTolerance() != null
                    && v.getWaterloggingTolerance().toLowerCase().contains("good")) {
                score += 1.5;  // well-drained varieties heavily penalised; tolerant ones rewarded
            } else if (slowDrain && v.getWaterloggingTolerance() == null) {
                score -= 0.5;  // unknown tolerance — slight caution
            }
        }

        // Disease history bonus — prefer resistant varieties for diseases seen before
        if (request.getDiseaseHistory() != null && !request.getDiseaseHistory().isEmpty()) {
            for (String disease : request.getDiseaseHistory()) {
                String dl = disease.toLowerCase();
                if (dl.contains("fall armyworm") && v.getFallArmyworm() != null
                        && v.getFallArmyworm().toLowerCase().contains("resist")) score += 1.0;
                if ((dl.contains("turcicum") || dl.contains("leaf blight"))
                        && v.getTurcicumLeafBlight() != null
                        && v.getTurcicumLeafBlight().toLowerCase().contains("resist")) score += 1.0;
                if (dl.contains("downy mildew") && v.getDownyMildew() != null
                        && v.getDownyMildew().toLowerCase().contains("resist")) score += 1.0;
                if (dl.contains("stem borer") && v.getStemBorer() != null
                        && v.getStemBorer().toLowerCase().contains("resist")) score += 0.5;
                if (dl.contains("charcoal rot") && v.getCharcoalRot() != null
                        && v.getCharcoalRot().toLowerCase().contains("resist")) score += 0.5;
            }
        }

        // Yield data available (0.5 points)
        if (v.getYieldValue() != null) score += 0.5;

        // Source documented (0.5 points)
        if (v.getSourceOrganization() != null) score += 0.5;

        // Soil fertility awareness (0 to ±1.5 points)
        score += soilFertilityScore(
                v.getMaturityDaysMax() != null ? v.getMaturityDaysMax() : null,
                v.getDroughtTolerance(),
                request
        );

        return score;
    }

    /**
     * Deterministic soil-fertility adjustment, used when the LLM is offline.
     *
     * Agronomic logic (documented in ICAR soil health guidance):
     *  - Low N or P  → short-duration varieties are safer (+1.0 if
     *    maturityMax ≤ 100), long-duration types are penalised (-0.75
     *    if maturityMax ≥ 130) because they need sustained nutrition.
     *  - Extreme pH (below 6.0 or above 8.5) → nutrient-demanding
     *    long-duration types penalised further (-0.5), and a small
     *    bonus (+0.5) is given to drought-tolerant types, which cope
     *    better with constrained nutrient/water uptake.
     *  - Fertile soils (N ≥ 280 and P ≥ 28): long-duration high-yield
     *    types are safe — small bonus (+0.5) when maturityMax ≥ 120.
     */
    private double soilFertilityScore(Integer maturityMax, String droughtTolerance,
                                       MaizeRecommendationRequest request) {
        if (!request.hasSoilFertilityData() || maturityMax == null) return 0;
        double adj = 0;

        if (request.isLowFertilitySoil()) {
            if (maturityMax <= 100) adj += 1.0;
            if (maturityMax >= 130) adj -= 0.75;
        } else if (!request.isExtremeSoilPh() && maturityMax >= 120) {
            adj += 0.5; // fertile soil: full-duration types can express yield
        }

        if (request.isExtremeSoilPh()) {
            if (maturityMax >= 130) adj -= 0.5;
            if ("good".equalsIgnoreCase(droughtTolerance)) adj += 0.5;
        }

        return adj;
    }

    private RecommendationItem buildItemFromVariety(
            MaizeVariety v,
            double rawScore,
            MaizeRecommendationRequest request
    ) {
        RecommendationItem item = new RecommendationItem();
        item.setVarietyId(v.getVarietyId());
        item.setVarietyName(v.getVarietyName());
        item.setCategory(v.getCategory());
        item.setSeason(v.getSeason());
        if (v.getMaturityDaysMin() != null && v.getMaturityDaysMax() != null) {
            item.setMaturityDays(v.getMaturityDaysMin() + "–" + v.getMaturityDaysMax() + " days");
        }
        item.setYieldRange(v.getYieldValue());
        item.setIrrigationCondition(v.getIrrigationCondition());
        item.setRecommendedRegions(v.getRecommendedRegions());
        item.setDroughtTolerance(v.getDroughtTolerance());
        item.setFallArmyworm(v.getFallArmyworm());
        item.setStemBorer(v.getStemBorer());
        item.setTurcicumLeafBlight(v.getTurcicumLeafBlight());
        item.setDownyMildew(v.getDownyMildew());
        item.setGrainType(v.getGrainType());
        item.setSpecialTraits(v.getSpecialTraits());
        item.setSourceOrganization(v.getSourceOrganization());
        item.setSourceDocument(v.getSourceDocument());

        // Normalize score to 0–1
        double normalizedScore = Math.min(1.0, rawScore / 8.0);
        item.setScore(Math.round(normalizedScore * 100.0) / 100.0);
        item.setSuitability(normalizedScore >= 0.6 ? "HIGH" : normalizedScore >= 0.35 ? "MODERATE" : "LOW");

        // Build match reasons
        List<String> matchReasons = new ArrayList<>();
        if (v.getRecommendedRegions() != null && request.getState() != null &&
                v.getRecommendedRegions().toLowerCase().contains(request.getState().toLowerCase())) {
            matchReasons.add("✓ Recommended for " + request.getState());
        }
        if (v.getSeason() != null && request.getSeason() != null &&
                v.getSeason().toLowerCase().contains(request.getSeason().toLowerCase())) {
            matchReasons.add("✓ Suitable for " + request.getSeason() + " season");
        }
        if (v.getIrrigationCondition() != null) {
            matchReasons.add("✓ " + v.getIrrigationCondition() + " conditions supported");
        }
        if ("Good".equalsIgnoreCase(v.getDroughtTolerance())) {
            matchReasons.add("✓ Good drought tolerance documented");
        }
        if (v.getSourceOrganization() != null) {
            matchReasons.add("✓ Documented by " + v.getSourceOrganization());
        }
        item.setMatchReasons(matchReasons);
        item.setReason("Selected based on regional suitability and documented characteristics from " +
                       (v.getSourceOrganization() != null ? v.getSourceOrganization() : "agricultural research data") + ".");

        List<String> advantages = new ArrayList<>();
        if (v.getSpecialTraits() != null && !v.getSpecialTraits().isBlank()) {
            advantages.add("✓ " + v.getSpecialTraits());
        }
        if (v.getYieldValue() != null) {
            advantages.add("✓ Potential Yield: " + v.getYieldValue());
        }
        if (v.getMaturityDaysMax() != null) {
            advantages.add("✓ Maturity cycle: " + v.getMaturityDaysMin() + "–" + v.getMaturityDaysMax() + " days");
        }
        item.setAdvantages(advantages);

        item.setTradeOffs(List.of(
                "⚠ Yield potential depends on actual field conditions and crop management.",
                "⚠ Verify local seed availability before purchase."
        ));

        item.setWarnings(List.of(
                "Yield potential depends on actual field conditions and crop management.",
                "Verify local seed availability before purchase."
        ));

        return item;
    }

    // ----------------------------------------------------------------
    // Helpers
    // ----------------------------------------------------------------

    private JsonObject parseJsonObjectWithRecovery(String llmResponse) {
        String json = extractJson(llmResponse);
        if (json != null) {
            try {
                return JsonParser.parseString(json).getAsJsonObject();
            } catch (Exception ignored) {
                // Fall through to truncated recommendation recovery
            }
        }
        return recoverTruncatedRecommendationJson(llmResponse);
    }

    private String extractJson(String llmResponse) {
        if (llmResponse == null) return null;

        String cleaned = stripCodeFences(llmResponse);
        int firstBrace = cleaned.indexOf("{");
        int lastBrace = cleaned.lastIndexOf("}");
        if (firstBrace >= 0 && lastBrace > firstBrace) {
            return cleaned.substring(firstBrace, lastBrace + 1).trim();
        }
        return null;
    }

    private String stripCodeFences(String raw) {
        String trimmed = raw.trim();
        if (trimmed.contains("```json")) {
            int start = trimmed.indexOf("```json") + 7;
            int end = trimmed.lastIndexOf("```");
            if (end > start) {
                return trimmed.substring(start, end).trim();
            }
            return trimmed.substring(start).trim();
        }
        if (trimmed.contains("```")) {
            int start = trimmed.indexOf("```") + 3;
            int end = trimmed.lastIndexOf("```");
            if (end > start) {
                return trimmed.substring(start, end).trim();
            }
            return trimmed.substring(start).trim();
        }
        return trimmed;
    }

    /**
     * Recovers completed recommendation objects when a token limit truncates the JSON array
     * mid-item (e.g. EOFException at $.recommendations[4]).
     */
    private JsonObject recoverTruncatedRecommendationJson(String llmResponse) {
        if (llmResponse == null) return null;

        String cleaned = stripCodeFences(llmResponse);
        int recsKeyIdx = cleaned.indexOf("\"recommendations\"");
        if (recsKeyIdx < 0) return null;

        int arrayStart = cleaned.indexOf('[', recsKeyIdx);
        if (arrayStart < 0) return null;

        JsonArray recovered = new JsonArray();
        boolean inString = false;
        boolean escape = false;
        int depth = 0;
        int objStart = -1;

        for (int i = arrayStart + 1; i < cleaned.length(); i++) {
            char c = cleaned.charAt(i);
            if (inString) {
                if (escape) {
                    escape = false;
                } else if (c == '\\') {
                    escape = true;
                } else if (c == '"') {
                    inString = false;
                }
                continue;
            }

            if (c == '"') {
                inString = true;
            } else if (c == '{') {
                if (depth == 0) {
                    objStart = i;
                }
                depth++;
            } else if (c == '}') {
                if (depth > 0) {
                    depth--;
                    if (depth == 0 && objStart >= 0) {
                        String objStr = cleaned.substring(objStart, i + 1);
                        try {
                            recovered.add(JsonParser.parseString(objStr).getAsJsonObject());
                        } catch (Exception ignored) {
                        }
                        objStart = -1;
                    }
                }
            } else if (c == ']' && depth == 0) {
                break;
            }
        }

        if (recovered.isEmpty()) {
            return null;
        }

        log.warn("Recovered {} complete recommendations from truncated LLM JSON output.", recovered.size());
        JsonObject root = new JsonObject();
        root.add("recommendations", recovered);
        root.addProperty("summary", "Top matching varieties selected from verified ICAR agricultural records.");
        root.add("warnings", new JsonArray());
        return root;
    }

    private String safeGetString(JsonObject obj, String key) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) return null;
        return obj.get(key).getAsString();
    }

    private double safeGetDouble(JsonObject obj, String key, double defaultValue) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) return defaultValue;
        try {
            return obj.get(key).getAsDouble();
        } catch (Exception e) {
            return defaultValue;
        }
    }

    private RecommendationResponse buildEmptyResponse(MaizeRecommendationRequest request, int candidates) {
        RecommendationResponse response = new RecommendationResponse();
        response.setRecommendations(new ArrayList<>());
        response.setSummary("No maize varieties matched the specified conditions.");
        response.setWarnings(List.of(
                "No varieties found for the specified state, season, and conditions.",
                "Try relaxing the maturity constraint or season filter.",
                "Consult your local agricultural extension office for specific recommendations."
        ));
        response.setCandidatesFound(0);
        response.setGeneratedAt(LocalDateTime.now());
        response.setLlmAvailable(false);
        return response;
    }

    private String buildFallbackSummary(MaizeRecommendationRequest request, int recommended, int total) {
        StringBuilder sb = new StringBuilder();
        sb.append(recommended).append(" maize ");
        sb.append(recommended == 1 ? "variety was" : "varieties were");
        sb.append(" identified from ").append(total).append(" candidates");
        if (request.getState() != null) sb.append(" for ").append(request.getState());
        if (request.getSeason() != null) sb.append(", ").append(request.getSeason()).append(" season");
        sb.append(". Selection is based on metadata matching against ICAR agricultural research data.");
        return sb.toString();
    }

    private static class ScoredVariety {
        final MaizeVariety variety;
        final double score;
        ScoredVariety(MaizeVariety variety, double score) {
            this.variety = variety;
            this.score = score;
        }
    }

    // ================================================================
    // SOYBEAN RECOMMENDATION PIPELINE
    // ================================================================

    public RecommendationResponse recommendSoybean(MaizeRecommendationRequest request) {

        log.info("Starting soybean recommendation for state={}, season={}, irrigation={}",
                request.getState(), request.getSeason(), request.getIrrigation());

        // STEP 1: Metadata Filtering
        List<SoybeanVariety> candidates = metadataFilterService.filterSoybean(
                request.getState(),
                request.getSeason(),
                request.getIrrigation(),
                request.getMaximumMaturityDays()
        );

        log.info("Soybean metadata filter: 184 varieties → {} candidates", candidates.size());

        if (candidates.isEmpty()) {
            return buildEmptySoybeanResponse(request, 0);
        }

        // STEP 1.5: Multidimensional Agronomic Searching & Ranking
        List<SoybeanVariety> rankedCandidates = metadataFilterService.searchAndRankSoybean(request, candidates);

        // Limit top candidates for context window (guarantees top 10 ranked varieties sent to LLM)
        List<SoybeanVariety> topCandidates = rankedCandidates.stream()
                .limit(10)
                .collect(Collectors.toList());

        // STEP 2: Check LLM availability
        boolean llmAvailable = llmService.isAvailable();
        log.info("LLM available: {}", llmAvailable);

        if (llmAvailable) {
            // STEP 3: Build separate RAG context (retrieved varieties) and farmer question
            String context = buildSoybeanContext(topCandidates);
            String question = buildRecommendationQuestion(
                    "soybean",
                    request,
                    topCandidates.size(),
                    "SOY_VER_001",
                    "JS 335",
                    "Matches Kharif season",
                    "Suitable for Central Zone",
                    "Explain why each variety fits and highlight climate or disease risks."
            );

            // STEP 4: Call external Colab LLM
            String llmResponse = llmService.generate(question, context, RECOMMENDATION_MAX_TOKENS);

            if (llmResponse != null) {
                // STEP 5: Parse LLM response
                RecommendationResponse response = parseSoybeanLlmResponse(
                        llmResponse, topCandidates, request, candidates.size()
                );
                if (response != null && response.getRecommendations() != null && !response.getRecommendations().isEmpty()) {
                    response.setLlmAvailable(true);
                    return response;
                }
            }

            log.warn("LLM response parsing failed for soybean — falling back to deterministic scoring");
        }

        // STEP 6: Fallback — deterministic scoring when LLM unavailable
        return buildDeterministicSoybeanResponse(request, topCandidates, candidates.size());
    }

    private String buildSoybeanContext(List<SoybeanVariety> candidates) {
        StringBuilder context = new StringBuilder();
        context.append("ICAR/ICAR-IISR Soybean Varieties retrieved from the database based on farmer location and conditions:\n\n");

        for (int i = 0; i < candidates.size(); i++) {
            SoybeanVariety v = candidates.get(i);
            context.append("--- Variety ").append(i + 1).append(": ").append(v.getVarietyName()).append(" ---\n");
            context.append("ID: ").append(v.getVarietyId()).append("\n");
            if (v.getCategory() != null) context.append("Category: ").append(v.getCategory()).append("\n");
            if (v.getSeason() != null) context.append("Season: ").append(v.getSeason()).append("\n");
            if (v.getMaturityDaysMin() != null && v.getMaturityDaysMax() != null) {
                context.append("Maturity: ").append(v.getMaturityDaysMin()).append("-").append(v.getMaturityDaysMax()).append(" days\n");
            }
            if (v.getYieldValue() != null) context.append("Yield: ").append(v.getYieldValue()).append("\n");
            if (v.getRecommendedRegions() != null) context.append("Recommended regions: ").append(v.getRecommendedRegions()).append("\n");
            if (v.getAgroClimaticZone() != null) context.append("Agro-climatic zone: ").append(v.getAgroClimaticZone()).append("\n");
            if (v.getIrrigationCondition() != null) context.append("Irrigation: ").append(v.getIrrigationCondition()).append("\n");
            if (v.getDroughtTolerance() != null) context.append("Drought tolerance: ").append(v.getDroughtTolerance()).append("\n");
            if (v.getWaterloggingTolerance() != null) context.append("Waterlogging tolerance: ").append(v.getWaterloggingTolerance()).append("\n");
            if (v.getLodgingResistance() != null) context.append("Lodging resistance: ").append(v.getLodgingResistance()).append("\n");
            if (v.getCharcoalRot() != null) context.append("Charcoal rot: ").append(v.getCharcoalRot()).append("\n");
            if (v.getStemBorer() != null) context.append("Stem borer / fly: ").append(v.getStemBorer()).append("\n");
            if (v.getSpecialTraits() != null) context.append("Special traits: ").append(v.getSpecialTraits()).append("\n");
            if (v.getSourceOrganization() != null) context.append("Source: ").append(v.getSourceOrganization()).append("\n");
            context.append("\n");
        }

        return context.toString();
    }

    private RecommendationResponse parseSoybeanLlmResponse(
            String llmResponse,
            List<SoybeanVariety> candidates,
            MaizeRecommendationRequest request,
            int totalCandidates
    ) {
        try {
            JsonObject root = parseJsonObjectWithRecovery(llmResponse);
            if (root == null) {
                log.warn("Could not extract JSON from soybean LLM response");
                return null;
            }

            RecommendationResponse response = new RecommendationResponse();
            List<RecommendationItem> items = new ArrayList<>();

            if (root.has("recommendations")) {
                JsonArray recs = root.getAsJsonArray("recommendations");

                for (int i = 0; i < recs.size(); i++) {
                    JsonObject rec = recs.get(i).getAsJsonObject();
                    RecommendationItem item = new RecommendationItem();

                    String varietyId = safeGetString(rec, "varietyId");
                    item.setVarietyId(varietyId);
                    item.setVarietyName(safeGetString(rec, "varietyName"));
                    item.setScore(safeGetDouble(rec, "score", 0.8));
                    item.setSuitability(safeGetString(rec, "suitability"));
                    item.setReason(safeGetString(rec, "reason"));

                    List<String> matchReasons = new ArrayList<>();
                    if (rec.has("matchReasons")) {
                        rec.getAsJsonArray("matchReasons")
                                .forEach(r -> matchReasons.add(r.getAsString()));
                    }
                    item.setMatchReasons(matchReasons);

                    List<String> itemWarnings = new ArrayList<>();
                    if (rec.has("warnings")) {
                        rec.getAsJsonArray("warnings")
                                .forEach(w -> itemWarnings.add(w.getAsString()));
                    }
                    item.setWarnings(itemWarnings);

                    enrichSoybeanFromDatabase(item, varietyId, candidates);
                    items.add(item);
                }
            }

            response.setRecommendations(items);

            if (root.has("summary")) {
                response.setSummary(root.get("summary").getAsString());
            }

            List<String> globalWarnings = new ArrayList<>();
            if (root.has("warnings")) {
                root.getAsJsonArray("warnings").forEach(w -> globalWarnings.add(w.getAsString()));
            }
            globalWarnings.add("Recommendations are based on documented ICAR/ICAR-IISR agricultural research. Consult your local agricultural extension officer before finalizing seed selection.");
            response.setWarnings(globalWarnings);

            response.setCandidatesFound(totalCandidates);
            response.setModelUsed(llmService.getActiveModel());
            response.setGeneratedAt(LocalDateTime.now());

            return response;

        } catch (Exception e) {
            log.error("Failed to parse soybean LLM JSON response: {}", e.getMessage());
            return null;
        }
    }

    private void enrichSoybeanFromDatabase(
            RecommendationItem item,
            String varietyId,
            List<SoybeanVariety> candidates
    ) {
        candidates.stream()
                .filter(v -> v.getVarietyId() != null && v.getVarietyId().equals(varietyId))
                .findFirst()
                .ifPresent(v -> {
                    item.setCategory(v.getCategory());
                    item.setSeason(v.getSeason());
                    if (v.getMaturityDaysMin() != null && v.getMaturityDaysMax() != null) {
                        item.setMaturityDays(v.getMaturityDaysMin() + "–" + v.getMaturityDaysMax() + " days");
                    } else if (v.getMaturityDaysMax() != null) {
                        item.setMaturityDays("Up to " + v.getMaturityDaysMax() + " days");
                    }
                    item.setYieldRange(v.getYieldValue());
                    item.setIrrigationCondition(v.getIrrigationCondition());
                    item.setRecommendedRegions(v.getRecommendedRegions());
                    item.setDroughtTolerance(v.getDroughtTolerance());
                    item.setFallArmyworm(v.getFallArmyworm());
                    item.setStemBorer(v.getStemBorer());
                    item.setTurcicumLeafBlight(v.getTurcicumLeafBlight());
                    item.setDownyMildew(v.getDownyMildew());
                    item.setGrainType(v.getGrainType());
                    item.setSpecialTraits(v.getSpecialTraits());
                    item.setSourceOrganization(v.getSourceOrganization());
                    item.setSourceDocument(v.getSourceDocument());

                    if (item.getAdvantages() == null || item.getAdvantages().isEmpty()) {
                        List<String> advantages = new ArrayList<>();
                        if (v.getSpecialTraits() != null && !v.getSpecialTraits().isBlank()) {
                            advantages.add("✓ " + v.getSpecialTraits());
                        }
                        if (v.getYieldValue() != null) {
                            advantages.add("✓ Potential Yield: " + v.getYieldValue());
                        }
                        if (v.getMaturityDaysMax() != null) {
                            advantages.add("✓ Maturity cycle: " + v.getMaturityDaysMin() + "–" + v.getMaturityDaysMax() + " days");
                        }
                        item.setAdvantages(advantages);
                    }

                    if (item.getTradeOffs() == null || item.getTradeOffs().isEmpty()) {
                        item.setTradeOffs(List.of(
                                "⚠ Yield potential depends on actual field conditions and crop management.",
                                "⚠ Verify local seed availability before purchase."
                        ));
                    }
                });
    }

    private RecommendationResponse buildDeterministicSoybeanResponse(
            MaizeRecommendationRequest request,
            List<SoybeanVariety> candidates,
            int totalCandidates
    ) {
        log.info("Building deterministic soybean recommendation (LLM unavailable) for {} candidates", candidates.size());

        List<ScoredSoybeanVariety> scored = candidates.stream()
                .map(v -> new ScoredSoybeanVariety(v, scoreSoybean(v, request)))
                .sorted((a, b) -> Double.compare(b.score, a.score))
                .limit(topK)
                .collect(Collectors.toList());

        List<RecommendationItem> items = scored.stream()
                .map(sv -> buildItemFromSoybeanVariety(sv.variety, sv.score, request))
                .collect(Collectors.toList());

        RecommendationResponse response = new RecommendationResponse();
        response.setRecommendations(items);
        response.setSummary(buildFallbackSoybeanSummary(request, items.size(), totalCandidates));
        response.setWarnings(List.of(
                "Soybean recommendations generated using metadata matching (AI ranking engine not available).",
                "Consult your local Krishi Vigyan Kendra (KVK) or agricultural extension officer before finalizing seed purchase."
        ));
        response.setCandidatesFound(totalCandidates);
        response.setModelUsed("metadata-scoring");
        response.setGeneratedAt(LocalDateTime.now());
        response.setLlmAvailable(false);
        return response;
    }

    private double scoreSoybean(SoybeanVariety v, MaizeRecommendationRequest request) {
        return metadataFilterService.computeSoybeanAgronomicScore(
                v,
                request.getState(),
                request.getDistrict(),
                request.getPriority() != null ? request.getPriority() : "",
                request.getSoilType() != null ? request.getSoilType() : "",
                request.getWaterAvailability() != null ? request.getWaterAvailability() :
                        (request.getIrrigation() != null ? request.getIrrigation() : ""),
                request.getMaximumMaturityDays(),
                request.getClimateRisks(),
                request.getFarmerDescription() != null ? request.getFarmerDescription() : ""
        );
    }

    private RecommendationItem buildItemFromSoybeanVariety(
            SoybeanVariety v,
            double rawScore,
            MaizeRecommendationRequest request
    ) {
        RecommendationItem item = new RecommendationItem();
        item.setVarietyId(v.getVarietyId());
        item.setVarietyName(v.getVarietyName());
        item.setCategory(v.getCategory());
        item.setSeason(v.getSeason());
        if (v.getMaturityDaysMin() != null && v.getMaturityDaysMax() != null) {
            item.setMaturityDays(v.getMaturityDaysMin() + "–" + v.getMaturityDaysMax() + " days");
        }
        item.setYieldRange(v.getYieldValue());
        item.setIrrigationCondition(v.getIrrigationCondition());
        item.setRecommendedRegions(v.getRecommendedRegions());
        item.setDroughtTolerance(v.getDroughtTolerance());
        item.setFallArmyworm(v.getFallArmyworm());
        item.setStemBorer(v.getStemBorer());
        item.setTurcicumLeafBlight(v.getTurcicumLeafBlight());
        item.setDownyMildew(v.getDownyMildew());
        item.setGrainType(v.getGrainType());
        item.setSpecialTraits(v.getSpecialTraits());
        item.setSourceOrganization(v.getSourceOrganization());
        item.setSourceDocument(v.getSourceDocument());

        // Normalize composite agronomic score to 0.65–0.98 scale
        double normalizedScore = Math.min(0.98, Math.max(0.65, rawScore / 45.0));
        item.setScore(Math.round(normalizedScore * 100.0) / 100.0);
        item.setSuitability(normalizedScore >= 0.82 ? "HIGH" : "MODERATE");

        List<String> matchReasons = new ArrayList<>();
        if (request.getState() != null && metadataFilterService.isStateInSoybeanZone(request.getState(), v.getRecommendedRegions(), v.getAgroClimaticZone())) {
            matchReasons.add("✓ High regional adaptability for " + request.getState() + " (" + (v.getAgroClimaticZone() != null ? v.getAgroClimaticZone() : "ICAR Recommended") + ")");
        }
        if (request.getSeason() != null && metadataFilterService.isSoybeanSeasonMatch(v.getSeason(), request.getSeason())) {
            matchReasons.add("✓ Suitable for " + request.getSeason() + " cultivation (" + (v.getSeason() != null ? v.getSeason() : "Adapted") + ")");
        }
        if (v.getYieldNormalizedQHaMax() != null && v.getYieldNormalizedQHaMax() >= 24.0) {
            matchReasons.add("✓ Excellent yield potential up to " + v.getYieldValue());
        }
        if (request.getSoilType() != null && request.getSoilType().toLowerCase().contains("black")) {
            matchReasons.add("✓ Strong root anchorage and adaptability for Black Cotton Soil");
        }
        if (v.getIrrigationCondition() != null) {
            matchReasons.add("✓ " + v.getIrrigationCondition() + " conditions supported");
        }
        if (v.getDroughtTolerance() != null &&
                (v.getDroughtTolerance().toLowerCase().contains("good") || v.getDroughtTolerance().toLowerCase().contains("resistant"))) {
            matchReasons.add("✓ Documented drought resilience during pod formation");
        }
        if (v.getCharcoalRot() != null && v.getCharcoalRot().toLowerCase().contains("resistant")) {
            matchReasons.add("✓ Charcoal rot (Macrophomina) resistance documented");
        }
        if (v.getSpecialTraits() != null && !v.getSpecialTraits().isBlank()) {
            matchReasons.add("✓ " + v.getSpecialTraits());
        }
        if (v.getSourceOrganization() != null) {
            matchReasons.add("✓ Documented by " + v.getSourceOrganization());
        }
        item.setMatchReasons(matchReasons);
        item.setReason("Ranked using multidimensional ICAR-IISR agronomic compatibility for " +
                (request.getState() != null ? request.getState() : "your region") + ".");

        List<String> advantages = new ArrayList<>();
        if (v.getSpecialTraits() != null && !v.getSpecialTraits().isBlank()) {
            advantages.add("✓ " + v.getSpecialTraits());
        }
        if (v.getYieldValue() != null) {
            advantages.add("✓ Potential Yield: " + v.getYieldValue());
        }
        if (v.getMaturityDaysMax() != null) {
            advantages.add("✓ Maturity cycle: " + v.getMaturityDaysMin() + "–" + v.getMaturityDaysMax() + " days");
        }
        item.setAdvantages(advantages);

        item.setWarnings(List.of(
                "Perform germination test (≥70%) before sowing.",
                "Seed treatment with Rhizobium + PSB biofertilizers is recommended for optimal nodulation."
        ));

        return item;
    }

    private RecommendationResponse buildEmptySoybeanResponse(MaizeRecommendationRequest request, int candidates) {
        RecommendationResponse response = new RecommendationResponse();
        response.setRecommendations(new ArrayList<>());
        response.setSummary("No soybean varieties matched the specified conditions.");
        response.setWarnings(List.of(
                "No soybean varieties found for the specified state, season, and conditions.",
                "Try relaxing the maturity constraint or season filter.",
                "Consult your local agricultural extension office or KVK for specific recommendations."
        ));
        response.setCandidatesFound(0);
        response.setGeneratedAt(LocalDateTime.now());
        response.setLlmAvailable(false);
        return response;
    }

    private String buildFallbackSoybeanSummary(MaizeRecommendationRequest request, int recommended, int total) {
        StringBuilder sb = new StringBuilder();
        sb.append(recommended).append(" soybean ");
        sb.append(recommended == 1 ? "variety was" : "varieties were");
        sb.append(" identified from ").append(total).append(" candidates");
        if (request.getState() != null) sb.append(" for ").append(request.getState());
        if (request.getSeason() != null) sb.append(", ").append(request.getSeason()).append(" season");
        sb.append(". Selection is based on metadata matching against ICAR/ICAR-IISR agricultural research data.");
        return sb.toString();
    }

    private static class ScoredSoybeanVariety {
        final SoybeanVariety variety;
        final double score;
        ScoredSoybeanVariety(SoybeanVariety variety, double score) {
            this.variety = variety;
            this.score = score;
        }
    }

    // ================================================================
    // COTTON RECOMMENDATION PIPELINE
    // ================================================================

    public RecommendationResponse recommendCotton(MaizeRecommendationRequest request) {

        log.info("Starting cotton recommendation for state={}, season={}, irrigation={}",
                request.getState(), request.getSeason(), request.getIrrigation());

        // STEP 1: Metadata Filtering
        List<CottonVariety> candidates = metadataFilterService.filterCotton(
                request.getState(),
                request.getSeason(),
                request.getIrrigation(),
                request.getMaximumMaturityDays()
        );

        log.info("Cotton metadata filter: 265 varieties → {} candidates", candidates.size());

        if (candidates.isEmpty()) {
            return buildEmptyCottonResponse(request, 0);
        }

        // Pre-rank candidates using multidimensional agronomic scoring
        List<CottonVariety> rankedCandidates = metadataFilterService.searchAndRankCotton(request, candidates);

        // Limit candidates for context window (top 10 varieties)
        List<CottonVariety> topCandidates = rankedCandidates.stream()
                .limit(10)
                .collect(Collectors.toList());

        // STEP 2: Check LLM availability
        boolean llmAvailable = llmService.isAvailable();
        log.info("LLM available for cotton: {}", llmAvailable);

        if (llmAvailable) {
            // STEP 3: Build separate RAG context (retrieved varieties) and farmer question
            String context = buildCottonContext(topCandidates);
            String question = buildRecommendationQuestion(
                    "cotton",
                    request,
                    topCandidates.size(),
                    "COT_VER_001",
                    "Variety Name",
                    "Matches Kharif season",
                    "Recommended for Southern Zone",
                    "Explain zone, irrigation, soil, staple length/fiber, and bollworm resilience."
            );

            // STEP 4: Call external Colab LLM
            String llmResponse = llmService.generate(question, context, RECOMMENDATION_MAX_TOKENS);

            if (llmResponse != null) {
                // STEP 5: Parse LLM response
                RecommendationResponse response = parseCottonLlmResponse(
                        llmResponse,
                        topCandidates,
                        request,
                        candidates.size()
                );

                if (response != null && response.getRecommendations() != null && !response.getRecommendations().isEmpty()) {
                    response.setLlmAvailable(true);
                    return response;
                }
            }
            log.warn("LLM response parsing failed for cotton — falling back to deterministic scoring");
        }

        // STEP 6: Deterministic Fallback
        return buildDeterministicCottonResponse(request, topCandidates, candidates.size());
    }

    private String buildCottonContext(List<CottonVariety> candidates) {
        StringBuilder context = new StringBuilder();
        context.append("ICAR/ICAR-CICR Cotton Varieties retrieved from the database based on farmer location and conditions:\n\n");

        for (int i = 0; i < candidates.size(); i++) {
            CottonVariety v = candidates.get(i);
            context.append("--- Variety ").append(i + 1).append(": ").append(v.getVarietyName()).append(" ---\n");
            context.append("ID: ").append(v.getVarietyId()).append("\n");
            if (v.getCategory() != null) context.append("Category: ").append(v.getCategory()).append("\n");
            if (v.getSeason() != null) context.append("Season: ").append(v.getSeason()).append("\n");
            if (v.getMaturityDaysMin() != null && v.getMaturityDaysMax() != null) {
                context.append("Maturity: ").append(v.getMaturityDaysMin()).append("-").append(v.getMaturityDaysMax()).append(" days\n");
            }
            if (v.getYieldValue() != null) context.append("Yield: ").append(v.getYieldValue()).append("\n");
            if (v.getRecommendedRegions() != null) context.append("Recommended regions: ").append(v.getRecommendedRegions()).append("\n");
            if (v.getAgroClimaticZone() != null) context.append("Agro-climatic zone: ").append(v.getAgroClimaticZone()).append("\n");
            if (v.getIrrigationCondition() != null) context.append("Irrigation: ").append(v.getIrrigationCondition()).append("\n");
            if (v.getDroughtTolerance() != null) context.append("Drought tolerance: ").append(v.getDroughtTolerance()).append("\n");
            if (v.getWaterloggingTolerance() != null) context.append("Waterlogging tolerance: ").append(v.getWaterloggingTolerance()).append("\n");
            if (v.getLodgingResistance() != null) context.append("Lodging resistance: ").append(v.getLodgingResistance()).append("\n");
            if (v.getPinkStemBorer() != null) context.append("Pink bollworm resistance: ").append(v.getPinkStemBorer()).append("\n");
            if (v.getGrainType() != null) context.append("Staple length / fiber: ").append(v.getGrainType()).append("\n");
            if (v.getSpecialTraits() != null) context.append("Special traits: ").append(v.getSpecialTraits()).append("\n");
            if (v.getSourceOrganization() != null) context.append("Source: ").append(v.getSourceOrganization()).append("\n");
            context.append("\n");
        }

        return context.toString();
    }

    private RecommendationResponse parseCottonLlmResponse(
            String llmResponse,
            List<CottonVariety> candidates,
            MaizeRecommendationRequest request,
            int totalCandidates
    ) {
        try {
            JsonObject root = parseJsonObjectWithRecovery(llmResponse);
            if (root == null) {
                log.warn("Could not extract JSON from cotton LLM response");
                return null;
            }

            RecommendationResponse response = new RecommendationResponse();
            List<RecommendationItem> items = new ArrayList<>();

            if (root.has("recommendations")) {
                JsonArray recs = root.getAsJsonArray("recommendations");

                for (int i = 0; i < recs.size(); i++) {
                    JsonObject rec = recs.get(i).getAsJsonObject();
                    RecommendationItem item = new RecommendationItem();

                    String varietyId = safeGetString(rec, "varietyId");
                    item.setVarietyId(varietyId);
                    item.setVarietyName(safeGetString(rec, "varietyName"));
                    item.setScore(safeGetDouble(rec, "score", 0.85));
                    item.setSuitability(safeGetString(rec, "suitability"));
                    item.setReason(safeGetString(rec, "reason"));

                    List<String> matchReasons = new ArrayList<>();
                    if (rec.has("matchReasons")) {
                        rec.getAsJsonArray("matchReasons")
                                .forEach(r -> matchReasons.add(r.getAsString()));
                    }
                    item.setMatchReasons(matchReasons);

                    List<String> itemWarnings = new ArrayList<>();
                    if (rec.has("warnings")) {
                        rec.getAsJsonArray("warnings")
                                .forEach(w -> itemWarnings.add(w.getAsString()));
                    }
                    item.setWarnings(itemWarnings);

                    enrichCottonFromDatabase(item, varietyId, candidates);
                    items.add(item);
                }
            }

            response.setRecommendations(items);

            if (root.has("summary")) {
                response.setSummary(root.get("summary").getAsString());
            }

            List<String> globalWarnings = new ArrayList<>();
            if (root.has("warnings")) {
                root.getAsJsonArray("warnings").forEach(w -> globalWarnings.add(w.getAsString()));
            }
            globalWarnings.add("Recommendations are based on documented ICAR/ICAR-CICR agricultural research. Consult your local agricultural extension officer or CICR station before finalizing seed selection.");
            response.setWarnings(globalWarnings);

            response.setCandidatesFound(totalCandidates);
            response.setModelUsed(llmService.getActiveModel());
            response.setGeneratedAt(LocalDateTime.now());

            return response;

        } catch (Exception e) {
            log.error("Failed to parse cotton LLM JSON response: {}", e.getMessage());
            return null;
        }
    }

    private void enrichCottonFromDatabase(
            RecommendationItem item,
            String varietyId,
            List<CottonVariety> candidates
    ) {
        candidates.stream()
                .filter(v -> v.getVarietyId() != null && v.getVarietyId().equals(varietyId))
                .findFirst()
                .ifPresent(v -> {
                    item.setCategory(v.getCategory());
                    item.setSeason(v.getSeason());
                    if (v.getMaturityDaysMin() != null && v.getMaturityDaysMax() != null) {
                        item.setMaturityDays(v.getMaturityDaysMin() + "–" + v.getMaturityDaysMax() + " days");
                    } else if (v.getMaturityDaysMax() != null) {
                        item.setMaturityDays("Up to " + v.getMaturityDaysMax() + " days");
                    }
                    item.setYieldRange(v.getYieldValue());
                    item.setIrrigationCondition(v.getIrrigationCondition());
                    item.setRecommendedRegions(v.getRecommendedRegions());
                    item.setDroughtTolerance(v.getDroughtTolerance());
                    item.setFallArmyworm(v.getFallArmyworm());
                    item.setStemBorer(v.getStemBorer());
                    item.setTurcicumLeafBlight(v.getTurcicumLeafBlight());
                    item.setDownyMildew(v.getDownyMildew());
                    item.setGrainType(v.getGrainType());
                    item.setSpecialTraits(v.getSpecialTraits());
                    item.setSourceOrganization(v.getSourceOrganization());
                    item.setSourceDocument(v.getSourceDocument());

                    if (item.getAdvantages() == null || item.getAdvantages().isEmpty()) {
                        List<String> advantages = new ArrayList<>();
                        if (v.getSpecialTraits() != null && !v.getSpecialTraits().isBlank()) {
                            advantages.add("✓ " + v.getSpecialTraits());
                        }
                        if (v.getYieldValue() != null) {
                            advantages.add("✓ Potential Yield: " + v.getYieldValue());
                        }
                        if (v.getGrainType() != null && !v.getGrainType().isBlank()) {
                            advantages.add("✓ Fiber/Staple: " + v.getGrainType());
                        }
                        if (v.getMaturityDaysMax() != null) {
                            advantages.add("✓ Maturity duration: " + v.getMaturityDaysMin() + "–" + v.getMaturityDaysMax() + " days");
                        }
                        item.setAdvantages(advantages);
                    }

                    if (item.getTradeOffs() == null || item.getTradeOffs().isEmpty()) {
                        item.setTradeOffs(List.of(
                                "⚠ Ensure optimal plant spacing and monitor for sucking pests.",
                                "⚠ Verify certified seed source to prevent spurious Bt seed."
                        ));
                    }
                });
    }

    private RecommendationResponse buildDeterministicCottonResponse(
            MaizeRecommendationRequest request,
            List<CottonVariety> candidates,
            int totalCandidates
    ) {
        log.info("Building deterministic cotton recommendation (LLM unavailable) for {} candidates", candidates.size());

        List<ScoredCottonVariety> scored = candidates.stream()
                .map(v -> new ScoredCottonVariety(v, scoreCotton(v, request)))
                .sorted((a, b) -> Double.compare(b.score, a.score))
                .limit(topK)
                .collect(Collectors.toList());

        List<RecommendationItem> items = scored.stream()
                .map(cv -> buildItemFromCottonVariety(cv.variety, cv.score, request))
                .collect(Collectors.toList());

        RecommendationResponse response = new RecommendationResponse();
        response.setRecommendations(items);
        response.setSummary(buildFallbackCottonSummary(request, items.size(), totalCandidates));
        response.setWarnings(List.of(
                "Cotton recommendations generated using metadata matching (AI ranking engine not available).",
                "Recommendations are based on ICAR/ICAR-CICR published trials.",
                "Consult your nearest Krishi Vigyan Kendra (KVK) or CICR extension centre before purchase."
        ));
        response.setCandidatesFound(totalCandidates);
        response.setModelUsed("deterministic-scoring");
        response.setGeneratedAt(LocalDateTime.now());
        response.setLlmAvailable(false);

        return response;
    }

    private double scoreCotton(CottonVariety v, MaizeRecommendationRequest request) {
        return metadataFilterService.computeCottonAgronomicScore(
                v,
                request.getState(),
                request.getDistrict(),
                request.getPriority() != null ? request.getPriority() : "",
                request.getSoilType() != null ? request.getSoilType() : "",
                request.getWaterAvailability() != null ? request.getWaterAvailability() :
                        (request.getIrrigation() != null ? request.getIrrigation() : ""),
                request.getMaximumMaturityDays(),
                request.getClimateRisks(),
                request.getFarmerDescription() != null ? request.getFarmerDescription() : ""
        );
    }

    private RecommendationItem buildItemFromCottonVariety(
            CottonVariety v,
            double rawScore,
            MaizeRecommendationRequest request
    ) {
        RecommendationItem item = new RecommendationItem();
        item.setVarietyId(v.getVarietyId());
        item.setVarietyName(v.getVarietyName());
        item.setCategory(v.getCategory());
        item.setSeason(v.getSeason());
        if (v.getMaturityDaysMin() != null && v.getMaturityDaysMax() != null) {
            item.setMaturityDays(v.getMaturityDaysMin() + "–" + v.getMaturityDaysMax() + " days");
        }
        item.setYieldRange(v.getYieldValue());
        item.setIrrigationCondition(v.getIrrigationCondition());
        item.setRecommendedRegions(v.getRecommendedRegions());
        item.setDroughtTolerance(v.getDroughtTolerance());
        item.setFallArmyworm(v.getFallArmyworm());
        item.setStemBorer(v.getStemBorer());
        item.setTurcicumLeafBlight(v.getTurcicumLeafBlight());
        item.setDownyMildew(v.getDownyMildew());
        item.setGrainType(v.getGrainType());
        item.setSpecialTraits(v.getSpecialTraits());
        item.setSourceOrganization(v.getSourceOrganization());
        item.setSourceDocument(v.getSourceDocument());

        // Normalize composite score to 0.65–0.98 scale
        double normalizedScore = Math.min(0.98, Math.max(0.65, rawScore / 45.0));
        item.setScore(Math.round(normalizedScore * 100.0) / 100.0);
        item.setSuitability(normalizedScore >= 0.82 ? "HIGH" : "MODERATE");

        List<String> matchReasons = new ArrayList<>();
        if (request.getState() != null && metadataFilterService.isStateInCottonZone(request.getState(), v.getRecommendedRegions(), v.getAgroClimaticZone())) {
            matchReasons.add("✓ High regional adaptability for " + request.getState() + " (" + (v.getAgroClimaticZone() != null ? v.getAgroClimaticZone() : "ICAR Recommended") + ")");
        }
        if (request.getSeason() != null && metadataFilterService.isCottonSeasonMatch(v.getSeason(), request.getSeason())) {
            matchReasons.add("✓ Suitable for " + request.getSeason() + " cultivation (" + (v.getSeason() != null ? v.getSeason() : "Adapted") + ")");
        }
        if (v.getYieldNormalizedQHaMax() != null && v.getYieldNormalizedQHaMax() >= 18.0) {
            matchReasons.add("✓ High yield potential up to " + v.getYieldValue());
        }
        if (request.getSoilType() != null && (request.getSoilType().toLowerCase().contains("black") || request.getSoilType().toLowerCase().contains("regur"))) {
            matchReasons.add("✓ Deep taproot and high performance in Black Cotton Soil");
        }
        if (v.getIrrigationCondition() != null) {
            matchReasons.add("✓ " + v.getIrrigationCondition() + " conditions supported");
        }
        if (v.getCategory() != null && v.getCategory().toLowerCase().contains("bt")) {
            matchReasons.add("✓ Bt technology for effective bollworm protection");
        }
        if (v.getGrainType() != null && !v.getGrainType().isBlank()) {
            matchReasons.add("✓ Fiber quality: " + v.getGrainType());
        }
        if (v.getSpecialTraits() != null && !v.getSpecialTraits().isBlank()) {
            matchReasons.add("✓ " + v.getSpecialTraits());
        }
        if (v.getSourceOrganization() != null) {
            matchReasons.add("✓ Documented by " + v.getSourceOrganization());
        }
        item.setMatchReasons(matchReasons);
        item.setReason("Ranked using multidimensional ICAR-CICR agronomic compatibility for " +
                (request.getState() != null ? request.getState() : "your region") + ".");

        List<String> advantages = new ArrayList<>();
        if (v.getSpecialTraits() != null && !v.getSpecialTraits().isBlank()) {
            advantages.add("✓ " + v.getSpecialTraits());
        }
        if (v.getYieldValue() != null) {
            advantages.add("✓ Potential Yield: " + v.getYieldValue());
        }
        if (v.getGrainType() != null && !v.getGrainType().isBlank()) {
            advantages.add("✓ Fiber Quality: " + v.getGrainType());
        }
        if (v.getMaturityDaysMax() != null) {
            advantages.add("✓ Maturity duration: " + v.getMaturityDaysMin() + "–" + v.getMaturityDaysMax() + " days");
        }
        item.setAdvantages(advantages);

        item.setWarnings(List.of(
                "Verify refuge crop planting (non-Bt border rows) to manage bollworm resistance.",
                "Maintain optimal plant geometry (e.g. 90x60 cm or 120x45 cm based on soil type)."
        ));

        return item;
    }

    private RecommendationResponse buildEmptyCottonResponse(MaizeRecommendationRequest request, int candidates) {
        RecommendationResponse response = new RecommendationResponse();
        response.setRecommendations(new ArrayList<>());
        response.setSummary("No cotton varieties matched the specified conditions.");
        response.setWarnings(List.of(
                "No cotton varieties found for the specified state, season, and conditions.",
                "Try relaxing the maturity constraint or season filter.",
                "Consult your nearest CICR research station or local KVK for recommended cotton hybrids."
        ));
        response.setCandidatesFound(0);
        response.setGeneratedAt(LocalDateTime.now());
        response.setLlmAvailable(false);
        return response;
    }

    private String buildFallbackCottonSummary(MaizeRecommendationRequest request, int recommended, int total) {
        StringBuilder sb = new StringBuilder();
        sb.append(recommended).append(" cotton ");
        sb.append(recommended == 1 ? "variety was" : "varieties were");
        sb.append(" identified from ").append(total).append(" candidates");
        if (request.getState() != null) sb.append(" for ").append(request.getState());
        if (request.getSeason() != null) sb.append(", ").append(request.getSeason()).append(" season");
        sb.append(". Selection is based on metadata matching against ICAR/ICAR-CICR agricultural research data.");
        return sb.toString();
    }

    private static class ScoredCottonVariety {
        final CottonVariety variety;
        final double score;
        ScoredCottonVariety(CottonVariety variety, double score) {
            this.variety = variety;
            this.score = score;
        }
    }
}
