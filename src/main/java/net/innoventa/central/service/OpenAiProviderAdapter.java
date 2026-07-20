package net.innoventa.central.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import net.innoventa.central.domain.AiProvider;
import net.innoventa.central.domain.AiProviderConfiguration;
import net.innoventa.central.dto.ConverseRequest;
import net.innoventa.central.dto.ConverseResponse;
import net.innoventa.central.exception.AiGatewayException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The Chat Completions API (https://platform.openai.com/docs/api-reference/chat) — shaped
 * differently enough from Anthropic's Messages API that this adapter earns its keep: {@code system}
 * is a message in the array rather than a top-level field, tool definitions nest under
 * {@code function}, and the answer lives at {@code choices[0].message} rather than a top-level
 * {@code content} array. Text-only conversations round-trip fully; {@code tool_use}/
 * {@code tool_result} normalization is implemented below but not yet exercised end-to-end against a
 * real tool-calling loop (Moneta's is still being built) — treat it as a first pass, revisit once
 * that loop exists and can be tested against both providers side by side.
 */
@Component
@RequiredArgsConstructor
public class OpenAiProviderAdapter implements AiProviderAdapter {

    private final ObjectMapper objectMapper;

    @Override
    public AiProvider provider() {
        return AiProvider.OPENAI;
    }

    @Override
    public String defaultApiUrl() {
        return "https://api.openai.com/v1/chat/completions";
    }

    @Override
    public HttpHeaders headers(AiProviderConfiguration configuration) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(configuration.getApiKey());
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    @Override
    public Map<String, Object> buildRequestBody(ConverseRequest request, AiProviderConfiguration configuration) {
        List<Map<String, Object>> messages = new ArrayList<>();
        if (request.system() != null && !request.system().isBlank()) {
            messages.add(Map.of("role", "system", "content", request.system()));
        }
        messages.addAll(request.messages());

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", configuration.getModel());
        body.put("max_tokens", configuration.getMaxTokens());
        body.put("messages", messages);

        if (request.tools() != null && !request.tools().isEmpty()) {
            body.put("tools", request.tools().stream().map(this::toOpenAiTool).toList());
        }

        return body;
    }

    /** Anthropic tool shape {@code {name, description, input_schema}} → OpenAI's {@code {type:"function", function:{...}}}. */
    private Map<String, Object> toOpenAiTool(Map<String, Object> anthropicShapedTool) {
        Map<String, Object> function = new LinkedHashMap<>();
        function.put("name", anthropicShapedTool.get("name"));
        function.put("description", anthropicShapedTool.get("description"));
        function.put("parameters", anthropicShapedTool.get("input_schema"));

        return Map.of("type", "function", "function", function);
    }

    @Override
    @SuppressWarnings("unchecked")
    public ConverseResponse parseResponse(Map<String, Object> rawResponse) {
        List<Map<String, Object>> choices = (List<Map<String, Object>>) rawResponse.get("choices");
        if (choices == null || choices.isEmpty()) {
            throw new AiGatewayException("OpenAI response contained no choices");
        }

        Map<String, Object> choice = choices.get(0);
        Map<String, Object> message = (Map<String, Object>) choice.get("message");
        String finishReason = (String) choice.get("finish_reason");

        List<Map<String, Object>> content = new ArrayList<>();
        Object textContent = message.get("content");
        if (textContent instanceof String text && !text.isBlank()) {
            content.add(Map.of("type", "text", "text", text));
        }

        List<Map<String, Object>> toolCalls = (List<Map<String, Object>>) message.get("tool_calls");
        if (toolCalls != null) {
            for (Map<String, Object> toolCall : toolCalls) {
                Map<String, Object> function = (Map<String, Object>) toolCall.get("function");
                content.add(Map.of(
                    "type", "tool_use",
                    "id", toolCall.get("id"),
                    "name", function.get("name"),
                    "input", parseArguments((String) function.get("arguments"))
                ));
            }
        }

        String stopReason = switch (finishReason == null ? "" : finishReason) {
            case "stop" -> "end_turn";
            case "tool_calls" -> "tool_use";
            case "length" -> "max_tokens";
            default -> finishReason;
        };

        Map<String, Object> usage = (Map<String, Object>) rawResponse.getOrDefault("usage", Map.of());
        int inputTokens = ((Number) usage.getOrDefault("prompt_tokens", 0)).intValue();
        int outputTokens = ((Number) usage.getOrDefault("completion_tokens", 0)).intValue();

        return new ConverseResponse(stopReason, content, new ConverseResponse.UsageInfo(inputTokens, outputTokens));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseArguments(String argumentsJson) {
        if (argumentsJson == null || argumentsJson.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(argumentsJson, Map.class);
        } catch (Exception exception) {
            throw new AiGatewayException("Failed to parse OpenAI tool_call arguments as JSON: " + argumentsJson, exception);
        }
    }

}
