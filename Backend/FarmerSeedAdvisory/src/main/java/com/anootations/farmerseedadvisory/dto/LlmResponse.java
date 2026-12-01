package com.anootations.farmerseedadvisory.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Response payload returned by the external Colab FastAPI /generate endpoint.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class LlmResponse {

    private boolean success;
    private String model;
    private String answer;

    public LlmResponse() {
    }

    public LlmResponse(boolean success, String model, String answer) {
        this.success = success;
        this.model = model;
        this.answer = answer;
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public String getAnswer() {
        return answer;
    }

    public void setAnswer(String answer) {
        this.answer = answer;
    }
}
