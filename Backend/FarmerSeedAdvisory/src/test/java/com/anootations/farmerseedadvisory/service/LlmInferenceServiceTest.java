package com.anootations.farmerseedadvisory.service;

import com.anootations.farmerseedadvisory.config.LlmClientConfig;
import com.anootations.farmerseedadvisory.dto.LlmHealthResponse;
import com.anootations.farmerseedadvisory.dto.LlmResponse;
import com.anootations.farmerseedadvisory.exception.LlmServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.net.ConnectException;
import java.net.SocketTimeoutException;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class LlmInferenceServiceTest {

    private static final String BASE_URL = "https://communications-sage-draw-trails.trycloudflare.com";
    private static final String SECRET_KEY = "test-secret-api-key-value";

    private RestTemplate restTemplate;
    private MockRestServiceServer mockServer;
    private LlmClientConfig config;
    private LlmInferenceService service;

    @BeforeEach
    void setUp() {
        config = new LlmClientConfig();
        ReflectionTestUtils.setField(config, "baseUrl", BASE_URL + "/");
        ReflectionTestUtils.setField(config, "apiKey", SECRET_KEY);
        ReflectionTestUtils.setField(config, "connectTimeout", 15000);
        ReflectionTestUtils.setField(config, "readTimeout", 180000);
        ReflectionTestUtils.setField(config, "maxNewTokens", 350);
        ReflectionTestUtils.setField(config, "defaultModelName", "Qwen2.5-3B-Instruct");

        restTemplate = config.colabLlmRestTemplate();
        mockServer = MockRestServiceServer.createServer(restTemplate);
        service = new LlmInferenceService(restTemplate, config);
    }

    @Test
    void checkHealth_returnsHealthyWhenColabRespondsRunning() {
        mockServer.expect(ExpectedCount.twice(), requestTo(BASE_URL + "/health"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(
                        "{\"status\":\"running\",\"model\":\"Qwen/Qwen2.5-3B-Instruct\"}",
                        MediaType.APPLICATION_JSON
                ));

        LlmHealthResponse health = service.checkHealth();

        assertTrue(health.isHealthy());
        assertEquals("Qwen/Qwen2.5-3B-Instruct", health.getModel());
        assertTrue(service.isAvailable());
        mockServer.verify();
    }

    @Test
    void checkHealth_parsesExtendedGpuHealthPayload() {
        mockServer.expect(requestTo(BASE_URL + "/health"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(
                        "{\"status\":\"healthy\",\"model\":\"Qwen2.5-3B-Instruct\",\"gpu\":\"Tesla T4\",\"gpu_memory_used_gb\":3.28}",
                        MediaType.APPLICATION_JSON
                ));

        LlmHealthResponse health = service.checkHealth();

        assertTrue(health.isHealthy());
        assertEquals("Tesla T4", health.getGpu());
        assertEquals(3.28, health.getGpuMemoryUsedGb());
        mockServer.verify();
    }

    @Test
    void generateAnswer_sendsApiKeyHeaderAndSnakeCaseMaxNewTokens() {
        mockServer.expect(requestTo(BASE_URL + "/generate"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-API-KEY", SECRET_KEY))
                .andExpect(jsonPath("$.question").value("How should farmers select maize seeds?"))
                .andExpect(jsonPath("$.context").value("Maize seed selection depends on climate and soil."))
                .andExpect(jsonPath("$.max_new_tokens").value(512))
                .andRespond(withSuccess(
                        "{\"success\":true,\"model\":\"Qwen2.5-3B-Instruct\",\"answer\":\"Consider local climate and soil.\"}",
                        MediaType.APPLICATION_JSON
                ));

        LlmResponse response = service.generateAnswer(
                "How should farmers select maize seeds?",
                "Maize seed selection depends on climate and soil.",
                900 // verifies clamping to 512 to match Colab FastAPI le=512
        );

        assertTrue(response.isSuccess());
        assertEquals("Qwen2.5-3B-Instruct", response.getModel());
        assertEquals("Consider local climate and soil.", response.getAnswer());
        mockServer.verify();
    }

    @Test
    void generateAnswer_rejectsEmptyQuestionWithBadRequest() {
        LlmServiceException ex = assertThrows(
                LlmServiceException.class,
                () -> service.generateAnswer("   ", "Some agricultural context")
        );

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertEquals("EMPTY_QUESTION", ex.getErrorCode());
    }

    @Test
    void generateAnswer_returnsVerifiedUnavailableMessageWhenContextIsEmpty() {
        LlmResponse response = service.generateAnswer("Which maize seed should I plant?", "  ");

        assertTrue(response.isSuccess());
        assertEquals(LlmInferenceService.EMPTY_CONTEXT_MESSAGE, response.getAnswer());
    }

    @Test
    void generateAnswer_handles401WithoutExposingApiKey() {
        mockServer.expect(requestTo(BASE_URL + "/generate"))
                .andRespond(withUnauthorizedRequest());

        LlmServiceException ex = assertThrows(
                LlmServiceException.class,
                () -> service.generateAnswer("Question", "Context")
        );

        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatus());
        assertEquals("LLM_AUTH_ERROR", ex.getErrorCode());
        assertFalse(ex.getMessage().contains(SECRET_KEY));
        mockServer.verify();
    }

    @Test
    void generateAnswer_handlesCloudflareTunnelUnavailable502() {
        mockServer.expect(requestTo(BASE_URL + "/generate"))
                .andRespond(withBadGateway());

        LlmServiceException ex = assertThrows(
                LlmServiceException.class,
                () -> service.generateAnswer("Question", "Context")
        );

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
        assertEquals("LLM_TUNNEL_UNAVAILABLE", ex.getErrorCode());
        mockServer.verify();
    }

    @Test
    void generateAnswer_handlesReadTimeout() {
        mockServer.expect(requestTo(BASE_URL + "/generate"))
                .andRespond(request -> {
                    throw new ResourceAccessException("I/O error", new SocketTimeoutException("Read timed out"));
                });

        LlmServiceException ex = assertThrows(
                LlmServiceException.class,
                () -> service.generateAnswer("Question", "Context")
        );

        assertEquals(HttpStatus.GATEWAY_TIMEOUT, ex.getStatus());
        assertEquals("LLM_READ_TIMEOUT", ex.getErrorCode());
    }

    @Test
    void generateAnswer_handlesConnectionFailureWhenColabOffline() {
        mockServer.expect(requestTo(BASE_URL + "/generate"))
                .andRespond(request -> {
                    throw new ResourceAccessException("Connection refused", new ConnectException("Connection refused"));
                });

        LlmServiceException ex = assertThrows(
                LlmServiceException.class,
                () -> service.generateAnswer("Question", "Context")
        );

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
        assertEquals("LLM_CONNECTION_FAILED", ex.getErrorCode());
    }

    @Test
    void generateAnswer_handlesInvalidResponsePayload() {
        mockServer.expect(requestTo(BASE_URL + "/generate"))
                .andRespond(withSuccess(
                        "{\"success\":false,\"model\":\"Qwen2.5-3B-Instruct\",\"answer\":\"\"}",
                        MediaType.APPLICATION_JSON
                ));

        LlmServiceException ex = assertThrows(
                LlmServiceException.class,
                () -> service.generateAnswer("Question", "Context")
        );

        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatus());
        assertEquals("LLM_INVALID_RESPONSE", ex.getErrorCode());
        mockServer.verify();
    }
}
