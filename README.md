# Innoventa Central

The shared-platform service behind the Innoventa ecosystem — sibling to `Innoventa`, `Moneta`, and
`Identity`, owned by none of them. It hosts cross-product concerns that don't belong to any single
app: **translations** (one shared table of UI copy, scoped per consuming application) and the
**AI Assistant gateway** (a thin, provider-agnostic pass-through so no product's backend ever holds an
LLM API key directly).

This service never authenticates users itself — like Innoventa and Moneta, it's a pure OAuth2
**resource server** that validates tokens minted by `Identity`.

## Requirements

- Java 21, Maven 3.9+
- MySQL (default profile — see `../docker-compose.yml`; H2/PostgreSQL are also available as opt-in
  profiles for offline use or dialect testing)
- The `Identity` service running and reachable (default `http://localhost:9090`)

## Quick Start

```bash
# 1. Start MySQL (from Central/, one directory up)
cd ..
docker compose up -d

# 2. Start Identity in another terminal (see ../Identity/README.md)

# 3. Build and run this service
cd Central
mvn clean package -DskipTests
mvn spring-boot:run
```

The API listens on **http://localhost:9095**.

```bash
curl http://localhost:9095/actuator/health
```

Every other endpoint requires a valid bearer token whose `aud` claim contains `innoventa`, `moneta`,
or `innoventa_central` — see `../Identity/README.md` for how to obtain one.

## UI

```bash
cd UI
npm ci
npm run dev
```

Starts on **http://localhost:5040**, proxying `/api` to the backend above. Forked from `Moneta/UI`'s
shell (theme system, layout, auth) with the business-domain pages stripped — see `CLAUDE.md`'s "UI"
section.

## Endpoints

| Endpoint | Purpose |
|---|---|
| `GET /api/translations?application=&lang=` | Flat `{key: value}` UI copy for one product/language — the read contract every frontend consumes |
| `GET /api/admin/translations?application=` | List every translation key/row for an application (management UI) |
| `POST /api/admin/translations` | Create a new key with its required English value |
| `POST /api/admin/translations/{application}/{translationKey}/languages` | Add another language to an existing key |
| `PUT /api/admin/translations/{application}/{translationKey}/{language}` | Edit one language's value |
| `DELETE /api/admin/translations/{application}/{translationKey}/{language}` | Remove one language from a key |
| `DELETE /api/admin/translations/{application}/{translationKey}` | Remove a key entirely (all languages) |
| `POST /api/ai/converse` | AI Assistant gateway — thin pass-through to the configured provider, see below |
| `GET /api/admin/ai/providers` | List every application's AI provider configuration |
| `GET /api/admin/ai/providers/{id}` | Fetch one configuration |
| `POST /api/admin/ai/providers` | Create a configuration for an application (`application`, `provider`, `model`, `maxTokens`, optional `apiKey`/`apiUrl`) |
| `PUT /api/admin/ai/providers/{id}` | Update a configuration — omit `apiKey` to leave the stored key untouched |
| `POST /api/admin/ai/providers/{id}/activate` | Make this the active configuration for its application |
| `DELETE /api/admin/ai/providers/{id}` | Remove a configuration |
| `/swagger-ui.html` | OpenAPI UI |
| `/actuator/health` | Health check (the only unauthenticated endpoint) |

`/api/admin/**` requires a token whose `aud` specifically contains `innoventa_central` — only
Central's own logged-in UI can reach it. Everything else accepts any of `innoventa`, `moneta`, or
`innoventa_central`, since Moneta's and Innoventa's own frontends call the public endpoints with
tokens they already hold. See `CLAUDE.md`'s "Security Model" for the full reasoning.

## AI Providers — Setting a Real Key

`POST /api/ai/converse` fails clearly (not silently) until an application has an **active**
configuration with a real API key set. Log into Central's UI, open **AI Providers**, and either edit
the seeded `moneta` row or create a new one with a real Anthropic/OpenAI key. Nothing round-trips a
previously-set key back to the browser — the UI only ever shows whether one is set (`hasApiKey`), not
its value.

## Configuration

Key environment variables (see `application.yml` for the full list and defaults):

| Variable | Purpose |
|---|---|
| `CENTRAL_DB_URL` / `_USERNAME` / `_PASSWORD` | MySQL connection (defaults match `../docker-compose.yml`) |
| `CENTRAL_IDENTITY_JWK_SET_URI` | Where to fetch Identity's public keys |
| `CENTRAL_ACCEPTED_AUDIENCES` | Comma-separated audience allow-list (default `innoventa,moneta,innoventa_central`) |
| `CENTRAL_SERVER_PORT` | HTTP port (default `9095`) |

## Known Limitations

- **`/api/admin/translations` isn't yet restricted to `innoventa_central` tokens** — any accepted
  audience can currently write translation content, not just Central's own admin UI. See `CLAUDE.md`'s
  Security Model for why this is deliberately deferred rather than an oversight.
- **AI provider API keys are stored in plain text** (`ai_provider_configurations.api_key`) — encryption
  at rest hasn't been implemented yet.
- No persisted signing-key concerns apply here (this service never mints tokens), but it inherits
  Identity's own "key regenerated on every restart" limitation transitively — see
  `../Identity/README.md`.

## Further Reading

`CLAUDE.md` in this directory documents the internal wiring (security model, migrations, the AI
gateway's pass-through contract) for anyone extending this service. `PLAN.md` is the original design
document — read it for the *why* behind decisions like "why a new service, not a bigger Identity" and
the translations data-migration plan; `CLAUDE.md` reflects what's actually built today where the two
diverge.
