package com.anootations.farmerseedadvisory.controller;

import com.anootations.farmerseedadvisory.dto.LlmHealthResponse;
import com.anootations.farmerseedadvisory.dto.LlmResponse;
import com.anootations.farmerseedadvisory.dto.LlmTestRequest;
import com.anootations.farmerseedadvisory.exception.LlmServiceException;
import com.anootations.farmerseedadvisory.service.LlmInferenceService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Separate diagnostic and testing endpoints for the external Colab Qwen LLM service.
 * Kept isolated from the production farmer recommendation endpoints (/api/recommendations/*)
 * and protected by the existing Spring Security Firebase authentication filter.
 */
@RestController
@RequestMapping("/api/llm")
public class LlmTestController {

    private final LlmInferenceService llmInferenceService;

    public LlmTestController(LlmInferenceService llmInferenceService) {
        this.llmInferenceService = llmInferenceService;
    }

    /**
     * Test 1: Verifies that Spring Boot can reach the external Colab /health endpoint.
     */
    @GetMapping("/health")
    public ResponseEntity<LlmHealthResponse> checkExternalLlmHealth(Authentication authentication) {
        return ResponseEntity.ok(llmInferenceService.checkHealth());
    }

    /**
     * Test 2: Sends a direct question and context from Spring Boot to the external Colab /generate endpoint.
     */
    @PostMapping("/test")
    public ResponseEntity<LlmResponse> testDirectInference(
            @RequestBody(required = false) LlmTestRequest request,
            Authentication authentication
    ) {
        if (request == null) {
            throw new LlmServiceException(
                    HttpStatus.BAD_REQUEST,
                    "EMPTY_REQUEST",
                    "Request body must not be empty."
            );
        }

        LlmResponse response = llmInferenceService.generateAnswer(
                request.getQuestion(),
                request.getContext(),
                request.getMaxNewTokens()
        );
        return ResponseEntity.ok(response);
    }
}
