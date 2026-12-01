package com.anootations.farmerseedadvisory.repository;

import com.anootations.farmerseedadvisory.entity.LlmProviderConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Spring Data JPA repository for reading and persisting the active LLM provider
 * endpoint configuration in MySQL.
 */
@Repository
public interface LlmProviderRepository extends JpaRepository<LlmProviderConfig, Long> {

    Optional<LlmProviderConfig> findByProviderNameIgnoreCase(String providerName);

    Optional<LlmProviderConfig> findFirstByActiveTrueOrderByRegisteredAtDesc();
}
