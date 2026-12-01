package com.anootations.farmerseedadvisory.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Health check response payload returned by the external Colab FastAPI /health endpoint.
 * Supports both {"status": "running", "model": "..."} and extended GPU diagnostic payloads.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class LlmHealthResponse {

    private String status;
    private String model;
    private String gpu;

    @JsonProperty("gpu_memory_used_gb")
    private Double gpuMemoryUsedGb;

    public LlmHealthResponse() {
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public String getGpu() {
        return gpu;
    }

    public void setGpu(String gpu) {
        this.gpu = gpu;
    }

    public Double getGpuMemoryUsedGb() {
        return gpuMemoryUsedGb;
    }

    public void setGpuMemoryUsedGb(Double gpuMemoryUsedGb) {
        this.gpuMemoryUsedGb = gpuMemoryUsedGb;
    }

    public boolean isHealthy() {
        if (status == null) {
            return false;
        }
        String normalized = status.trim().toLowerCase();
        return "running".equals(normalized)
                || "healthy".equals(normalized)
                || "ok".equals(normalized);
    }
}
