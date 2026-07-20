package net.innoventa.central.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;
import java.util.Map;

/**
 * A thin pass-through to Anthropic's Messages API tool-use shape — {@code messages} and
 * {@code tools} are opaque {@code Map}s rather than strongly-typed content-block classes on
 * purpose. Central never inspects or understands them; it only forwards them to Anthropic and
 * relays the response back, which is the whole point of the gateway (see PLAN.md's "AI Assistant
 * gateway" section) — over-modeling every Anthropic content-block variant here would just be
 * duplicate maintenance of a shape Central has no reason to interpret.
 * <p>
 * The calling product (Moneta, later Innoventa) owns the actual tool-calling loop: send a
 * message, get back {@code tool_use} content blocks, execute those tools against its own
 * ownership-scoped data, append the results as a new user message, and call this endpoint again
 * with the grown {@code messages} array — repeat until {@code stopReason} is {@code end_turn}.
 */
public record ConverseRequest(
    @NotBlank String application,
    String system,
    @NotEmpty List<Map<String, Object>> messages,
    List<Map<String, Object>> tools
) {
}
