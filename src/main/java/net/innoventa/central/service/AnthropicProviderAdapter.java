package net.innoventa.central.service;

import net.innoventa.central.domain.AiProvider;
import net.innoventa.central.domain.AiProviderConfiguration;
import net.innoventa.central.dto.ConverseRequest;
import net.innoventa.central.dto.ConverseResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The Messages API (https://docs.anthropic.com/en/api/messages) — the shape ConverseRequest /
 * ConverseResponse already mirror natively (see those classes' docs), so this adapter is the
 * closest thing to a pass-through.
 */
@Component
public class AnthropicProviderAdapter implements AiProviderAdapter {

    private static final String ANTHROPIC_VERSION = "2023-06-01";

    @Override
    public AiProvider provider() {
        return AiProvider.ANTHROPIC;
    }

    @Override
    public String defaultApiUrl() {
        return "https://api.anthropic.com/v1/messages";
    }

    @Override
    public HttpHeaders headers(AiProviderConfiguration configuration) {
        HttpHeaders headers = new HttpHeaders();
        headers.add("x-api-key", configuration.getApiKey());
        headers.add("anthropic-version", ANTHROPIC_VERSION);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    @Override
    public Map<String, Object> buildRequestBody(ConverseRequest request, AiProviderConfiguration configuration) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", configuration.getModel());
        body.put("max_tokens", configuration.getMaxTokens());
        body.put("messages", request.messages());
        if (request.system() != null && !request.system().isBlank()) {
            body.put("system", request.system());
        }
        if (request.tools() != null && !request.tools().isEmpty()) {
            body.put("tools", request.tools());
        }
        return body;
    }

    @Override
    @SuppressWarnings("unchecked")
    public ConverseResponse parseResponse(Map<String, Object> rawResponse) {
        String stopReason = (String) rawResponse.get("stop_reason");
        List<Map<String, Object>> content = (List<Map<String, Object>>) rawResponse.get("content");
        Map<String, Object> usage = (Map<String, Object>) rawResponse.getOrDefault("usage", Map.of());

        int inputTokens = ((Number) usage.getOrDefault("input_tokens", 0)).intValue();
        int outputTokens = ((Number) usage.getOrDefault("output_tokens", 0)).intValue();

        return new ConverseResponse(stopReason, content, new ConverseResponse.UsageInfo(inputTokens, outputTokens));
    }

}
