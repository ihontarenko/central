package net.innoventa.central.repository;

import net.innoventa.central.domain.Translation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TranslationRepository extends JpaRepository<Translation, String> {

    List<Translation> findByApplicationAndLanguage(String application, String language);

    List<Translation> findByApplication(String application);

    List<Translation> findByApplicationAndTranslationKey(String application, String translationKey);

    Optional<Translation> findByApplicationAndTranslationKeyAndLanguage(
        String application, String translationKey, String language);

}
