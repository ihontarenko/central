-- =============================================================================
--  V000003  AI provider configuration — real-time provider/model/API-key settings for the AI
--  Assistant gateway (POST /api/ai/converse), editable via /api/admin/ai/providers without a
--  restart or redeploy.
--
--  `application` mirrors translations.application (free text, not an enum) — Moneta, Innoventa,
--  and Central each run their own provider/model/API key rather than sharing one global
--  configuration, so rotating one product's key, or giving it a cheaper/faster model, never touches
--  another's. Exactly one row is "active" per application at a time (enforced in
--  AiProviderConfigurationService, not a DB constraint, same choice translations makes for its own
--  invariants).
--
--  Seeds one default row for 'moneta' — the first real caller — with no API key, so the gateway
--  fails clearly rather than silently until a real key is set via
--  PUT /api/admin/ai/providers/{id}.
-- =============================================================================

CREATE TABLE ai_provider_configurations
(
    id          VARCHAR(36)  NOT NULL,
    application VARCHAR(64)  NOT NULL,
    provider    VARCHAR(32)  NOT NULL,
    api_key     VARCHAR(255),
    api_url     VARCHAR(255),
    model       VARCHAR(128) NOT NULL,
    max_tokens  INT          NOT NULL DEFAULT 2048,
    active      BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMP    NOT NULL,
    updated_at  TIMESTAMP    NOT NULL,

    CONSTRAINT ai_provider_configurations_pk PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX index_ai_provider_configurations_application_active ON ai_provider_configurations (application, active);

INSERT INTO ai_provider_configurations (id, application, provider, api_key, api_url, model, max_tokens, active, created_at, updated_at)
VALUES (UUID(), 'moneta', 'ANTHROPIC', '', NULL, 'claude-sonnet-4-5', 2048, TRUE, NOW(), NOW());
