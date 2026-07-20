package net.innoventa.central.service;

import net.innoventa.central.domain.AiProvider;
import net.innoventa.central.domain.AiProviderConfiguration;
import net.innoventa.central.dto.ConverseRequest;
import net.innoventa.central.dto.ConverseResponse;
import org.springframework.http.HttpHeaders;

import java.util.Map;

/**
 * One implementation per {@link AiProvider} — translates the canonical, Anthropic-shaped
 * {@link ConverseRequest}/{@link ConverseResponse} wire contract to and from that provider's own
 * request/response format, so callers (Moneta/BE today) write their tool-calling loop once and can
 * switch providers from the admin console (see AiProviderAdminController) without touching a line
 * of caller code.
 */
public interface AiProviderAdapter {

    AiProvider provider();

    String defaultApiUrl();

    HttpHeaders headers(AiProviderConfiguration configuration);

    Map<String, Object> buildRequestBody(ConverseRequest request, AiProviderConfiguration configuration);

    ConverseResponse parseResponse(Map<String, Object> rawResponse);

}
