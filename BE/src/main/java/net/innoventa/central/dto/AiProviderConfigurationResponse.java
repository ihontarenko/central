package net.innoventa.central.dto;

import net.innoventa.central.domain.AiProvider;

import java.time.LocalDateTime;

/** {@code apiKey} itself is never returned — {@code hasApiKey} is all a caller needs to know it's set. */
public record AiProviderConfigurationResponse(
    String id,
    String application,
    AiProvider provider,
    String apiUrl,
    String model,
    int maxTokens,
    boolean active,
    boolean hasApiKey,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {
}
