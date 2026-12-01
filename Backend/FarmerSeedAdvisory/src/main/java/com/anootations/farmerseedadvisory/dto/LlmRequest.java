package com.anootations.farmerseedadvisory.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Request payload sent to the external Colab FastAPI /generate endpoint.
 */
public class LlmRequest {

    private String question;
    private String context;

    @JsonProperty("max_new_tokens")
    private int maxNewTokens;

    public LlmRequest() {
    }

    public LlmRequest(String question, String context, int maxNewTokens) {
        this.question = question;
        this.context = context;
        this.maxNewTokens = maxNewTokens;
    }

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

    public int getMaxNewTokens() {
        return maxNewTokens;
    }

    public void setMaxNewTokens(int maxNewTokens) {
        this.maxNewTokens = maxNewTokens;
    }
}
