package com.anootations.farmerseedadvisory.controller;

import com.anootations.farmerseedadvisory.dto.LlmHealthResponse;
import com.anootations.farmerseedadvisory.dto.LlmResponse;
import com.anootations.farmerseedadvisory.exception.GlobalExceptionHandler;
import com.anootations.farmerseedadvisory.exception.LlmServiceException;
import com.anootations.farmerseedadvisory.service.LlmInferenceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class LlmTestControllerTest {

    @Mock
    private LlmInferenceService llmInferenceService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        LlmTestController controller = new LlmTestController(llmInferenceService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void healthEndpoint_returnsExternalHealthStatus() throws Exception {
        LlmHealthResponse health = new LlmHealthResponse();
        health.setStatus("running");
        health.setModel("Qwen/Qwen2.5-3B-Instruct");

        when(llmInferenceService.checkHealth()).thenReturn(health);

        mockMvc.perform(get("/api/llm/health")
                        .principal(new TestingAuthenticationToken("farmer-uid-1", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("running"))
                .andExpect(jsonPath("$.model").value("Qwen/Qwen2.5-3B-Instruct"));
    }

    @Test
    void testEndpoint_returnsLlmAnswer() throws Exception {
        when(llmInferenceService.generateAnswer(
                "How should farmers select maize seeds?",
                "Maize seed selection depends on local climate and soil type.",
                350
        )).thenReturn(new LlmResponse(true, "Qwen2.5-3B-Instruct", "Consider local climate and soil type."));

        mockMvc.perform(post("/api/llm/test")
                        .principal(new TestingAuthenticationToken("farmer-uid-1", null))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "question": "How should farmers select maize seeds?",
                                  "context": "Maize seed selection depends on local climate and soil type.",
                                  "max_new_tokens": 350
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.model").value("Qwen2.5-3B-Instruct"))
                .andExpect(jsonPath("$.answer").value("Consider local climate and soil type."));
    }

    @Test
    void testEndpoint_mapsLlmServiceExceptionToStructuredJsonError() throws Exception {
        when(llmInferenceService.generateAnswer(any(), any(), any()))
                .thenThrow(new LlmServiceException(
                        HttpStatus.GATEWAY_TIMEOUT,
                        "LLM_READ_TIMEOUT",
                        "External LLM inference took too long to respond. Please try again."
                ));

        mockMvc.perform(post("/api/llm/test")
                        .principal(new TestingAuthenticationToken("farmer-uid-1", null))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "question": "Test question",
                                  "context": "Test context"
                                }
                                """))
                .andExpect(status().isGatewayTimeout())
                .andExpect(jsonPath("$.status").value(504))
                .andExpect(jsonPath("$.error").value("LLM_READ_TIMEOUT"))
                .andExpect(jsonPath("$.message").value("External LLM inference took too long to respond. Please try again."));
    }
}
