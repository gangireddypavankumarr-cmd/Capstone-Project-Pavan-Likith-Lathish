
package com.anootations.farmerseedadvisory.service;

import com.anootations.farmerseedadvisory.dto.LlmHealthResponse;
import com.anootations.farmerseedadvisory.dto.LlmRequest;
import com.anootations.farmerseedadvisory.dto.LlmResponse;
import com.anootations.farmerseedadvisory.entity.LlmProviderConfig;
import com.anootations.farmerseedadvisory.exception.LlmServiceException;
import com.anootations.farmerseedadvisory.repository.LlmProviderRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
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
import java.net.URI;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
@Slf4j
public class LlmBrokerService {

    private static final String HEADER_API_KEY = "x-api-key";
    private static final String HEALTH_PATH = "/health";
    private static final String GENERATE_PATH = "/generate";

    private static final int MIN_NEW_TOKENS = 1;
    private static final int MAX_NEW_TOKENS_LIMIT = 512;

    // Cloudflare Quick Tunnel hostname validation
    private static final Pattern CLOUDFLARE_QUICK_TUNNEL_HOST =
            Pattern.compile("^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.trycloudflare\\.com$");

    // ngrok Free hostname validation
    private static final Pattern NGROK_HOST =
            Pattern.compile("^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.ngrok-free\\.dev$");

    private final LlmProviderRepository repository;
    private final RestTemplate llmRestTemplate;

    @Value("${llm.colab.api-key:}")
    private String colabApiKey;

    @Value("${llm.colab.max-new-tokens:350}")
    private int defaultMaxNewTokens;

    @Value("${llm.colab.model-name:Qwen2.5-3B-Instruct}")
    private String defaultModelName;

    public LlmBrokerService(
            LlmProviderRepository repository,
            @Qualifier("llmRestTemplate") RestTemplate llmRestTemplate
    ) {
        this.repository = repository;
        this.llmRestTemplate = llmRestTemplate;
    }

    // ------------------------------------------------
    // 1. REGISTER COLAB ENDPOINT
    // ------------------------------------------------

    public synchronized Map<String, Object> register(String baseUrl) {

        String normalizedUrl = normalizeAndValidateUrl(baseUrl);

        log.info("Verifying Colab Qwen endpoint: {}", normalizedUrl);

        LlmHealthResponse health = verifyHealth(normalizedUrl);

        String resolvedModel = resolveModelName(
                health.getModel(),
                defaultModelName
        );

        LlmProviderConfig config = repository.findById(
                        LlmProviderConfig.ACTIVE_CONFIG_ID
                )
                .or(() -> repository.findByProviderNameIgnoreCase(
                        LlmProviderConfig.PROVIDER_QWEN
                ))
                .orElseGet(() -> {
                    LlmProviderConfig created = new LlmProviderConfig();
                    created.setId(LlmProviderConfig.ACTIVE_CONFIG_ID);
                    return created;
                });

        config.setProviderName(LlmProviderConfig.PROVIDER_QWEN);
        config.setBaseUrl(normalizedUrl);
        config.setModelName(resolvedModel);
        config.setActive(true);
        config.setRegisteredAt(LocalDateTime.now());

        LlmProviderConfig saved = repository.save(config);

        log.info(
                "Qwen endpoint registered successfully (model={})",
                resolvedModel
        );

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("provider", saved.getProviderName());
        result.put("model", resolvedModel);
        result.put("message", "Qwen LLM server registered successfully");
        result.put("registeredAt", saved.getRegisteredAt());

        return result;
    }

    // ------------------------------------------------
    // 2. GENERATE RESPONSE THROUGH QWEN
    // ------------------------------------------------

    public Map<String, Object> generate(
            String question,
            String context,
            int maxNewTokens
    ) {

        if (question == null || question.isBlank()) {
            throw new LlmServiceException(
                    HttpStatus.BAD_REQUEST,
                    "EMPTY_QUESTION",
                    "Question must not be empty."
            );
        }

        if (!isApiKeyConfigured()) {
            throw new LlmServiceException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "LLM_API_KEY_MISSING",
                    "Colab LLM API key is not configured."
            );
        }

        LlmProviderConfig config = findActiveConfig()
                .orElseThrow(() -> new LlmServiceException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "LLM_NOT_REGISTERED",
                        "No active Qwen endpoint is registered."
                ));

        String baseUrl = normalizeRegisteredBaseUrl(config.getBaseUrl());
        String endpoint = baseUrl + GENERATE_PATH;

        int effectiveMaxTokens = clampMaxTokens(
                maxNewTokens > 0 ? maxNewTokens : defaultMaxNewTokens
        );

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));
        headers.set(HEADER_API_KEY, colabApiKey.trim());

        LlmRequest payload = new LlmRequest(
                question.trim(),
                context == null ? "" : context.trim(),
                effectiveMaxTokens
        );

        HttpEntity<LlmRequest> requestEntity =
                new HttpEntity<>(payload, headers);

        log.info(
                "Sending generation request to Qwen broker (questionChars={}, contextChars={}, maxNewTokens={})",
                payload.getQuestion().length(),
                payload.getContext().length(),
                effectiveMaxTokens
        );

        long startMs = System.currentTimeMillis();

        try {

            ResponseEntity<LlmResponse> response =
                    llmRestTemplate.exchange(
                            endpoint,
                            HttpMethod.POST,
                            requestEntity,
                            LlmResponse.class
                    );

            LlmResponse body = response.getBody();

            if (!response.getStatusCode().is2xxSuccessful()
                    || body == null
                    || !body.isSuccess()
                    || body.getAnswer() == null
                    || body.getAnswer().isBlank()) {

                log.warn(
                        "Qwen returned invalid generation response (status={})",
                        response.getStatusCode()
                );

                throw new LlmServiceException(
                        HttpStatus.BAD_GATEWAY,
                        "LLM_INVALID_RESPONSE",
                        "Qwen inference server returned an invalid or empty response."
                );
            }

            String resolvedModel = resolveModelName(
                    body.getModel(),
                    config.getModelName()
            );

            long elapsedMs = System.currentTimeMillis() - startMs;

            log.info(
                    "Qwen generation succeeded in {} ms (model={}, answerChars={})",
                    elapsedMs,
                    resolvedModel,
                    body.getAnswer().length()
            );

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", true);
            result.put("model", resolvedModel);
            result.put("answer", body.getAnswer());

            return result;

        } catch (LlmServiceException ex) {
            throw ex;

        } catch (HttpStatusCodeException ex) {
            throw mapHttpException(ex, "generation");

        } catch (ResourceAccessException ex) {
            throw mapResourceAccessException(ex, "generation");

        } catch (RestClientException ex) {

            log.warn(
                    "Failed to parse Qwen generation response: {}",
                    ex.getMessage()
            );

            throw new LlmServiceException(
                    HttpStatus.BAD_GATEWAY,
                    "LLM_INVALID_RESPONSE",
                    "Received an invalid JSON response from the Qwen inference server."
            );
        }
    }

    // ------------------------------------------------
    // 3. CHECK QWEN STATUS
    // ------------------------------------------------

    public Map<String, Object> getStatus() {

        Map<String, Object> result = new LinkedHashMap<>();

        Optional<LlmProviderConfig> activeOpt = findActiveConfig();

        if (activeOpt.isEmpty()) {

            result.put("registered", false);
            result.put("online", false);
            result.put("available", false);
            result.put("provider", LlmProviderConfig.PROVIDER_QWEN);
            result.put("model", defaultModelName);
            result.put("message", "No active Qwen endpoint registered");

            return result;
        }

        LlmProviderConfig config = activeOpt.get();

        String savedModel = resolveModelName(
                config.getModelName(),
                defaultModelName
        );

        result.put("registered", true);
        result.put("provider", config.getProviderName());
        result.put("registeredAt", config.getRegisteredAt());

        try {

            String baseUrl = normalizeRegisteredBaseUrl(config.getBaseUrl());

            LlmHealthResponse health = verifyHealth(baseUrl);

            String liveModel = resolveModelName(
                    health.getModel(),
                    savedModel
            );

            boolean apiKeyReady = isApiKeyConfigured();

            result.put("online", true);
            result.put("available", apiKeyReady);
            result.put("model", liveModel);

            result.put(
                    "message",
                    apiKeyReady
                            ? "Qwen inference server is online"
                            : "Qwen inference server is online, but Colab API key is not configured"
            );

        } catch (LlmServiceException ex) {

            result.put("online", false);
            result.put("available", false);
            result.put("model", savedModel);
            result.put("message", ex.getMessage());
        }

        return result;
    }

    // ------------------------------------------------
    // 4. HELPERS & VALIDATION
    // ------------------------------------------------

    private LlmHealthResponse verifyHealth(String normalizedBaseUrl) {

        String healthUrl = normalizedBaseUrl + HEALTH_PATH;

        try {

            ResponseEntity<LlmHealthResponse> response =
                    llmRestTemplate.getForEntity(
                            healthUrl,
                            LlmHealthResponse.class
                    );

            LlmHealthResponse body = response.getBody();

            if (!response.getStatusCode().is2xxSuccessful()
                    || body == null
                    || !body.isHealthy()) {

                throw new LlmServiceException(
                        HttpStatus.BAD_GATEWAY,
                        "LLM_UNHEALTHY",
                        "Colab Qwen server did not report a healthy status (expected running, healthy, or ok)."
                );
            }

            return body;

        } catch (LlmServiceException ex) {
            throw ex;

        } catch (HttpStatusCodeException ex) {
            throw mapHttpException(ex, "health check");

        } catch (ResourceAccessException ex) {
            throw mapResourceAccessException(ex, "health check");

        } catch (RestClientException ex) {

            log.warn(
                    "Invalid health response from Colab Qwen server: {}",
                    ex.getMessage()
            );

            throw new LlmServiceException(
                    HttpStatus.BAD_GATEWAY,
                    "LLM_INVALID_HEALTH_RESPONSE",
                    "Received an invalid health response from Colab Qwen server."
            );
        }
    }

    private Optional<LlmProviderConfig> findActiveConfig() {

        return repository.findById(LlmProviderConfig.ACTIVE_CONFIG_ID)
                .filter(LlmProviderConfig::isActive)
                .or(() -> repository.findFirstByActiveTrueOrderByRegisteredAtDesc())
                .filter(cfg ->
                        cfg.getBaseUrl() != null
                                && !cfg.getBaseUrl().isBlank()
                );
    }

    // Accept only HTTPS Cloudflare Quick Tunnel or ngrok Free URLs.
    private String normalizeAndValidateUrl(String baseUrl) {

        if (baseUrl == null || baseUrl.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Cloudflare or ngrok HTTPS tunnel URL is required"
            );
        }

        String trimmed = baseUrl.trim();

        URI uri;

        try {
            uri = URI.create(trimmed);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid URL syntax", ex);
        }

        String scheme = uri.getScheme();
        String host = uri.getHost();
        String path = uri.getPath();

        boolean validCloudflareHost =
                host != null
                        && CLOUDFLARE_QUICK_TUNNEL_HOST
                        .matcher(host.toLowerCase(Locale.ROOT))
                        .matches();

        boolean validNgrokHost =
                host != null
                        && NGROK_HOST
                        .matcher(host.toLowerCase(Locale.ROOT))
                        .matches();

        if (scheme == null
                || !"https".equalsIgnoreCase(scheme)
                || host == null
                || !(validCloudflareHost || validNgrokHost)
                || uri.getUserInfo() != null
                || uri.getPort() != -1
                || (path != null && !path.isEmpty() && !"/".equals(path))
                || uri.getQuery() != null
                || uri.getFragment() != null) {

            throw new IllegalArgumentException(
                    "Only valid HTTPS Cloudflare Quick Tunnel or ngrok Free URLs are allowed"
            );
        }

        return trimmed.replaceAll("/+$", "");
    }

    private String normalizeRegisteredBaseUrl(String baseUrl) {

        try {
            return normalizeAndValidateUrl(baseUrl);

        } catch (IllegalArgumentException ex) {

            throw new LlmServiceException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "LLM_INVALID_REGISTERED_URL",
                    "Registered Colab endpoint URL is invalid."
            );
        }
    }

    private String resolveModelName(String primary, String fallback) {

        if (primary != null && !primary.isBlank()) {
            return primary.trim();
        }

        if (fallback != null && !fallback.isBlank()) {
            return fallback.trim();
        }

        return defaultModelName;
    }

    private int clampMaxTokens(int requested) {

        if (requested < MIN_NEW_TOKENS) {
            return MIN_NEW_TOKENS;
        }

        return Math.min(requested, MAX_NEW_TOKENS_LIMIT);
    }

    private boolean isApiKeyConfigured() {

        if (colabApiKey == null) {
            return false;
        }

        String trimmed = colabApiKey.trim();

        return !trimmed.isBlank()
                && !trimmed.contains("YOUR_")
                && !(trimmed.startsWith("<") && trimmed.endsWith(">"));
    }

    private LlmServiceException mapHttpException(
            HttpStatusCodeException ex,
            String operation
    ) {

        HttpStatusCode statusCode = ex.getStatusCode();
        int rawCode = statusCode.value();

        log.warn(
                "Qwen {} failed with HTTP {}",
                operation,
                rawCode
        );

        if (rawCode == HttpStatus.UNAUTHORIZED.value()
                || rawCode == HttpStatus.FORBIDDEN.value()) {

            return new LlmServiceException(
                    HttpStatus.BAD_GATEWAY,
                    "LLM_AUTH_ERROR",
                    "Colab LLM authentication failed."
            );
        }

        if (rawCode == HttpStatus.BAD_REQUEST.value()
                || rawCode == HttpStatus.UNPROCESSABLE_ENTITY.value()) {

            return new LlmServiceException(
                    HttpStatus.BAD_REQUEST,
                    "LLM_BAD_REQUEST",
                    "Colab LLM rejected the request due to invalid input parameters."
            );
        }

        if (rawCode == HttpStatus.BAD_GATEWAY.value()
                || rawCode == HttpStatus.SERVICE_UNAVAILABLE.value()
                || rawCode == HttpStatus.GATEWAY_TIMEOUT.value()
                || rawCode == 530) {

            return new LlmServiceException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "LLM_TUNNEL_UNAVAILABLE",
                    "Colab Qwen runtime or tunnel is currently unavailable."
            );
        }

        return new LlmServiceException(
                HttpStatus.BAD_GATEWAY,
                "LLM_UPSTREAM_ERROR",
                "Colab Qwen server returned an error during " + operation + "."
        );
    }

    private LlmServiceException mapResourceAccessException(
            ResourceAccessException ex,
            String operation
    ) {

        Throwable root = ex.getMostSpecificCause();

        if (root instanceof SocketTimeoutException) {

            String msg = root.getMessage() != null
                    ? root.getMessage().toLowerCase(Locale.ROOT)
                    : "";

            if (msg.contains("connect")) {

                log.warn(
                        "Connection timeout during Qwen {}: {}",
                        operation,
                        root.getMessage()
                );

                return new LlmServiceException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "LLM_CONNECT_TIMEOUT",
                        "Timed out connecting to the Colab Qwen server."
                );
            }

            log.warn(
                    "Read timeout during Qwen {}: {}",
                    operation,
                    root.getMessage()
            );

            return new LlmServiceException(
                    HttpStatus.GATEWAY_TIMEOUT,
                    "LLM_READ_TIMEOUT",
                    "Colab Qwen server took too long to respond."
            );
        }

        log.warn(
                "Connection failure during Qwen {}: {}",
                operation,
                root != null ? root.getMessage() : ex.getMessage()
        );

        return new LlmServiceException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "LLM_CONNECTION_FAILED",
                "Unable to connect to the Colab Qwen server."
        );
    }
}
