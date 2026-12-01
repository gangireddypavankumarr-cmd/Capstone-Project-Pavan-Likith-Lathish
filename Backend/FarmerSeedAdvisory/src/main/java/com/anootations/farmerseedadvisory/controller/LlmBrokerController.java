package com.anootations.farmerseedadvisory.controller;

import com.anootations.farmerseedadvisory.dto.LlmRegisterRequest;
import com.anootations.farmerseedadvisory.exception.LlmServiceException;
import com.anootations.farmerseedadvisory.service.LlmBrokerService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;

/**
 * Internal broker endpoints used by Google Colab to register its active
 * Cloudflare Quick Tunnel URL and inspect live Qwen availability.
 *
 * Protected via x-broker-registration-key (never exposed to Android clients).
 */
@RestController
@RequestMapping("/internal/llm")
@RequiredArgsConstructor
@Slf4j
public class LlmBrokerController {

    private static final String HEADER_REGISTRATION_KEY = "x-broker-registration-key";

    private final LlmBrokerService llmBrokerService;

    @Value("${llm.broker.registration-key:}")
    private String registrationKey;

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(
            @RequestHeader(value = HEADER_REGISTRATION_KEY, required = false) String providedKey,
            @RequestBody(required = false) LlmRegisterRequest request) {

        ResponseEntity<Map<String, Object>> authError = authenticateRequest(providedKey);
        if (authError != null) {
            return authError;
        }

        if (request == null || request.getBaseUrl() == null || request.getBaseUrl().isBlank()) {
            return ResponseEntity
                    .badRequest()
                    .body(Map.of(
                            "success", false,
                            "message", "Base URL is required"
                    ));
        }

        try {
            Map<String, Object> result = llmBrokerService.register(request.getBaseUrl());
            return ResponseEntity.ok(result);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity
                    .badRequest()
                    .body(Map.of(
                            "success", false,
                            "message", ex.getMessage()
                    ));
        } catch (LlmServiceException ex) {
            log.warn("Qwen registration failed [{}]: {}", ex.getErrorCode(), ex.getMessage());
            return ResponseEntity
                    .status(ex.getStatus())
                    .body(Map.of(
                            "success", false,
                            "error", ex.getErrorCode(),
                            "message", ex.getMessage()
                    ));
        } catch (Exception ex) {
            log.error("Unexpected error during Qwen registration: {}", ex.getMessage());
            return ResponseEntity
                    .status(HttpStatus.BAD_GATEWAY)
                    .body(Map.of(
                            "success", false,
                            "message", "Unable to register Qwen LLM server"
                    ));
        }
    }

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getStatus(
            @RequestHeader(value = HEADER_REGISTRATION_KEY, required = false) String providedKey) {

        ResponseEntity<Map<String, Object>> authError = authenticateRequest(providedKey);
        if (authError != null) {
            return authError;
        }

        return ResponseEntity.ok(llmBrokerService.getStatus());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleUnreadableBody(HttpServletRequest servletRequest) {
        ResponseEntity<Map<String, Object>> authError =
                authenticateRequest(servletRequest.getHeader(HEADER_REGISTRATION_KEY));
        if (authError != null) {
            return authError;
        }
        return ResponseEntity
                .badRequest()
                .body(Map.of(
                        "success", false,
                        "message", "Invalid or malformed JSON request body"
                ));
    }

    private ResponseEntity<Map<String, Object>> authenticateRequest(String providedKey) {
        if (!isServerKeyConfigured()) {
            log.warn("Broker request rejected because LLM_BROKER_REGISTRATION_KEY is not configured");
            return ResponseEntity
                    .status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of(
                            "success", false,
                            "message", "Broker registration key is not configured"
                    ));
        }

        if (!isValidKey(providedKey)) {
            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "success", false,
                            "message", "Invalid or missing registration key"
                    ));
        }

        return null;
    }

    private boolean isServerKeyConfigured() {
        if (registrationKey == null) {
            return false;
        }
        String trimmed = registrationKey.trim();
        return !trimmed.isBlank()
                && !trimmed.contains("YOUR_")
                && !(trimmed.startsWith("<") && trimmed.endsWith(">"));
    }

    private boolean isValidKey(String providedKey) {
        if (providedKey == null || providedKey.isBlank() || !isServerKeyConfigured()) {
            return false;
        }

        return MessageDigest.isEqual(
                registrationKey.trim().getBytes(StandardCharsets.UTF_8),
                providedKey.trim().getBytes(StandardCharsets.UTF_8)
        );
    }
}
