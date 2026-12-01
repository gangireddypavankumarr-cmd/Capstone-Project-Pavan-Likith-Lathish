package com.anootations.farmerseedadvisory.service;

import com.anootations.farmerseedadvisory.config.LlmClientConfig;
import com.anootations.farmerseedadvisory.dto.LlmHealthResponse;
import com.anootations.farmerseedadvisory.dto.LlmRequest;
import com.anootations.farmerseedadvisory.dto.LlmResponse;
import com.anootations.farmerseedadvisory.exception.LlmServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.net.SocketTimeoutException;
import java.util.List;

/**
 * Client service for communicating with the external Google Colab Qwen2.5-3B-Instruct
 * FastAPI inference server exposed through Cloudflare Quick Tunnel.
 *
 * Security & Reliability:
 * - Reads base URL and API key strictly from environment-backed configuration.
 * - Never logs the X-API-KEY header or credential values.
 * - Validates question and retrieved context before dispatching inference requests.
 * - Translates timeouts, tunnel outages, and upstream HTTP errors into LlmServiceException.
 */
@Service
public class LlmInferenceService {

    private static final Logger log = LoggerFactory.getLogger(LlmInferenceService.class);

    private static final String HEADER_API_KEY = "X-API-KEY";
    private static final String HEALTH_PATH = "/health";
    private static final String GENERATE_PATH = "/generate";
    private static final int MIN_NEW_TOKENS = 1;
    private static final int MAX_NEW_TOKENS_LIMIT = 512;

    public static final String EMPTY_CONTEXT_MESSAGE =
            "Verified agricultural information is currently unavailable in our database for this query. "
                    + "Please consult your local agricultural extension officer or Krishi Vigyan Kendra (KVK) for verified guidance.";

    private final RestTemplate restTemplate;
    private final LlmClientConfig config;
    private volatile String lastKnownModel;

    public LlmInferenceService(
            @Qualifier("colabLlmRestTemplate") RestTemplate restTemplate,
            LlmClientConfig config
    ) {
        this.restTemplate = restTemplate;
        this.config = config;
    }

    /**
     * Checks whether the external Colab FastAPI service is reachable and healthy.
     *
     * @return parsed health response from GET /health
     */
    public LlmHealthResponse checkHealth() {
        ensureBaseUrlConfigured();
        String url = config.getNormalizedBaseUrl() + HEALTH_PATH;
        log.info("Checking external LLM health at {}{}", config.getNormalizedBaseUrl(), HEALTH_PATH);

        try {
            ResponseEntity<LlmHealthResponse> response = restTemplate.getForEntity(url, LlmHealthResponse.class);
            LlmHealthResponse body = response.getBody();
            if (!response.getStatusCode().is2xxSuccessful() || body == null || !body.isHealthy()) {
                throw new LlmServiceException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "LLM_UNHEALTHY",
                        "External LLM service reported an unhealthy status."
                );
            }
            if (body.getModel() != null && !body.getModel().isBlank()) {
                this.lastKnownModel = body.getModel().trim();
            }
            return body;
        } catch (LlmServiceException ex) {
            throw ex;
        } catch (HttpStatusCodeException ex) {
            throw mapHttpException(ex, "health check");
        } catch (ResourceAccessException ex) {
            throw mapResourceAccessException(ex, "health check");
        } catch (RestClientException ex) {
            log.warn("Invalid health response from external LLM service: {}", ex.getMessage());
            throw new LlmServiceException(
                    HttpStatus.BAD_GATEWAY,
                    "LLM_INVALID_HEALTH_RESPONSE",
                    "Received an invalid health response from the external LLM service.",
                    ex
            );
        }
    }

    /**
     * Non-throwing availability check used by the RAG pipeline before attempting LLM inference.
     */
    public boolean isAvailable() {
        if (!config.isConfigured()) {
            log.warn("External Colab LLM is not fully configured (COLAB_LLM_URL / COLAB_LLM_API_KEY missing).");
            return false;
        }
        try {
            return checkHealth().isHealthy();
        } catch (LlmServiceException ex) {
            log.warn("External Colab LLM unavailable during health check [{}]: {}", ex.getErrorCode(), ex.getMessage());
            return false;
        }
    }

    /**
     * Sends a question and retrieved agricultural context to POST /generate using default max_new_tokens.
     */
    public LlmResponse generateAnswer(String question, String context) {
        return generateAnswer(question, context, null);
    }

    /**
     * Sends a question and retrieved agricultural context to POST /generate.
     *
     * @param question            Farmer question or structured prompt instructions
     * @param context             Retrieved agricultural knowledge context
     * @param requestedMaxTokens  Optional token cap (clamped to [1, 512] to match Colab FastAPI validation)
     * @return deserialized LlmResponse
     */
    public LlmResponse generateAnswer(String question, String context, Integer requestedMaxTokens) {
        if (question == null || question.isBlank()) {
            throw new LlmServiceException(
                    HttpStatus.BAD_REQUEST,
                    "EMPTY_QUESTION",
                    "Question must not be empty."
            );
        }

        if (context == null || context.isBlank()) {
            log.info("No retrieved agricultural context supplied; returning verified-unavailable notice.");
            return new LlmResponse(true, getActiveModel(), EMPTY_CONTEXT_MESSAGE);
        }

        ensureBaseUrlConfigured();
        ensureApiKeyConfigured();

        int effectiveMaxTokens = clampMaxTokens(
                requestedMaxTokens != null ? requestedMaxTokens : config.getMaxNewTokens()
        );

        String url = config.getNormalizedBaseUrl() + GENERATE_PATH;

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));
        headers.set(HEADER_API_KEY, config.getApiKey().trim());

        LlmRequest payload = new LlmRequest(question.trim(), context.trim(), effectiveMaxTokens);
        HttpEntity<LlmRequest> entity = new HttpEntity<>(payload, headers);

        log.info("Calling external Colab LLM {} (questionChars={}, contextChars={}, maxNewTokens={})",
                GENERATE_PATH, payload.getQuestion().length(), payload.getContext().length(), effectiveMaxTokens);

        long startMs = System.currentTimeMillis();
        try {
            ResponseEntity<LlmResponse> response = restTemplate.exchange(
                    url,
                    HttpMethod.POST,
                    entity,
                    LlmResponse.class
            );

            LlmResponse body = response.getBody();
            if (!response.getStatusCode().is2xxSuccessful()
                    || body == null
                    || !body.isSuccess()
                    || body.getAnswer() == null
                    || body.getAnswer().isBlank()) {
                log.warn("External LLM returned invalid response payload (status={})", response.getStatusCode());
                throw new LlmServiceException(
                        HttpStatus.BAD_GATEWAY,
                        "LLM_INVALID_RESPONSE",
                        "External LLM service returned an invalid or empty response."
                );
            }

            if (body.getModel() != null && !body.getModel().isBlank()) {
                this.lastKnownModel = body.getModel().trim();
            }

            long elapsedMs = System.currentTimeMillis() - startMs;
            log.info("External Colab LLM inference succeeded in {} ms (model={}, answerChars={})",
                    elapsedMs, getActiveModel(), body.getAnswer().length());
            log.info("=== FULL COLAB LLM RESPONSE ===\nsuccess: {}\nmodel: {}\nanswer:\n{}\n===============================",
                    body.isSuccess(), getActiveModel(), body.getAnswer());

            return body;
        } catch (LlmServiceException ex) {
            throw ex;
        } catch (HttpStatusCodeException ex) {
            throw mapHttpException(ex, "inference");
        } catch (ResourceAccessException ex) {
            throw mapResourceAccessException(ex, "inference");
        } catch (RestClientException ex) {
            log.error("Failed to parse external LLM response: {}", ex.getMessage());
            throw new LlmServiceException(
                    HttpStatus.BAD_GATEWAY,
                    "LLM_INVALID_RESPONSE",
                    "Unable to process the response from the external LLM service.",
                    ex
            );
        }
    }

    public String getActiveModel() {
        String model = lastKnownModel;
        if (model != null && !model.isBlank()) {
            return model;
        }
        return config.getDefaultModelName();
    }

    private void ensureBaseUrlConfigured() {
        if (!config.isBaseUrlConfigured()) {
            throw new LlmServiceException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "LLM_NOT_CONFIGURED",
                    "External LLM base URL (COLAB_LLM_URL) is not configured."
            );
        }
    }

    private void ensureApiKeyConfigured() {
        if (!config.isApiKeyConfigured()) {
            throw new LlmServiceException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "LLM_API_KEY_MISSING",
                    "External LLM API key (COLAB_LLM_API_KEY) is not configured."
            );
        }
    }

    private int clampMaxTokens(int requested) {
        if (requested < MIN_NEW_TOKENS) {
            return MIN_NEW_TOKENS;
        }
        return Math.min(requested, MAX_NEW_TOKENS_LIMIT);
    }

    private LlmServiceException mapHttpException(HttpStatusCodeException ex, String operation) {
        HttpStatusCode statusCode = ex.getStatusCode();
        int rawCode = statusCode.value();
        log.warn("External LLM {} failed with HTTP {}", operation, rawCode);

        if (rawCode == HttpStatus.UNAUTHORIZED.value() || rawCode == HttpStatus.FORBIDDEN.value()) {
            return new LlmServiceException(
                    HttpStatus.BAD_GATEWAY,
                    "LLM_AUTH_ERROR",
                    "External LLM authentication failed. Please verify COLAB_LLM_API_KEY.",
                    ex
            );
        }
        if (rawCode == HttpStatus.BAD_REQUEST.value() || rawCode == HttpStatus.UNPROCESSABLE_ENTITY.value()) {
            return new LlmServiceException(
                    HttpStatus.BAD_REQUEST,
                    "LLM_BAD_REQUEST",
                    "External LLM rejected the request due to invalid input parameters.",
                    ex
            );
        }
        if (rawCode == HttpStatus.BAD_GATEWAY.value()
                || rawCode == HttpStatus.SERVICE_UNAVAILABLE.value()
                || rawCode == HttpStatus.GATEWAY_TIMEOUT.value()
                || rawCode == 530) {
            return new LlmServiceException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "LLM_TUNNEL_UNAVAILABLE",
                    "External LLM runtime or Cloudflare tunnel is currently unavailable.",
                    ex
            );
        }
        return new LlmServiceException(
                HttpStatus.BAD_GATEWAY,
                "LLM_UPSTREAM_ERROR",
                "External LLM service returned an error while processing the request.",
                ex
        );
    }

    private LlmServiceException mapResourceAccessException(ResourceAccessException ex, String operation) {
        Throwable root = ex.getMostSpecificCause();
        if (root instanceof SocketTimeoutException) {
            String msg = root.getMessage() != null ? root.getMessage().toLowerCase() : "";
            if (msg.contains("connect")) {
                log.warn("Connection timeout during external LLM {}: {}", operation, root.getMessage());
                return new LlmServiceException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "LLM_CONNECT_TIMEOUT",
                        "Timed out connecting to the external LLM service. Please check Cloudflare Tunnel availability.",
                        ex
                );
            }
            log.warn("Read timeout during external LLM {}: {}", operation, root.getMessage());
            return new LlmServiceException(
                    HttpStatus.GATEWAY_TIMEOUT,
                    "LLM_READ_TIMEOUT",
                    "External LLM inference took too long to respond. Please try again.",
                    ex
            );
        }

        log.warn("Connection failure during external LLM {}: {}", operation,
                root != null ? root.getMessage() : ex.getMessage());
        return new LlmServiceException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "LLM_CONNECTION_FAILED",
                "Unable to connect to the external LLM service. Ensure Google Colab and Cloudflare Tunnel are running.",
                ex
        );
    }
}
