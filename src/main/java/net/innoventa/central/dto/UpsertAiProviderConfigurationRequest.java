package net.innoventa.central.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import net.innoventa.central.domain.AiProvider;

/**
 * {@code apiKey} is optional: blank on create leaves the configuration unusable until a key is set
 * (AiGatewayService fails clearly at call time, per its blank-key guard); blank on update leaves the
 * previously-stored key untouched, so the admin console never has to redisplay — let alone
 * resubmit — a secret it was never given back after creation.
 * <p>
 * {@code application} mirrors {@code translations.application} — free text, not an enum, so a new
 * product joining the workspace is a new value here, not a code change. It's immutable after
 * creation (AiProviderConfigurationService#update never touches it): a configuration belongs to one
 * application for its whole life, same as a translation row does.
 */
public record UpsertAiProviderConfigurationRequest(
    @NotBlank String application,
    @NotNull AiProvider provider,
    String apiKey,
    String apiUrl,
    @NotBlank String model,
    @NotNull @Positive Integer maxTokens
) {
}
