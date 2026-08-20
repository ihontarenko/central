package net.innoventa.central.service;

import lombok.RequiredArgsConstructor;
import net.innoventa.central.domain.AiProvider;
import net.innoventa.central.dto.AiProviderConfigurationResponse;
import net.innoventa.central.dto.UpsertAiProviderConfigurationRequest;
import net.innoventa.central.exception.BusinessRuleViolationException;
import net.innoventa.central.exception.ResourceNotFoundException;
import net.innoventa.central.repository.AiProviderSettingsRepository;
import org.jmouse.ai.jpa.entity.AiProviderSettings;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Supplier;

/**
 * Administering which model each application talks to, on whose key.
 *
 * <p><strong>This stays, and the row it administers does not.</strong> The table is
 * {@code ai_provider_settings}, created and mapped by {@code jmouse-ai-jpa}; what remains here is the
 * part that was never the library's — <em>which application is asking</em>, and the rules about
 * exactly one configuration being in force for each.
 *
 * <p>⚠️ <strong>The key is never returned.</strong> Every response says whether one is set and never
 * what it is, and an update with a blank key leaves the stored one alone rather than erasing it — a
 * form that round-trips its own fields would otherwise wipe the key every time somebody changed the
 * model.
 *
 * <p>⚠️ <strong>Exactly one row per application may be active, and that rule lives here.</strong> The
 * library refuses rather than guesses when it finds two, which is the loud half; this is the half that
 * stops there being two.
 */
@Service
@RequiredArgsConstructor
public class AiProviderConfigurationService {

    private final AiProviderSettingsRepository settingsRepository;
    private final Supplier<String>             idGenerator;

    @Transactional(readOnly = true)
    public List<AiProviderConfigurationResponse> list(String application) {
        return settingsRepository.findAllByApplicationOrderByCreatedAtAsc(application).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public AiProviderConfigurationResponse get(String id) {
        return toResponse(findOrThrow(id));
    }

    @Transactional
    public AiProviderConfigurationResponse create(UpsertAiProviderConfigurationRequest request) {
        LocalDateTime now = LocalDateTime.now();

        AiProviderSettings created = new AiProviderSettings(
                idGenerator.get(),
                request.application(),
                request.provider().libraryName(),
                request.apiKey(),
                request.apiUrl(),
                request.model(),
                request.maxTokens(),
                false,
                now,
                now);

        return toResponse(settingsRepository.save(created));
    }

    @Transactional
    public AiProviderConfigurationResponse update(
            String id, UpsertAiProviderConfigurationRequest request) {

        AiProviderSettings configured = findOrThrow(id);

        configured.setProvider(request.provider().libraryName());
        configured.setApiUrl(request.apiUrl());
        configured.setModel(request.model());
        configured.setMaximumTokens(request.maxTokens());
        configured.setUpdatedAt(LocalDateTime.now());

        // Only when a new one was actually given. A blank field means "leave it", not "clear it".
        if (request.apiKey() != null && !request.apiKey().isBlank()) {
            configured.setApiKey(request.apiKey());
        }

        return toResponse(settingsRepository.save(configured));
    }

    @Transactional
    public AiProviderConfigurationResponse activate(String id) {
        AiProviderSettings target = findOrThrow(id);

        settingsRepository.findByApplicationAndActiveTrue(target.getApplication())
                .filter(current -> !current.getId().equals(id))
                .ifPresent(this::deactivate);

        target.setActive(true);
        target.setUpdatedAt(LocalDateTime.now());

        return toResponse(settingsRepository.save(target));
    }

    @Transactional
    public void delete(String id) {
        AiProviderSettings configured = findOrThrow(id);

        if (configured.isActive()) {
            throw new BusinessRuleViolationException(
                    "Cannot delete the active provider configuration — activate another one first");
        }

        settingsRepository.delete(configured);
    }

    private void deactivate(AiProviderSettings current) {
        current.setActive(false);
        current.setUpdatedAt(LocalDateTime.now());
        settingsRepository.save(current);
    }

    private AiProviderSettings findOrThrow(String id) {
        return settingsRepository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException("No AI provider configuration found with id '" + id + "'"));
    }

    private AiProviderConfigurationResponse toResponse(AiProviderSettings configured) {
        return new AiProviderConfigurationResponse(
                configured.getId(),
                configured.getApplication(),
                AiProvider.of(configured.getProvider()),
                configured.getApiUrl(),
                configured.getModel(),
                configured.getMaximumTokens(),
                configured.isActive(),
                configured.getApiKey() != null && !configured.getApiKey().isBlank(),
                configured.getCreatedAt(),
                configured.getUpdatedAt());
    }
}
