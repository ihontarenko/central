package net.innoventa.central.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Step two of the editorial workflow: add a translation in any other language to a key that already
 * has its English value. {@code language} is free text (uk, pl, …) — not restricted to a fixed set —
 * but must not be {@code "en"}; that is what {@link CreateTranslationKeyRequest} is for.
 */
public record AddTranslationLanguageRequest(
    @NotBlank String language,
    @NotBlank String value
) {
}
