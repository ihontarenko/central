package net.innoventa.central.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.innoventa.central.dto.ConverseRequest;
import net.innoventa.central.dto.ConverseResponse;
import net.innoventa.central.exception.AiGatewayException;
import org.jmouse.ai.jpa.JpaProviderSettingsSource;
import org.jmouse.ai.provider.ChatModel;
import org.jmouse.ai.provider.ChatRequest;
import org.jmouse.ai.provider.ChatResponse;
import org.jmouse.ai.provider.ProviderException;
import org.jmouse.ai.provider.ProviderSettings;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * What Central is now: a lookup, a {@code ChatModel} call, and a mapping at the wire's edge.
 *
 * <p><strong>Everything that used to be here belongs to {@code jmouse-ai-provider}.</strong> The
 * request shaping per provider, the timeouts, the error extraction, both adapters and the
 * {@code RestClient} — gone, and with them the reason a product had to come through this service at
 * all. Any product may reach a provider directly with the same interface now. <em>The gateway became
 * optional, which was the point of not depending on it.</em>
 *
 * <p>⚠️ <strong>The HTTP contract has not moved by a byte.</strong> Moneta is a live consumer of
 * {@code /api/ai/converse} and adopts nothing here, so {@link ConverseRequest} and
 * {@link ConverseResponse} stay exactly as they were and become a thin mapping to and from
 * {@link ChatRequest} / {@link ChatResponse}. Read {@link #respond} with that in mind: it is not a
 * shape somebody preferred, it is a shape somebody depends on.
 *
 * <p>⚠️ One conversion is worth naming. {@code stopReason} used to be whatever string the provider
 * sent; it is now normalised through {@code StopReason} and written back in its wire spelling. For
 * Anthropic that is the same string it always was. For OpenAI, {@code "stop"} and {@code "tool_calls"}
 * now arrive as {@code "end_turn"} and {@code "tool_use"} — which is the <em>point</em> of the
 * normalisation, and is a behaviour change for any consumer that was switching on OpenAI's spelling.
 * Moneta switches on Anthropic's.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AiGatewayService {

    private final ProviderSettingsLookup    settingsLookup;
    private final CurrentProviderSettings   currentSettings;
    private final Map<String, ChatModel>    modelsByProvider;

    public ConverseResponse converse(ConverseRequest request) {
        ProviderSettings settings = settingsFor(request.application());
        ChatModel        model    = modelFor(settings);

        log.debug("AI converse: application={}, provider={}, model={}, messageCount={}, toolCount={}",
                request.application(), settings.providerName(), settings.model(),
                request.messages().size(), request.tools() == null ? 0 : request.tools().size());

        try {
            return respond(currentSettings.using(settings, () -> model.converse(chatRequestOf(request))));
        } catch (ProviderException failed) {
            // Translated rather than propagated: `/api/ai/converse` has always answered with this
            // service's own error shape, and a consumer that started seeing a different one would read
            // it as Central being broken rather than the provider being unreachable.
            throw new AiGatewayException(failed.getMessage(), failed);
        }
    }

    /**
     * Which settings are in force for the asking application.
     *
     * <p>Reached through the library's own source rather than a query written again here, so that the
     * two refusals it makes — no active row, and more than one — are the same sentences wherever a
     * product reads its settings from.
     */
    private ProviderSettings settingsFor(String application) {
        try {
            return settingsLookup.forApplication(application).settings();
        } catch (ProviderException unconfigured) {
            throw new AiGatewayException(unconfigured.getMessage()
                    + " Configure one via POST /api/admin/ai/providers, then "
                    + "POST /api/admin/ai/providers/{id}/activate.", unconfigured);
        }
    }

    private ChatModel modelFor(ProviderSettings settings) {
        ChatModel model = modelsByProvider.get(settings.providerName());

        if (model != null) {
            return model;
        }

        throw new AiGatewayException(
                "The configuration for this application names the provider '" + settings.providerName()
                + "', and this service has no model for it. Available: "
                + modelsByProvider.keySet().stream().sorted().toList() + ".");
    }

    private ChatRequest chatRequestOf(ConverseRequest request) {
        return new ChatRequest(request.system(), request.messages(), request.tools());
    }

    private ConverseResponse respond(ChatResponse answer) {
        return new ConverseResponse(
                answer.stopReason().wireName(),
                answer.content(),
                new ConverseResponse.UsageInfo(
                        answer.usage().inputTokens(), answer.usage().outputTokens()));
    }

    /**
     * A per-application settings source, built where the application is known.
     *
     * <p>Its own type rather than a lambda in a configuration class, because {@link JpaProviderSettingsSource}
     * takes the application in its constructor — the library's shape is <em>one source, one
     * application</em>, which is right for every product except the one whose whole job is serving
     * several. This is that difference, named.
     */
    public interface ProviderSettingsLookup {

        JpaProviderSettingsSource forApplication(String application);
    }

    /** Provider names this service can serve, for a refusal that says what it does have. */
    public List<String> availableProviders() {
        return modelsByProvider.keySet().stream().sorted().toList();
    }
}
