package com.anootations.farmerseedadvisory.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

/**
 * HTTP client configuration for the dynamic Qwen LLM broker.
 * Timeout values are externalized in application.properties.
 */
@Configuration
public class LlmHttpConfig {

    @Value("${llm.colab.connect-timeout:15000}")
    private int connectTimeout;

    @Value("${llm.colab.read-timeout:180000}")
    private int readTimeout;

    @Bean(name = "llmRestTemplate")
    public RestTemplate llmRestTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Math.max(1000, connectTimeout));
        factory.setReadTimeout(Math.max(5000, readTimeout));
        return new RestTemplate(factory);
    }
}
