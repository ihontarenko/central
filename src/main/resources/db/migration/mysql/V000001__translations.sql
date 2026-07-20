-- =============================================================================
--  V000001  Translations — Innoventa Central's first tenant.
--
--  Universal SQL: H2 / MySQL / PostgreSQL compatible.
--
--  `application` scopes a key to the product it belongs to (moneta, innoventa, central, …) — one
--  shared table serves every consuming app's UI copy, not just one, so a bare (language,
--  translation_key) uniqueness would collide the moment two apps happened to pick the same key
--  name. `language` is a free-text code (en, uk, pl, …), not a fixed enum — any language can be
--  added per key without a schema/code change; `en` is the one every key must have (enforced at
--  the application layer, not a DB constraint) since it's the default/fallback every consumer
--  falls back to when a more specific language is missing.
--
--  Structure only — no seed data. The real rows are migrated separately from Moneta/BE's
--  `moneta.translations` table via a dump/restore (see Central/PLAN.md's "Data migration" and
--  "Build order" step 3), not reinvented here.
-- =============================================================================

CREATE TABLE translations
(
    id              VARCHAR(36)  NOT NULL,
    application     VARCHAR(64)  NOT NULL,
    language        VARCHAR(8)   NOT NULL,
    translation_key VARCHAR(255) NOT NULL,
    value           TEXT         NOT NULL,
    created_at      TIMESTAMP    NOT NULL,
    updated_at      TIMESTAMP    NOT NULL,

    CONSTRAINT translations_pk     PRIMARY KEY (id),
    CONSTRAINT translations_unique UNIQUE (application, language, translation_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX index_translations_application_language ON translations (application, language);
