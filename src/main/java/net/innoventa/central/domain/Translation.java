package net.innoventa.central.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Innoventa Central's first tenant. Ported from Moneta/BE's Translation entity, which was itself
 * the one deliberately global entity in that schema — not scoped to any workspace or persona, since
 * UI copy is shared across every consuming product rather than owned by one.
 */
@Entity
@Table(name = "translations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class Translation {

    @Id
    @Column(length = 36, nullable = false)
    private String id;

    @Column(nullable = false, length = 64)
    private String application;

    @Column(nullable = false, length = 8)
    private String language;

    @Column(name = "translation_key", nullable = false, length = 255)
    private String translationKey;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String value;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

}
