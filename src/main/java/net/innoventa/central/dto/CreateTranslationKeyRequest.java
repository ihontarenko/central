package net.innoventa.central.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Step one of the editorial workflow: create a brand-new key with its English value. English is
 * always the default/fallback, so there is deliberately no language field here — creation always
 * writes {@code language = "en"} server-side.
 */
public record CreateTranslationKeyRequest(
    @NotBlank String application,
    @NotBlank String translationKey,
    @NotBlank String value
) {
}
