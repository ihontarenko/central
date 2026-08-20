package net.innoventa.central.service;

import lombok.RequiredArgsConstructor;
import net.innoventa.central.domain.Translation;
import net.innoventa.central.dto.AddTranslationLanguageRequest;
import net.innoventa.central.dto.CreateTranslationKeyRequest;
import net.innoventa.central.dto.TranslationEntryResponse;
import net.innoventa.central.dto.TranslationRowResponse;
import net.innoventa.central.dto.UpdateTranslationValueRequest;
import net.innoventa.central.exception.BusinessRuleViolationException;
import net.innoventa.central.exception.InvalidRequestException;
import net.innoventa.central.exception.ResourceNotFoundException;
import net.innoventa.central.repository.TranslationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Holds the two-step editorial workflow Ivan asked for: a key is always created with its English
 * value first ({@link #createKey}), and every other language is added to it afterwards
 * ({@link #addLanguage}) — never the reverse. {@code English} is the permanent fallback every
 * consumer falls back to, so it can never be deleted out from under languages that still depend on
 * it (enforced in {@link #deleteLanguage}).
 * <p>
 * Ported from Moneta/BE's TranslationService — same shape, minus the {@code AuditService} call
 * Moneta's {@code upsert}/{@code delete} made on every write. Innoventa Central has no audit-log
 * subsystem of its own yet; add one here if/when this service actually needs it.
 */
@Service
@RequiredArgsConstructor
public class TranslationService {

    private static final String ENGLISH = "en";

    private final TranslationRepository translationRepository;
    private final Supplier<String> idGenerator;

    @Transactional(readOnly = true)
    public Map<String, String> getTranslations(String application, String language) {
        requireNonBlank(application, "application");
        requireNonBlank(language, "lang");

        return translationRepository.findByApplicationAndLanguage(application, normalize(language)).stream()
            .collect(Collectors.toMap(Translation::getTranslationKey, Translation::getValue));
    }

    /**
     * Every key for the given application, one row per key, grouped with every language currently
     * stored for it — the shape the admin console's translation table renders directly.
     */
    @Transactional(readOnly = true)
    public List<TranslationEntryResponse> listAll(String application) {
        requireNonBlank(application, "application");

        Map<String, List<Translation>> rowsByKey = translationRepository.findByApplication(application).stream()
            .collect(Collectors.groupingBy(Translation::getTranslationKey));

        return rowsByKey.entrySet().stream()
            .map(entry -> toEntryResponse(application, entry.getKey(), entry.getValue()))
            .sorted(Comparator.comparing(TranslationEntryResponse::translationKey))
            .toList();
    }

    @Transactional
    public TranslationEntryResponse createKey(CreateTranslationKeyRequest request) {
        translationRepository.findByApplicationAndTranslationKeyAndLanguage(
                request.application(), request.translationKey(), ENGLISH)
            .ifPresent(existing -> {
                throw new BusinessRuleViolationException(
                    "Key '" + request.translationKey() + "' already exists for application '" + request.application() + "'");
            });

        Translation translation = Translation.builder()
            .id(idGenerator.get())
            .application(request.application())
            .translationKey(request.translationKey())
            .language(ENGLISH)
            .value(request.value())
            .build();

        translationRepository.save(translation);

        return toEntryResponse(request.application(), request.translationKey(), List.of(translation));
    }

    /**
     * Adds a non-English translation to a key that already has its English value. Returns the full
     * updated grouped entry (rather than just the new row) so the frontend can replace its local
     * state for that key in one shot instead of merging a single row in by hand.
     */
    @Transactional
    public TranslationEntryResponse addLanguage(String application, String translationKey, AddTranslationLanguageRequest request) {
        requireNonBlank(request.language(), "language");
        String language = normalize(request.language());

        if (ENGLISH.equals(language)) {
            throw new InvalidRequestException("Use POST /api/admin/translations to set the English value — this endpoint is for additional languages only");
        }

        requireEnglishRow(application, translationKey);

        translationRepository.findByApplicationAndTranslationKeyAndLanguage(application, translationKey, language)
            .ifPresent(existing -> {
                throw new BusinessRuleViolationException(
                    "Language '" + language + "' already exists for key '" + translationKey + "' — use PUT to update it");
            });

        Translation translation = Translation.builder()
            .id(idGenerator.get())
            .application(application)
            .translationKey(translationKey)
            .language(language)
            .value(request.value())
            .build();

        translationRepository.save(translation);

        List<Translation> rows = translationRepository.findByApplicationAndTranslationKey(application, translationKey);

        return toEntryResponse(application, translationKey, rows);
    }

    @Transactional
    public TranslationRowResponse updateValue(String application, String translationKey, String language, UpdateTranslationValueRequest request) {
        Translation translation = findRowOrThrow(application, translationKey, normalize(language));

        translation.setValue(request.value());
        translationRepository.save(translation);

        return toRowResponse(translation);
    }

    /**
     * Deletes one language row. The English row is the fallback every other language depends on, so
     * it can only be removed once it is the last row left for the key — i.e. deleting English is
     * only ever allowed as the last step of deleting the whole key.
     */
    @Transactional
    public void deleteLanguage(String application, String translationKey, String language) {
        String normalizedLanguage = normalize(language);
        Translation translation = findRowOrThrow(application, translationKey, normalizedLanguage);

        if (ENGLISH.equals(normalizedLanguage)) {
            List<Translation> allRows = translationRepository.findByApplicationAndTranslationKey(application, translationKey);
            boolean hasOtherLanguages = allRows.stream()
                .anyMatch(row -> !ENGLISH.equals(row.getLanguage()));

            if (hasOtherLanguages) {
                throw new BusinessRuleViolationException(
                    "Cannot delete the English fallback for '" + translationKey + "' while other languages still exist — delete them first");
            }
        }

        translationRepository.delete(translation);
    }

    @Transactional
    public void deleteKey(String application, String translationKey) {
        List<Translation> rows = translationRepository.findByApplicationAndTranslationKey(application, translationKey);

        if (rows.isEmpty()) {
            throw new ResourceNotFoundException("No translations found for key '" + translationKey + "' in application '" + application + "'");
        }

        translationRepository.deleteAll(rows);
    }

    private void requireEnglishRow(String application, String translationKey) {
        translationRepository.findByApplicationAndTranslationKeyAndLanguage(application, translationKey, ENGLISH)
            .orElseThrow(() -> new ResourceNotFoundException(
                "Key '" + translationKey + "' does not exist yet for application '" + application + "' — create it first"));
    }

    private Translation findRowOrThrow(String application, String translationKey, String language) {
        return translationRepository.findByApplicationAndTranslationKeyAndLanguage(application, translationKey, language)
            .orElseThrow(() -> new ResourceNotFoundException(
                "No '" + language + "' translation found for key '" + translationKey + "' in application '" + application + "'"));
    }

    private TranslationEntryResponse toEntryResponse(String application, String translationKey, List<Translation> rows) {
        Map<String, String> values = rows.stream()
            .collect(Collectors.toMap(Translation::getLanguage, Translation::getValue));

        return new TranslationEntryResponse(application, translationKey, values);
    }

    private TranslationRowResponse toRowResponse(Translation translation) {
        return new TranslationRowResponse(
            translation.getApplication(), translation.getTranslationKey(), translation.getLanguage(), translation.getValue());
    }

    private void requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new InvalidRequestException("'" + fieldName + "' is required");
        }
    }

    private String normalize(String language) {
        return language.toLowerCase();
    }

}
