package net.innoventa.central.controller;

import lombok.RequiredArgsConstructor;
import net.innoventa.central.service.TranslationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Ported from Moneta/BE's TranslationController, now scoped by {@code application} since one Central
 * table serves every consuming product's UI copy: {@code GET /api/translations?application=&lang=}
 * returns a flat {@code Map<String, String>}, no wrapper DTO. Any accepted audience (see
 * SecurityConfiguration) can call this — read access isn't innoventa_central-only, since Moneta's and
 * Innoventa's own frontends call it with their own tokens.
 */
@RestController
@RequestMapping("/api/translations")
@RequiredArgsConstructor
public class TranslationController {

    private final TranslationService translationService;

    @GetMapping
    public Map<String, String> getTranslations(
        @RequestParam String application,
        @RequestParam(name = "lang") String language
    ) {
        return translationService.getTranslations(application, language);
    }

}
