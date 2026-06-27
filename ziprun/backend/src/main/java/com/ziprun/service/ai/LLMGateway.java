package com.ziprun.service.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import java.util.List;
import java.util.Map;

/**
 * Handles the provider-specific HTTP wire format for Gemini Flash,
 * Groq, and Ollama. Returns the raw text content of the model's
 * response as a String.
 */
@Component
public class LLMGateway {

    private static final Logger logger = LoggerFactory.getLogger(LLMGateway.class);

    @Value("${llm.provider}")
    private String provider;

    @Value("${llm.api-key}")
    private String apiKey;

    @Value("${llm.model}")
    private String model;

    @Value("${llm.base-url}")
    private String baseUrl;

    private final RestClient http = RestClient.create();

    /**
     * Sends prompt to the configured LLM and returns the raw text
     * response. Throws RuntimeException on HTTP error or unparseable
     * response — caller is responsible for fallback handling.
     */
    public String callLLM(String prompt) {
        logger.info("[LLM Gateway] Initiating call to LLM Provider: '{}' | Initial Model Config: '{}'", provider, model);
        logger.debug("[LLM Gateway] Prompt preview (first 150 chars): {}...", prompt.substring(0, Math.min(prompt.length(), 150)).replace("\n", " "));

        if (apiKey == null || apiKey.isBlank() || apiKey.contains("mock_key")) {
            logger.error("[LLM Gateway] API Key not configured or mock key detected! Aborting HTTP request to trigger fallback.");
            throw new RuntimeException("LLM API Key not configured or mock key detected. Invoking fallback mechanism.");
        }

        return switch (provider.toLowerCase()) {
            case "gemini" -> callGeminiWithMultiVersionFallback(prompt);
            case "groq"   -> callOpenAICompatible(prompt, baseUrl + "/openai/v1/chat/completions");
            case "ollama" -> callOpenAICompatible(prompt, baseUrl + "/v1/chat/completions");
            default      -> {
                logger.error("[LLM Gateway] Unknown provider configured: {}", provider);
                throw new IllegalStateException("Unknown provider: " + provider);
            }
        };
    }

    /**
     * Ultra-robust automated multi-version and multi-model fallback sequence.
     * Tests across both Google Gemini v1 and v1beta API endpoints and explores
     * production, experimental, and legacy model strings to guarantee an HTTP 200 OK.
     */
    private String callGeminiWithMultiVersionFallback(String prompt) {
        // Pairs of { apiVersion, modelString }
        List<String[]> endpointCandidates = List.of(

                // ==========================
                // Gemini 2.5
                // ==========================
//                new String[]{"v1beta", "gemini-2.5-flash"},
//                new String[]{"v1",     "gemini-2.5-flash"},

                new String[]{"v1beta", "gemini-2.5-flash-lite"},
                new String[]{"v1",     "gemini-2.5-flash-lite"},

                new String[]{"v1beta", "gemini-2.5-pro"},
                new String[]{"v1",     "gemini-2.5-pro"},

                new String[]{"v1beta", "gemini-2.5-pro-preview"},
                new String[]{"v1",     "gemini-2.5-pro-preview"},

                // ==========================
                // Gemini 3
                // ==========================
                new String[]{"v1beta", "gemini-3-flash"},
                new String[]{"v1",     "gemini-3-flash"},

                new String[]{"v1beta", "gemini-3-flash-lite"},
                new String[]{"v1",     "gemini-3-flash-lite"},

                new String[]{"v1beta", "gemini-3-pro"},
                new String[]{"v1",     "gemini-3-pro"},

                // ==========================
                // Gemini 3.1
                // ==========================
                new String[]{"v1beta", "gemini-3.1-flash"},
                new String[]{"v1",     "gemini-3.1-flash"},

                new String[]{"v1beta", "gemini-3.1-flash-lite"},
                new String[]{"v1",     "gemini-3.1-flash-lite"},

                new String[]{"v1beta", "gemini-3.1-pro"},
                new String[]{"v1",     "gemini-3.1-pro"},

                // ==========================
                // Gemini 3.5
                // ==========================
                new String[]{"v1beta", "gemini-3.5-flash"},
                new String[]{"v1",     "gemini-3.5-flash"},

                new String[]{"v1beta", "gemini-3.5-flash-lite"},
                new String[]{"v1",     "gemini-3.5-flash-lite"},

                new String[]{"v1beta", "gemini-3.5-pro"},
                new String[]{"v1",     "gemini-3.5-pro"},

                // ==========================
                // Legacy Gemini 2.x
                // ==========================
                new String[]{"v1beta", "gemini-2.0-flash"},
                new String[]{"v1",     "gemini-2.0-flash"},

                new String[]{"v1beta", "gemini-2.0-flash-lite"},
                new String[]{"v1",     "gemini-2.0-flash-lite"},

                new String[]{"v1beta", "gemini-2.0-pro"},
                new String[]{"v1",     "gemini-2.0-pro"},

                // ==========================
                // Experimental
                // ==========================
                new String[]{"v1beta", "gemini-exp"},
                new String[]{"v1beta", "gemini-pro"},
                new String[]{"v1beta", "gemini-pro-latest"},
                new String[]{"v1beta", "gemini-flash-latest"},
                new String[]{"v1beta", "gemini-2.5-flash-latest"},
                new String[]{"v1beta", "gemini-2.5-pro-latest"},
                new String[]{"v1beta", "gemini-3-flash-latest"},
                new String[]{"v1beta", "gemini-3.5-flash-latest"}
        );

        Exception lastException = null;

        for (String[] candidate : endpointCandidates) {
            String apiVersion = candidate[0];
            String modelString = candidate[1];
            try {
                logger.info("[LLM Gateway - Gemini] Attempting execution with API Version: '{}' | Model String: '{}'...", apiVersion, modelString);
                String result = executeGeminiRequest(prompt, apiVersion, modelString);
                logger.info("[LLM Gateway - Gemini] SUCCESS! Endpoint '/{}/models/{}:generateContent' returned HTTP 200 OK.", apiVersion, modelString);
                return result;
            } catch (HttpClientErrorException.NotFound e) {
                logger.warn("[LLM Gateway - Gemini] Endpoint '/{}/models/{}' returned 404 Not Found. Automated recovery active -> trying next candidate...", apiVersion, modelString);
                lastException = e;
            } catch (Exception e) {
                logger.warn("[LLM Gateway - Gemini] Endpoint '/{}/models/{}' encountered error: {}. Automated recovery active -> trying next candidate...", apiVersion, modelString, e.getMessage());
                lastException = e;
            }
        }

        logger.error("[LLM Gateway - Gemini] All Gemini multi-version and multi-model candidates failed to execute successfully. Throwing exception to trigger RuleBased fallback.", lastException);
        throw new RuntimeException("Gemini network calls failed across all API versions and model candidates", lastException);
    }

    private String executeGeminiRequest(String prompt, String apiVersion, String modelString) {
        var url  = baseUrl
                + "/" + apiVersion + "/models/" + modelString
                + ":generateContent?key=" + apiKey;

        logger.debug("[LLM Gateway - Gemini] Sending POST request to endpoint: {}/{}/models/{}:generateContent", baseUrl, apiVersion, modelString);

        var body = Map.of("contents", List.of(
                Map.of("parts", List.of(
                        Map.of("text", prompt)))));

        var resp = http.post().uri(url)
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .body(body).retrieve().body(Map.class);

        try {
            var candidates = (List<?>) resp.get("candidates");
            var content    = (Map<?,?>)((Map<?,?>) candidates.get(0)).get("content");
            var parts      = (List<?>) content.get("parts");
            String extractedText = (String)((Map<?,?>) parts.get(0)).get("text");

            logger.debug("[LLM Gateway - Gemini] Extracted Text: {}", extractedText);
            return extractedText;
        } catch (Exception e) {
            throw new RuntimeException("Gemini response parsing failed for endpoint " + apiVersion + "/" + modelString, e);
        }
    }

    private String callOpenAICompatible(String prompt, String url) {
        logger.info("[LLM Gateway - OpenAI Compatible] Sending POST request to URL: {}", url);
        var body = Map.of(
                "model",    model,
                "messages", List.of(Map.of(
                        "role",    "user",
                        "content", prompt)));

        try {
            var resp = http.post().uri(url)
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .header("Authorization", "Bearer " + apiKey)
                    .body(body).retrieve().body(Map.class);

            logger.info("[LLM Gateway - OpenAI Compatible] Successfully received HTTP 200 OK.");

            var choices = (List<?>) resp.get("choices");
            var message = (Map<?,?>)((Map<?,?>) choices.get(0)).get("message");
            String extractedText = (String) message.get("content");

            logger.info("[LLM Gateway - OpenAI Compatible] Successfully extracted raw response text.");
            return extractedText;
        } catch (Exception e) {
            logger.error("[LLM Gateway - OpenAI Compatible] HTTP request or response parsing failed! Error: {}", e.getMessage(), e);
            throw new RuntimeException("LLM response parse or network call failed", e);
        }
    }
}
