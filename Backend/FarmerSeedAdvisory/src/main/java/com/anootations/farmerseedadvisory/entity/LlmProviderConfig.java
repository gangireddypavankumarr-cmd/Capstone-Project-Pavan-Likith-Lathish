package com.anootations.farmerseedadvisory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Persists the active external LLM provider endpoint (Cloudflare Quick Tunnel URL)
 * in MySQL so it survives Spring Boot application restarts.
 *
 * Uses a single-record configuration strategy (fixed ID = 1L and unique provider_name)
 * so new Colab registrations atomically replace the previous tunnel URL.
 * API keys and registration secrets are never stored in this table.
 */
@Entity
@Table(
        name = "llm_provider_config",
        indexes = {
                @Index(name = "idx_llm_provider_active", columnList = "active")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class LlmProviderConfig {

    public static final long ACTIVE_CONFIG_ID = 1L;
    public static final String PROVIDER_QWEN = "QWEN";

    @Id
    private Long id;

    @Column(name = "provider_name", nullable = false, unique = true, length = 50)
    private String providerName;

    @Column(name = "base_url", nullable = false, length = 500)
    private String baseUrl;

    @Column(name = "model_name", length = 150)
    private String modelName;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "registered_at", nullable = false)
    private LocalDateTime registeredAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.id == null) {
            this.id = ACTIVE_CONFIG_ID;
        }
        if (this.registeredAt == null) {
            this.registeredAt = now;
        }
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
