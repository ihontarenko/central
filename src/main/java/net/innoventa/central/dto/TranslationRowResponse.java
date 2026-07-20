package net.innoventa.central.dto;

/**
 * A single (application, translationKey, language) row, returned where an edit targets exactly one
 * language rather than a whole key.
 */
public record TranslationRowResponse(
    String application,
    String translationKey,
    String language,
    String value
) {
}
