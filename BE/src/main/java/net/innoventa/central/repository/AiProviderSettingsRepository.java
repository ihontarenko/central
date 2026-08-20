package net.innoventa.central.repository;

import org.jmouse.ai.jpa.entity.AiProviderSettings;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Queries over a table this service administers and does not own.
 *
 * <p>⚠️ <strong>A repository, deliberately, and never a second {@code @Entity}.</strong>
 * {@code ai_provider_settings} is created and mapped by {@code jmouse-ai-jpa} — whoever owns the
 * table owns the mapping. A product entity over it would be kept honest only by
 * {@code ddl-auto: validate}, which is a hope rather than a contract: the library could change a
 * column and the only thing that noticed would be a failed startup. A query interface adds no second
 * mapping and so has nothing to drift.
 *
 * <p><strong>Which application is asking is Central's own concern</strong> and never entered the
 * library. That is why these two methods exist here rather than there: the library's
 * {@code JpaProviderSettingsSource} answers <em>what is in force for this one application</em>, which
 * is all a caller needs, while a gateway also has to list, create and switch between them.
 */
public interface AiProviderSettingsRepository extends JpaRepository<AiProviderSettings, String> {

    List<AiProviderSettings> findAllByApplicationOrderByCreatedAtAsc(String application);

    Optional<AiProviderSettings> findByApplicationAndActiveTrue(String application);
}
