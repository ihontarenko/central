package net.innoventa.central.domain;

import org.jmouse.ai.provider.AnthropicChatModel;
import org.jmouse.ai.provider.OpenAiChatModel;

import java.util.Arrays;
import java.util.Locale;

/**
 * Which provider a configuration names, as the administration API has always spelled it.
 *
 * <p><strong>Kept, and it is now a mapping rather than a model.</strong> The gateway logic left for
 * {@code jmouse-ai-provider}, which names its providers in lower case because that is what a settings
 * row and a properties file hold. The admin screens send {@code "ANTHROPIC"}, and changing that would
 * break a screen for no reason anybody asked for — so the enum survives as the one place the two
 * spellings meet.
 *
 * <p>⚠️ {@code gateway} is deliberately absent. It is a perfectly good {@code ChatModel} — it is how
 * <em>other</em> products reach this service — but a gateway configured to call a gateway is either a
 * loop or a second hop nobody meant, and offering it on this screen invites both.
 */
public enum AiProvider {

    ANTHROPIC(AnthropicChatModel.PROVIDER_NAME),
    OPENAI(OpenAiChatModel.PROVIDER_NAME);

    private final String libraryName;

    AiProvider(String libraryName) {
        this.libraryName = libraryName;
    }

    /** What a settings row holds, and what a {@code ChatModel} answers to. */
    public String libraryName() {
        return libraryName;
    }

    /**
     * The enum behind a stored name.
     *
     * @throws IllegalStateException naming what the row holds — a row this service cannot map is a
     *                               configuration screen that would silently show the wrong provider
     */
    public static AiProvider of(String libraryName) {
        String normalised = libraryName == null ? "" : libraryName.trim().toLowerCase(Locale.ROOT);

        return Arrays.stream(values())
                .filter(candidate -> candidate.libraryName.equals(normalised))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "A provider configuration names '" + libraryName + "', which this service does "
                        + "not administer. The rows it can show are "
                        + Arrays.stream(values()).map(AiProvider::libraryName).toList() + "."));
    }
}
