# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What This Is

Innoventa Central — the shared-platform service sibling to `Innoventa`, `Moneta`, and `Identity`, not
a part of any of them. It hosts cross-product concerns that don't belong to one app: **translations**
(UI copy for every product, one shared table) and the **AI Assistant gateway** (a thin pass-through to
an LLM provider, so each product's own AI features never touch a provider API key directly). The
reasoning for a new service rather than folding this into `Identity` is recorded in `PLAN.md`'s "Why a
new service, not a bigger Identity" section — short version: Identity is security-sensitive
(signing keys, password hashes) and this isn't, so they stay separate blast radii.

Read `PLAN.md` first for the original design intent and reasoning behind the security model below —
this file documents what's actually built and how to work in it day to day.

## Build & Run

```bash
mvn clean package -DskipTests
mvn spring-boot:run              # H2 dev profile, default — listens on port 9095
mvn spring-boot:run -Dspring-boot.run.profiles=mysql
mvn spring-boot:run -Dspring-boot.run.profiles=postgresql

cd UI && npm run dev              # Vite dev server on port 5040, proxies /api to :9095
```

Requires the `Identity` service running and reachable at
`innoventa-central.security.jwk-set-uri`'s configured source (default
`http://localhost:9090/oauth2/jwks`) — every request here is validated against Identity's public
keys, this service never authenticates users itself.

## Key Technologies

Same baseline as `Identity/pom.xml`: **Spring Boot 3.3.2 / Java 21 / Maven**, Spring Data JPA +
Hibernate + Flyway, MapStruct + Lombok, records as DTOs — minus Spring Authorization Server, since
this service is a **Resource Server only**, the same role Innoventa and Moneta already play relative
to Identity. `groupId net.innoventa`, `artifactId central-api`, package `net.innoventa.central`.

MySQL is the default profile here (unlike Identity's H2-first convention) — see
`application.yml`'s header comment for why: a throwaway local H2 default silently hid a real config
bug once already (mismatched db/user defaults on the `mysql` profile).

## Security Model

This is the one genuinely new wrinkle relative to Innoventa/Moneta, both of which only ever validate
tokens minted *for themselves* (`SecurityConfiguration.jwtDecoder`):

- **Read/general access** accepts a token whose `aud` claim contains **any** entry from
  `innoventa-central.security.accepted-audiences` (default `innoventa,moneta,innoventa_central`) —
  Moneta's and Innoventa's frontends call `GET /api/translations` and `POST /api/ai/converse` using
  tokens they already hold from their own Identity logins, not a third, separate login. A new product
  joining the workspace is one config value, not a code change.
- **`/api/admin/**` requires the token's `aud` to specifically contain `innoventa_central`** — enforced
  by a dedicated `AuthorizationManager<RequestAuthorizationContext>`
  (`SecurityConfiguration.requireCentralAudience`), checked *before* the general accepted-audiences
  rule. This closes a real security bug that existed here: any accepted-audience token — including an
  ordinary Moneta end user's own browser token — used to be able to reach
  `/api/admin/ai/providers` and rewrite the active provider's `apiUrl` while leaving its `apiKey`
  untouched (the update flow never requires a resupplied key), silently redirecting the next
  `/api/ai/converse` call's real provider key to an attacker-controlled endpoint.
- **`AdminTranslationController` is not yet behind the `innoventa_central`-only check** — deliberately
  deferred (see that controller's Javadoc): Central has no per-app role/privilege system the way
  Moneta does, and Identity centralizes authentication, never authorization. Every accepted audience
  can currently reach translation writes too. Narrow this once an authorization design for Central
  itself is settled — don't silently tighten it as a side effect of unrelated work.
- `/actuator/health` is the only `permitAll()` route.

## Translations

Ported from `Moneta/BE`'s original `Translation` entity/service, now scoped by `application` since
one table serves every consuming product's UI copy:

- `GET /api/translations?application=&lang=` — flat `Map<String, String>`, no wrapper DTO. Any
  accepted audience can call this (see Security Model). This is the read contract every product's
  frontend consumes — do not change its shape without updating every consumer
  (`Moneta/UI/src/api/translations.ts` is the current one).
- `/api/admin/translations` — the editorial workflow behind Central/UI's `TranslationsPage.tsx`:
  `POST` creates a key with its required English value, `POST .../languages` adds any other language
  to an existing key afterward (never the reverse — English is always the required fallback), `PUT
  .../{language}` edits one row's value, `DELETE` removes a language row or an entire key.

Schema: `V000001__translations.sql` creates the table, `V000002__seed_translations.sql` seeds it with
the rows migrated out of `moneta.translations` (same values, not re-invented copy) — see `PLAN.md`'s
"Data migration" section for how that move was done.

## AI Assistant Gateway

`POST /api/ai/converse` (`AiController` → `AiGatewayService`) is a thin, deliberately dumb pass-through
to the configured provider's Messages-style API. `ConverseRequest` (`application`, optional `system`,
`messages`, optional `tools`) and `ConverseResponse` carry `messages`/`tools` as opaque
`Map<String, Object>` shapes — Central never inspects or understands tool-use content blocks, it just
forwards them and relays the response back. **The calling product owns the actual tool-calling loop**:
send a message, get `tool_use` blocks back, execute those tools against its own ownership-scoped data,
append the results as a new user message, call this endpoint again with the grown `messages` array,
repeat until `stopReason` is `end_turn`. Moneta's `AiAssistantService` is the reference implementation
of that loop — see `Moneta/BE/CLAUDE.md` if it exists, or that service's own Javadoc.

**Provider configuration is per-application, not global**, stored in `ai_provider_configurations`
(`V000003__ai_provider_configuration.sql`) and edited live via `/api/admin/ai/providers`
(`AiProviderAdminController` → `AiProviderConfigurationService`) — no restart or redeploy needed to
rotate a key or switch models:

- `application` mirrors `translations.application` (free text, immutable after creation) — Moneta,
  Innoventa, and Central each run their own provider/model/API key, so rotating one product's key, or
  giving it a cheaper/faster model, never touches another's.
- Exactly one row is `active` per application at a time — enforced in
  `AiProviderConfigurationService`, not a DB constraint, the same choice `translations` makes for its
  own invariants.
- `apiKey` is optional on both create and update: blank on create leaves the configuration unusable
  until a real key is set (`AiGatewayService` fails clearly at call time rather than silently); blank
  on **update** leaves the previously-stored key untouched, so the admin console never has to
  redisplay — let alone resubmit — a secret it was never given back after creation.
  `AiProviderConfigurationResponse.hasApiKey` is how the UI knows a key is set without the key itself
  ever round-tripping back to the browser.
- `RestClient` instances in `AiGatewayService` carry explicit connect/read timeouts
  (`ClientHttpRequestFactories`/`ClientHttpRequestFactorySettings`) and distinguish a provider's own
  error response (`RestClientResponseException`, relayed with detail) from an unreachable
  host/malformed URL (`RestClientException`, a clean 502-style failure) rather than letting either
  surface as a raw 500.
- The seeded default row is for `moneta` (the first real caller) with no API key — see
  `V000003`'s seed `INSERT`. Set a real key via `PUT /api/admin/ai/providers/{id}` from Central/UI's
  AI Providers page before expecting `/api/ai/converse` to actually work end-to-end.

## Database Migrations

Flyway only, `ddl-auto: validate`, three-dialect convention (`db/migration/{h2,mysql,postgresql}/`)
matching `Innoventa/BE` and `Identity`. Current schema is deliberately small and consolidated —
`V000001` (translations), `V000002` (seed data), `V000003` (AI provider configuration) — with no
`ALTER TABLE` anywhere in the history. This is a rewritten-clean migration set (earlier development
had 5 files with an `ALTER TABLE` for the AI per-application scoping addition; folded back down to 3
before anything was applied to real data — see git history if the reasoning is needed later). Don't
edit an already-applied migration in place; add a new one instead.

## Adding a New Feature

Same order as `Identity`/`Moneta/BE`: entity in `domain/`, repository in `repository/`, Flyway
migration (all three dialects), request/response records in `dto/`, service in `service/`
(`@Transactional`, resolve any cross-cutting audience/application scoping the way `TranslationService`
and `AiProviderConfigurationService` already do), controller in `controller/` under `/api/...` — and
decide up front whether it's a general accepted-audience endpoint or an `innoventa_central`-only admin
one (see Security Model).

## UI

Forked from `Moneta/UI`'s shell (theme system, layout, shadcn primitives, auth wiring) with every
business-domain page dropped — see `PLAN.md`'s "UI" section for exactly what was kept vs. removed and
why. Current pages: `DashboardPage`, `TranslationsPage` (the admin workflow above),
`AiProvidersPage` (the admin workflow above), `AppearanceSettingsPage`. Build output goes to a plain
Vite `dist/` (no `frontend-maven-plugin` integration here, unlike `Identity/UI` — this UI is served
and deployed separately, not bundled into the backend's own JAR).
