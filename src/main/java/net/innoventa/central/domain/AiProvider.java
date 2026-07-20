package net.innoventa.central.domain;

/** Which upstream AI provider an {@link AiProviderConfiguration} row talks to — one {@link net.innoventa.central.service.AiProviderAdapter} per value. */
public enum AiProvider {
    ANTHROPIC,
    OPENAI
}
