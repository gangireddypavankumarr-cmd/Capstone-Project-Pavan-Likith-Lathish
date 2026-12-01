package com.anootations.farmerseedadvisory.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

/**
 * Configuration for the external Google Colab Qwen LLM inference service
 * exposed through Cloudflare Tunnel.
 */
@Configuration
public class LlmClientConfig {

    @Value("${colab.llm.base-url:}")
    private String baseUrl;

    @Value("${colab.llm.api-key:}")
    private String apiKey;

    @Value("${colab.llm.connect-timeout:15000}")
    private int connectTimeout;

    @Value("${colab.llm.read-timeout:180000}")
    private int readTimeout;

    @Value("${colab.llm.max-new-tokens:350}")
    private int maxNewTokens;

    @Value("${colab.llm.model-name:Qwen2.5-3B-Instruct}")
    private String defaultModelName;

    @Bean(name = "colabLlmRestTemplate")
    public RestTemplate colabLlmRestTemplate() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Math.max(1000, connectTimeout));
        requestFactory.setReadTimeout(Math.max(5000, readTimeout));
        return new RestTemplate(requestFactory);
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public String getNormalizedBaseUrl() {
        if (baseUrl == null) {
            return "";
        }
        String trimmed = baseUrl.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }

    public String getApiKey() {
        return apiKey;
    }

    public int getConnectTimeout() {
        return connectTimeout;
    }

    public int getReadTimeout() {
        return readTimeout;
    }

    public int getMaxNewTokens() {
        return maxNewTokens;
    }

    public String getDefaultModelName() {
        return defaultModelName;
    }

    public boolean isBaseUrlConfigured() {
        String normalized = getNormalizedBaseUrl();
        return !normalized.isBlank()
                && (normalized.startsWith("http://") || normalized.startsWith("https://"));
    }

    public boolean isApiKeyConfigured() {
        if (apiKey == null) {
            return false;
        }
        String trimmed = apiKey.trim();
        return !trimmed.isBlank()
                && !trimmed.contains("YOUR_")
                && !(trimmed.startsWith("<") && trimmed.endsWith(">"));
    }

    public boolean isConfigured() {
        return isBaseUrlConfigured() && isApiKeyConfigured();
    }
}
