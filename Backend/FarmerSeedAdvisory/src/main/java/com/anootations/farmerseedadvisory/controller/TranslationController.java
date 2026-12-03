package com.anootations.farmerseedadvisory.controller;

import com.anootations.farmerseedadvisory.service.LlmService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * POST /api/translate
 *
 * Translates an agricultural advisory text into the requested language
 * using the Colab LLM.  Returns the original text as fallback if the
 * LLM is unavailable, so the PDF still works offline.
 *
 * Request body (JSON):
 * {
 *   "text":     "... English advisory text ...",
 *   "language": "te"   // "hi" | "ta" | "te" | "en"
 * }
 *
 * Response (JSON):
 * { "translated": "...", "language": "te", "llmUsed": true }
 */
@RestController
@RequestMapping("/api/translate")
public class TranslationController {

    private static final Logger log = LoggerFactory.getLogger(TranslationController.class);
    private static final int MAX_TOKENS = 500;

    private final LlmService llmService;

    public TranslationController(LlmService llmService) {
        this.llmService = llmService;
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> translate(@RequestBody Map<String, String> body) {
        String text     = body.getOrDefault("text", "").trim();
        String language = body.getOrDefault("language", "en").trim();

        if (text.isBlank() || "en".equalsIgnoreCase(language)) {
            return ResponseEntity.ok(Map.of(
                    "translated", text,
                    "language",   language,
                    "llmUsed",    false));
        }

        String langName = switch (language) {
            case "hi" -> "Hindi (हिन्दी)";
            case "ta" -> "Tamil (தமிழ்)";
            case "te" -> "Telugu (తెలుగు)";
            default   -> "English";
        };

        String question = "Translate the following agricultural advisory text into "
                + langName + ". "
                + "Keep all variety names, numbers, and technical terms in English. "
                + "Return ONLY the translated text, nothing else.\n\n"
                + text;

        try {
            String translated = llmService.generate(question, "", MAX_TOKENS);
            if (translated != null && !translated.isBlank()) {
                log.info("Translation to {} succeeded ({} chars)", language, translated.length());
                return ResponseEntity.ok(Map.of(
                        "translated", translated.trim(),
                        "language",   language,
                        "llmUsed",    true));
            }
        } catch (Exception e) {
            log.warn("Translation LLM call failed: {}", e.getMessage());
        }

        // Fallback: return the original English text
        return ResponseEntity.ok(Map.of(
                "translated", text,
                "language",   language,
                "llmUsed",    false));
    }
}
