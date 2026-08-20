package net.innoventa.central.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import net.innoventa.central.dto.AddTranslationLanguageRequest;
import net.innoventa.central.dto.CreateTranslationKeyRequest;
import net.innoventa.central.dto.TranslationEntryResponse;
import net.innoventa.central.dto.TranslationRowResponse;
import net.innoventa.central.dto.UpdateTranslationValueRequest;
import net.innoventa.central.service.TranslationService;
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
 * The two-step editorial workflow behind Central's Translations management UI: create a key with its
 * English value ({@link #createKey}), then add any other language to it afterwards
 * ({@link #addLanguage}) — never the reverse, English is always the required fallback.
 * <p>
 * Ported from Moneta/BE's AdminTranslationController. Moneta's version gated these behind
 * {@code @PreAuthorize("hasAuthority(@PRV.TRANSLATION_READ/WRITE)")}, backed by that app's own local
 * role/privilege system — Innoventa Central has no such system yet (Identity centralizes
 * authentication, never authorization; each app models its own roles). Per PLAN.md's Security Model,
 * this endpoint-level distinction (public-ish read vs. innoventa_central-only write) is deliberately
 * deferred: for now every accepted audience that clears SecurityConfiguration's authentication check
 * can reach these too — a follow-up task narrows write access to innoventa_central specifically once
 * that authorization design is settled.
 */
@RestController
@RequestMapping("/api/admin/translations")
@RequiredArgsConstructor
public class AdminTranslationController {

    private final TranslationService translationService;

    @GetMapping
    public List<TranslationEntryResponse> list(@RequestParam String application) {
        return translationService.listAll(application);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TranslationEntryResponse createKey(@Valid @RequestBody CreateTranslationKeyRequest request) {
        return translationService.createKey(request);
    }

    @PostMapping("/{application}/{translationKey}/languages")
    @ResponseStatus(HttpStatus.CREATED)
    public TranslationEntryResponse addLanguage(
        @PathVariable String application,
        @PathVariable String translationKey,
        @Valid @RequestBody AddTranslationLanguageRequest request
    ) {
        return translationService.addLanguage(application, translationKey, request);
    }

    @PutMapping("/{application}/{translationKey}/{language}")
    public TranslationRowResponse updateValue(
        @PathVariable String application,
        @PathVariable String translationKey,
        @PathVariable String language,
        @Valid @RequestBody UpdateTranslationValueRequest request
    ) {
        return translationService.updateValue(application, translationKey, language, request);
    }

    @DeleteMapping("/{application}/{translationKey}/{language}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteLanguage(
        @PathVariable String application,
        @PathVariable String translationKey,
        @PathVariable String language
    ) {
        translationService.deleteLanguage(application, translationKey, language);
    }

    @DeleteMapping("/{application}/{translationKey}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteKey(@PathVariable String application, @PathVariable String translationKey) {
        translationService.deleteKey(application, translationKey);
    }

}
