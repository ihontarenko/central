package net.innoventa.central.service;

import lombok.RequiredArgsConstructor;
import net.innoventa.central.domain.AiProviderConfiguration;
import net.innoventa.central.dto.AiProviderConfigurationResponse;
import net.innoventa.central.dto.UpsertAiProviderConfigurationRequest;
import net.innoventa.central.exception.AiGatewayException;
import net.innoventa.central.exception.BusinessRuleViolationException;
import net.innoventa.central.exception.ResourceNotFoundException;
import net.innoventa.central.repository.AiProviderConfigurationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.function.Supplier;

/**
 * Real-time provider/model/API-key configuration for the AI Assistant gateway (see
 * AiGatewayService), scoped per {@code application} (free text, mirrors
 * TranslationService/{@code translations.application}) so Moneta, Innoventa, and Central each run
 * their own provider/model/key rather than sharing one global configuration — rotating one
 * product's key, or giving it a cheaper/faster model, never touches another's. A row here can be
 * edited through {@code /api/admin/ai/providers} and takes effect on the very next
 * {@code /api/ai/converse} call, no restart or redeploy, since AiGatewayService reads the active
 * row fresh on every request rather than caching it in a startup-bound bean.
 * <p>
 * Exactly one configuration is ever "active" per application (enforced here, not by a DB
 * constraint, the same choice TranslationService makes for its own invariants) — {@link #activate}
 * flips every other row for that same application off before flipping the target row on.
 */
@Service
@RequiredArgsConstructor
public class AiProviderConfigurationService {

    private final AiProviderConfigurationRepository aiProviderConfigurationRepository;
    private final Supplier<String> idGenerator;

    @Transactional(readOnly = true)
    public List<AiProviderConfigurationResponse> list(String application) {
        return aiProviderConfigurationRepository.findAllByApplicationOrderByCreatedAtAsc(application).stream()
            .map(this::toResponse)
            .toList();
    }

    @Transactional(readOnly = true)
    public AiProviderConfigurationResponse get(String id) {
        return toResponse(findOrThrow(id));
    }

    @Transactional
    public AiProviderConfigurationResponse create(UpsertAiProviderConfigurationRequest request) {
        AiProviderConfiguration configuration = AiProviderConfiguration.builder()
            .id(idGenerator.get())
            .application(request.application())
            .provider(request.provider())
            .apiKey(request.apiKey())
            .apiUrl(request.apiUrl())
            .model(request.model())
            .maxTokens(request.maxTokens())
            .active(false)
            .build();

        aiProviderConfigurationRepository.save(configuration);

        return toResponse(configuration);
    }

    /** {@code request.application()} is ignored — a configuration's application is fixed at creation. */
    @Transactional
    public AiProviderConfigurationResponse update(String id, UpsertAiProviderConfigurationRequest request) {
        AiProviderConfiguration configuration = findOrThrow(id);

        configuration.setProvider(request.provider());
        configuration.setApiUrl(request.apiUrl());
        configuration.setModel(request.model());
        configuration.setMaxTokens(request.maxTokens());
        if (request.apiKey() != null && !request.apiKey().isBlank()) {
            configuration.setApiKey(request.apiKey());
        }

        aiProviderConfigurationRepository.save(configuration);

        return toResponse(configuration);
    }

    @Transactional
    public AiProviderConfigurationResponse activate(String id) {
        AiProviderConfiguration target = findOrThrow(id);

        aiProviderConfigurationRepository.findByApplicationAndActiveTrue(target.getApplication())
            .filter(current -> !current.getId().equals(id))
            .ifPresent(current -> {
                current.setActive(false);
                aiProviderConfigurationRepository.save(current);
            });

        target.setActive(true);
        aiProviderConfigurationRepository.save(target);

        return toResponse(target);
    }

    @Transactional
    public void delete(String id) {
        AiProviderConfiguration configuration = findOrThrow(id);

        if (configuration.isActive()) {
            throw new BusinessRuleViolationException(
                "Cannot delete the active provider configuration — activate another one first");
        }

        aiProviderConfigurationRepository.delete(configuration);
    }

    /** Consumed by AiGatewayService on every {@code /api/ai/converse} call — never cached. */
    @Transactional(readOnly = true)
    public AiProviderConfiguration getActiveConfigurationOrThrow(String application) {
        return aiProviderConfigurationRepository.findByApplicationAndActiveTrue(application)
            .orElseThrow(() -> new AiGatewayException(
                "No active AI provider configuration for application '" + application + "' — create one via "
                    + "POST /api/admin/ai/providers, then POST /api/admin/ai/providers/{id}/activate"));
    }

    private AiProviderConfiguration findOrThrow(String id) {
        return aiProviderConfigurationRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("No AI provider configuration found with id '" + id + "'"));
    }

    private AiProviderConfigurationResponse toResponse(AiProviderConfiguration configuration) {
        return new AiProviderConfigurationResponse(
            configuration.getId(),
            configuration.getApplication(),
            configuration.getProvider(),
            configuration.getApiUrl(),
            configuration.getModel(),
            configuration.getMaxTokens(),
            configuration.isActive(),
            configuration.getApiKey() != null && !configuration.getApiKey().isBlank(),
            configuration.getCreatedAt(),
            configuration.getUpdatedAt()
        );
    }

}
