package net.innoventa.central.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import net.innoventa.central.dto.ConverseRequest;
import net.innoventa.central.dto.ConverseResponse;
import net.innoventa.central.service.AiGatewayService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The AI Assistant gateway — {@code POST /api/ai/converse}. Any accepted audience (see
 * SecurityConfiguration) can call this with its own bearer token; Moneta/BE is the first caller,
 * Innoventa/BE a planned second. See {@link ConverseRequest} for the pass-through contract and
 * {@link AiGatewayService} for why Central never inspects tool semantics or product data here.
 */
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiGatewayService aiGatewayService;

    @PostMapping("/converse")
    public ConverseResponse converse(@Valid @RequestBody ConverseRequest request) {
        return aiGatewayService.converse(request);
    }

}
