package net.innoventa.central.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.innoventa.central.domain.AiProvider;
import net.innoventa.central.domain.AiProviderConfiguration;
import net.innoventa.central.dto.ConverseRequest;
import net.innoventa.central.dto.ConverseResponse;
import net.innoventa.central.exception.AiGatewayException;
import org.springframework.boot.web.client.ClientHttpRequestFactories;
import org.springframework.boot.web.client.ClientHttpRequestFactorySettings;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * The one place that actually talks to an AI provider — everything else in this package is request/
 * response shaping. Deliberately stateless: no conversation persistence here, the caller (Moneta/BE
 * today) holds the growing message array and resends it whole each turn, per {@link ConverseRequest}'s
 * doc. Which provider, model, and API key are in play is read fresh from the database on every call
 * (see {@link AiProviderConfigurationService}) rather than baked into a startup-bound bean, so an
 * admin flipping providers or rotating a key via {@code /api/admin/ai/providers} takes effect on the
 * very next request — no restart.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AiGatewayService {

    private final AiProviderConfigurationService aiProviderConfigurationService;
    private final List<AiProviderAdapter> providerAdapters;
    private final RestClient.Builder restClientBuilder;
    private final ObjectMapper objectMapper;

    /**
     * The autoconfigured {@code RestClient.Builder} has no timeout of its own — a hung provider (or
     * a malformed {@code apiUrl} pointing at something that accepts-but-never-responds) would
     * otherwise block the calling thread forever, and enough of those can exhaust the whole server's
     * thread pool. Generous but finite: providers can legitimately take a while to finish a
     * multi-tool-call response, so this isn't tuned down to "typical API" numbers.
     */
    private final ClientHttpRequestFactory requestFactory = ClientHttpRequestFactories.get(
        ClientHttpRequestFactorySettings.DEFAULTS
            .withConnectTimeout(Duration.ofSeconds(10))
            .withReadTimeout(Duration.ofSeconds(60))
    );

    @SuppressWarnings("unchecked")
    public ConverseResponse converse(ConverseRequest request) {
        AiProviderConfiguration configuration = aiProviderConfigurationService.getActiveConfigurationOrThrow(request.application());

        if (configuration.getApiKey() == null || configuration.getApiKey().isBlank()) {
            throw new AiGatewayException(
                "The active AI provider (" + configuration.getProvider() + ") has no API key set — "
                    + "configure one via PUT /api/admin/ai/providers/" + configuration.getId());
        }

        AiProviderAdapter adapter = adapterFor(configuration.getProvider());
        String apiUrl = configuration.getApiUrl() != null && !configuration.getApiUrl().isBlank()
            ? configuration.getApiUrl()
            : adapter.defaultApiUrl();

        log.debug("AI converse: application={}, provider={}, model={}, messageCount={}, toolCount={}",
            request.application(), configuration.getProvider(), configuration.getModel(), request.messages().size(),
            request.tools() == null ? 0 : request.tools().size());

        Map<String, Object> rawResponse;
        try {
            rawResponse = restClientBuilder.requestFactory(requestFactory).build().post()
                .uri(apiUrl)
                .headers(headers -> headers.addAll(adapter.headers(configuration)))
                .body(adapter.buildRequestBody(request, configuration))
                .retrieve()
                .body(Map.class);
        } catch (RestClientResponseException exception) {
            log.warn("{} call failed ({}): {}", configuration.getProvider(), exception.getStatusCode(),
                exception.getResponseBodyAsString());
            throw new AiGatewayException(
                configuration.getProvider() + " request failed (" + exception.getStatusCode() + "): "
                    + extractProviderErrorMessage(exception.getResponseBodyAsString()),
                exception);
        } catch (RestClientException | IllegalArgumentException exception) {
            // No HTTP response at all: connection refused/timeout, DNS failure, or apiUrl isn't a
            // well-formed absolute URI (RestClient throws IllegalArgumentException synchronously
            // from .uri(...) in that case, not a RestClientException).
            log.warn("{} call failed (no response received, apiUrl='{}'): {}",
                configuration.getProvider(), apiUrl, exception.getMessage());
            throw new AiGatewayException(
                configuration.getProvider() + " is unreachable: " + exception.getMessage(), exception);
        }

        if (rawResponse == null) {
            throw new AiGatewayException(configuration.getProvider() + " API returned an empty response");
        }

        return adapter.parseResponse(rawResponse);
    }

    private AiProviderAdapter adapterFor(AiProvider provider) {
        return providerAdapters.stream()
            .filter(candidate -> candidate.provider() == provider)
            .findFirst()
            .orElseThrow(() -> new AiGatewayException("No adapter registered for provider " + provider));
    }

    /**
     * Both Anthropic and OpenAI shape their error responses as {@code {"error": {"message": "..."}}}
     * — pulling just that string out is what turns "here's a wall of raw JSON" into a sentence a user
     * can actually read in a toast. Falls back to a truncated raw body if the shape doesn't match
     * (an unrecognized provider, an HTML error page from a proxy, etc.) rather than failing to report
     * the failure at all.
     */
    @SuppressWarnings("unchecked")
    private String extractProviderErrorMessage(String responseBody) {
        if (responseBody == null || responseBody.isBlank()) {
            return "no response body";
        }

        try {
            Map<String, Object> parsed = objectMapper.readValue(responseBody, Map.class);
            if (parsed.get("error") instanceof Map<?, ?> errorBody && errorBody.get("message") instanceof String message) {
                return message;
            }
        } catch (Exception ignored) {
            // Not JSON, or not the {"error":{"message":...}} shape — fall through to the raw body below.
        }

        return responseBody.length() > 300 ? responseBody.substring(0, 300) + "…" : responseBody;
    }

}
