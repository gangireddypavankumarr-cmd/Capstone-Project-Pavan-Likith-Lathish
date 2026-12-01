package com.anootations.farmerseedadvisory.service;

import com.anootations.farmerseedadvisory.dto.MaizeRecommendationRequest;
import com.anootations.farmerseedadvisory.dto.RecommendationResponse;
import com.anootations.farmerseedadvisory.entity.CottonVariety;
import com.anootations.farmerseedadvisory.entity.MaizeVariety;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecommendationServiceRagLlmTest {

    @Mock
    private MetadataFilterService metadataFilterService;

    @Mock
    private LlmService llmService;

    private RecommendationService recommendationService;

    @BeforeEach
    void setUp() {
        recommendationService = new RecommendationService(metadataFilterService, llmService);
        ReflectionTestUtils.setField(recommendationService, "topK", 5);
    }

    @Test
    void recommendMaize_passesRetrievedContextToLlmAndEnrichesResponse() {
        MaizeVariety variety = new MaizeVariety();
        variety.setVarietyId("MZ001");
        variety.setVarietyName("DHM-117");
        variety.setCategory("Single Cross Hybrid");
        variety.setSeason("Kharif");
        variety.setMaturityDaysMin(95);
        variety.setMaturityDaysMax(100);
        variety.setYieldValue("65-70 q/ha");
        variety.setRecommendedRegions("Andhra Pradesh, Telangana");
        variety.setIrrigationCondition("Rainfed");
        variety.setDroughtTolerance("Good");
        variety.setSourceOrganization("ICAR-IIMR");

        MaizeRecommendationRequest request = new MaizeRecommendationRequest();
        request.setState("Andhra Pradesh");
        request.setSeason("Kharif");
        request.setIrrigation("Rainfed");
        request.setMaximumMaturityDays(110);

        when(metadataFilterService.filter("Andhra Pradesh", "Kharif", "Rainfed", 110))
                .thenReturn(List.of(variety));
        when(llmService.isAvailable()).thenReturn(true);
        when(llmService.getActiveModel()).thenReturn("Qwen2.5-3B-Instruct");
        when(llmService.generate(anyString(), anyString(), eq(512))).thenReturn("""
                ```json
                {
                  "recommendations": [
                    {
                      "varietyId": "MZ001",
                      "varietyName": "DHM-117",
                      "score": 0.93,
                      "suitability": "HIGH",
                      "reason": "Well suited for Kharif rainfed farming in Andhra Pradesh with good drought tolerance.",
                      "matchReasons": ["Matches Kharif season", "Good drought tolerance"],
                      "warnings": ["Verify certified seed availability"]
                    }
                  ],
                  "summary": "DHM-117 is recommended for Kharif rainfed cultivation in Andhra Pradesh.",
                  "warnings": ["Check soil moisture before sowing"]
                }
                ```
                """);

        RecommendationResponse response = recommendationService.recommend(request);

        ArgumentCaptor<String> questionCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> contextCaptor = ArgumentCaptor.forClass(String.class);
        verify(llmService).generate(questionCaptor.capture(), contextCaptor.capture(), eq(512));

        assertTrue(questionCaptor.getValue().contains("Andhra Pradesh"));
        assertTrue(contextCaptor.getValue().contains("MZ001"));
        assertTrue(contextCaptor.getValue().contains("DHM-117"));

        assertTrue(response.isLlmAvailable());
        assertEquals("Qwen2.5-3B-Instruct", response.getModelUsed());
        assertEquals(1, response.getRecommendations().size());
        assertEquals("65-70 q/ha", response.getRecommendations().get(0).getYieldRange());
        assertEquals("ICAR-IIMR", response.getRecommendations().get(0).getSourceOrganization());
    }

    @Test
    void recommendMaize_handlesEmptyRetrievalWithoutCallingLlm() {
        MaizeRecommendationRequest request = new MaizeRecommendationRequest();
        request.setState("UnknownState");

        when(metadataFilterService.filter(any(), any(), any(), anyInt()))
                .thenReturn(Collections.emptyList());

        RecommendationResponse response = recommendationService.recommend(request);

        verifyNoInteractions(llmService);
        assertFalse(response.isLlmAvailable());
        assertEquals(0, response.getCandidatesFound());
        assertTrue(response.getRecommendations().isEmpty());
    }

    @Test
    void recommendMaize_fallsBackToDeterministicScoringWhenLlmUnavailable() {
        MaizeVariety variety = new MaizeVariety();
        variety.setVarietyId("MZ002");
        variety.setVarietyName("DHM-121");
        variety.setSeason("Kharif");
        variety.setRecommendedRegions("Telangana");
        variety.setSourceOrganization("ICAR-IIMR");

        MaizeRecommendationRequest request = new MaizeRecommendationRequest();
        request.setState("Telangana");
        request.setSeason("Kharif");

        when(metadataFilterService.filter("Telangana", "Kharif", null, 0))
                .thenReturn(List.of(variety));
        when(llmService.isAvailable()).thenReturn(false);

        RecommendationResponse response = recommendationService.recommend(request);

        assertFalse(response.isLlmAvailable());
        assertEquals("metadata-scoring", response.getModelUsed());
        assertEquals(1, response.getRecommendations().size());
        assertEquals("MZ002", response.getRecommendations().get(0).getVarietyId());
    }

    @Test
    void recommendCotton_setsLlmAvailableTrueWhenLlmSucceeds() {
        CottonVariety variety = new CottonVariety();
        variety.setVarietyId("COT_001");
        variety.setVarietyName("Suraj");
        variety.setSeason("Kharif");
        variety.setRecommendedRegions("Maharashtra");
        variety.setSourceOrganization("ICAR-CICR");

        MaizeRecommendationRequest request = new MaizeRecommendationRequest();
        request.setState("Maharashtra");
        request.setSeason("Kharif");

        when(metadataFilterService.filterCotton("Maharashtra", "Kharif", null, 0))
                .thenReturn(List.of(variety));
        when(metadataFilterService.searchAndRankCotton(eq(request), anyList()))
                .thenReturn(List.of(variety));
        when(llmService.isAvailable()).thenReturn(true);
        when(llmService.getActiveModel()).thenReturn("Qwen2.5-3B-Instruct");
        when(llmService.generate(anyString(), anyString(), eq(512))).thenReturn("""
                {
                  "recommendations": [
                    {
                      "varietyId": "COT_001",
                      "varietyName": "Suraj",
                      "score": 0.90,
                      "suitability": "HIGH",
                      "reason": "Recommended for Maharashtra Kharif cultivation.",
                      "matchReasons": ["Maharashtra match"],
                      "warnings": ["Monitor for sucking pests"]
                    }
                  ],
                  "summary": "Suraj fits Maharashtra Kharif conditions.",
                  "warnings": ["Follow spacing guidelines"]
                }
                """);

        RecommendationResponse response = recommendationService.recommendCotton(request);

        assertTrue(response.isLlmAvailable());
        assertEquals("Qwen2.5-3B-Instruct", response.getModelUsed());
        assertEquals(1, response.getRecommendations().size());
    }

    @Test
    void recommendMaize_recoversCompletedItemsWhenLlmJsonTruncatesMidArray() {
        MaizeVariety v1 = new MaizeVariety();
        v1.setVarietyId("MZ001");
        v1.setVarietyName("DHM-117");
        v1.setYieldValue("65-70 q/ha");
        v1.setSourceOrganization("ICAR-IIMR");

        MaizeVariety v2 = new MaizeVariety();
        v2.setVarietyId("MZ002");
        v2.setVarietyName("DHM-121");
        v2.setYieldValue("60-65 q/ha");
        v2.setSourceOrganization("ICAR-IIMR");

        MaizeRecommendationRequest request = new MaizeRecommendationRequest();
        request.setState("Andhra Pradesh");
        request.setSeason("Kharif");

        when(metadataFilterService.filter("Andhra Pradesh", "Kharif", null, 0))
                .thenReturn(List.of(v1, v2));
        when(llmService.isAvailable()).thenReturn(true);
        when(llmService.getActiveModel()).thenReturn("Qwen/Qwen2.5-3B-Instruct");
        when(llmService.generate(anyString(), anyString(), eq(512))).thenReturn("""
                ```json
                {
                  "recommendations": [
                    {
                      "varietyId": "MZ001",
                      "varietyName": "DHM-117",
                      "score": 0.92,
                      "suitability": "HIGH",
                      "reason": "Suitable for Kharif in Andhra Pradesh.",
                      "matchReasons": ["Kharif match"],
                      "warnings": ["Check local stock"]
                    },
                    {
                      "varietyId": "MZ002",
                      "varietyName": "DHM-121",
                      "score": 0.87,
                      "suitability": "HIGH",
                      "reason": "Truncated next
                """);

        RecommendationResponse response = recommendationService.recommend(request);

        assertTrue(response.isLlmAvailable());
        assertEquals("Qwen/Qwen2.5-3B-Instruct", response.getModelUsed());
        assertEquals(1, response.getRecommendations().size());
        assertEquals("MZ001", response.getRecommendations().get(0).getVarietyId());
        assertEquals("65-70 q/ha", response.getRecommendations().get(0).getYieldRange());
    }
}
