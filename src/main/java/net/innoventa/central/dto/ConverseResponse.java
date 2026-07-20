package net.innoventa.central.dto;

import java.util.List;
import java.util.Map;

/**
 * Mirrors Anthropic's Messages API response shape closely — {@code stopReason} is
 * {@code "tool_use"} (the caller must execute the tool_use blocks in {@code content} and call
 * {@code /api/ai/converse} again with the results appended) or {@code "end_turn"} (extract the
 * {@code text} block(s) in {@code content} as the final answer). See {@link ConverseRequest}'s
 * doc for why {@code content} stays an opaque {@code Map} list rather than typed classes.
 */
public record ConverseResponse(
    String stopReason,
    List<Map<String, Object>> content,
    UsageInfo usage
) {

    public record UsageInfo(int inputTokens, int outputTokens) {
    }

}
