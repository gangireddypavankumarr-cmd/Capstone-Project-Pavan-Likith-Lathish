package com.anootations.farmerseedadvisory.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Request DTO for direct external LLM verification via LlmTestController.
 */
public class LlmTestRequest {

    private String question;
    private String context;

    @JsonProperty("max_new_tokens")
    private Integer maxNewTokens;

    public String getQuestion() {
        return question;
    }

    public void setQuestion(String question) {
        this.question = question;
    }

    public String getContext() {
        return context;
    }

    public void setContext(String context) {
        this.context = context;
    }

    public Integer getMaxNewTokens() {
        return maxNewTokens;
    }

    public void setMaxNewTokens(Integer maxNewTokens) {
        this.maxNewTokens = maxNewTokens;
    }
}
