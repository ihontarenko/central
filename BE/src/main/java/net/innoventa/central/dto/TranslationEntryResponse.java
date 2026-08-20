package net.innoventa.central.dto;

import java.util.Map;

/**
 * One distinct (application, translationKey) pair grouped with every language currently stored for
 * it — {@code values} keyed by language code (e.g. {@code {"en": "Accounts", "uk": "Рахунки"}}).
 */
public record TranslationEntryResponse(
    String application,
    String translationKey,
    Map<String, String> values
) {
}
