package com.anootations.farmerseedadvisory.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * Compatibility facade over {@link LlmBrokerService} for the RAG recommendation pipeline.
 * Preserves the public contract consumed by {@link RecommendationService} and returns
 * null/false on failure so deterministic database scoring fallback remains intact.
 */
@Service
@Slf4j
public class LlmService {

    private static final String FALLBACK_MODEL_NAME = "Qwen2.5-3B-Instruct";

    private final LlmBrokerService llmBrokerService;

    @Value("${llm.colab.max-new-tokens:350}")
    private int defaultMaxNewTokens = 350;

    private volatile String lastKnownModel;

    public LlmService(LlmBrokerService llmBrokerService) {
        this.llmBrokerService = llmBrokerService;
    }

    /**
     * Generates an answer using the registered Qwen LLM server.
     */
    public String generate(String question, String context) {
        return generate(question, context, null);
    }

    /**
     * Generates an answer with an explicit token limit.
     */
    public String generate(String question, String context, Integer maxNewTokens) {
        if (question == null || question.isBlank()) {
            log.warn("Skipping Qwen generation because question is blank");
            return null;
        }

        try {
            int tokenLimit = (maxNewTokens != null && maxNewTokens > 0)
                    ? maxNewTokens
                    : defaultMaxNewTokens;

            Map<String, Object> response = llmBrokerService.generate(question, context, tokenLimit);
            if (response == null || !Boolean.TRUE.equals(response.get("success"))) {
                log.warn("Qwen returned an unsuccessful or empty response");
                return null;
            }

            Object model = response.get("model");
            if (model != null && !model.toString().isBlank()) {
                this.lastKnownModel = model.toString().trim();
            }

            Object answer = response.get("answer");
            if (answer == null || answer.toString().isBlank()) {
                log.warn("Qwen response does not contain a valid answer");
                return null;
            }

            return answer.toString();
        } catch (Exception ex) {
            log.error("Qwen generation failed; falling back if applicable: {}", ex.getMessage());
            return null;
        }
    }

    /**
     * Convenience overload for single-string prompts.
     */
    public String generate(String prompt) {
        return generate(prompt, prompt, null);
    }

    /**
     * Checks whether the registered Qwen server is reachable and ready for inference.
     */
    public boolean isAvailable() {
        try {
            Map<String, Object> status = llmBrokerService.getStatus();
            if (status == null) {
                return false;
            }

            Object model = status.get("model");
            if (model != null && !model.toString().isBlank()) {
                this.lastKnownModel = model.toString().trim();
            }

            return Boolean.TRUE.equals(status.get("available"));
        } catch (Exception ex) {
            log.warn("Qwen availability check failed: {}", ex.getMessage());
            return false;
        }
    }

    /**
     * Returns the active model identifier.
     */
    public String getActiveModel() {
        String cached = this.lastKnownModel;
        if (cached != null && !cached.isBlank()) {
            return cached;
        }

        try {
            Map<String, Object> status = llmBrokerService.getStatus();
            if (status != null) {
                Object model = status.get("model");
                if (model != null && !model.toString().isBlank()) {
                    String resolved = model.toString().trim();
                    this.lastKnownModel = resolved;
                    return resolved;
                }
            }
        } catch (Exception ex) {
            log.warn("Unable to retrieve active Qwen model: {}", ex.getMessage());
        }

        return FALLBACK_MODEL_NAME;
    }
}
