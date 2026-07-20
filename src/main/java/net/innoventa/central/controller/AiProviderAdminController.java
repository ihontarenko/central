package net.innoventa.central.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import net.innoventa.central.dto.AiProviderConfigurationResponse;
import net.innoventa.central.dto.UpsertAiProviderConfigurationRequest;
import net.innoventa.central.service.AiProviderConfigurationService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Admin CRUD for the AI Assistant gateway's provider configuration (see AiGatewayService /
 * AiProviderConfigurationService) — lets provider, model, API key, and endpoint be changed at
 * runtime, no redeploy. Same deliberately-deferred authorization posture as
 * AdminTranslationController: any accepted audience that clears SecurityConfiguration reaches this
 * today, not just innoventa_central — narrowing that is a follow-up once Central grows a real
 * role/privilege system.
 */
@RestController
@RequestMapping("/api/admin/ai/providers")
@RequiredArgsConstructor
public class AiProviderAdminController {

    private final AiProviderConfigurationService aiProviderConfigurationService;

    @GetMapping
    public List<AiProviderConfigurationResponse> list(@RequestParam String application) {
        return aiProviderConfigurationService.list(application);
    }

    @GetMapping("/{id}")
    public AiProviderConfigurationResponse get(@PathVariable String id) {
        return aiProviderConfigurationService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AiProviderConfigurationResponse create(@Valid @RequestBody UpsertAiProviderConfigurationRequest request) {
        return aiProviderConfigurationService.create(request);
    }

    @PutMapping("/{id}")
    public AiProviderConfigurationResponse update(
        @PathVariable String id,
        @Valid @RequestBody UpsertAiProviderConfigurationRequest request
    ) {
        return aiProviderConfigurationService.update(id, request);
    }

    @PostMapping("/{id}/activate")
    public AiProviderConfigurationResponse activate(@PathVariable String id) {
        return aiProviderConfigurationService.activate(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String id) {
        aiProviderConfigurationService.delete(id);
    }

}
