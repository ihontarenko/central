# PLAN.md — Innoventa Central

> **Status: the build-order plan below is complete.** Translations and the AI Assistant gateway
> (backend, security model, migrations, and UI) are built and running — see `CLAUDE.md` for what's
> actually implemented and `README.md` for how to run it. This file is kept as the original design
> record: the reasoning behind decisions ("why a new service, not a bigger Identity," the security
> model's audience allow-list, the translations data-migration approach) that isn't worth
> re-deriving. Where this file and `CLAUDE.md` describe the same thing differently, `CLAUDE.md` is
> current.

Product name is "Innoventa Central"; the folder on disk is just `Central/` (short, matches the
one-word-folder convention of `Innoventa/`, `Moneta/`, `Identity/` without repeating "Innoventa" in
the path — the product's own display name/branding still says "Innoventa Central" everywhere a user
sees it: UI title, sidebar brand text, CLAUDE.md prose).

## What this is

A new, standalone shared-platform service — sibling to `Innoventa/`, `Moneta/`, and `Identity/`, not
a part of any of them. First tenant: **translations** (moved out of `Moneta/BE`'s `Translation`
entity, which today is the only place i18n data lives). Future tenants: file storage, email,
notifications, and whatever else turns out to be genuinely cross-product rather than owned by one
app — added here one at a time, the same way `Moneta`'s own domain grew module by module.

## Why a new service, not a bigger Identity

Identity's whole reason to exist is security-sensitive: OAuth2/OIDC, RS256-signed tokens, password
hashing, JWKS. Folding an unrelated, low-stakes, publicly-readable concern like translations into
that same deployable/database would blur its blast radius for no real benefit — a bug in
translation-CRUD code has no business being able to touch anything living next to signing keys and
password hashes, even if it currently can't reach them directly. **Identity stays exactly what it is
today: a narrowly-scoped auth service, untouched by this project.**

Innoventa Central is the "everything else that's shared" bucket the root `jMouseProjects/CLAUDE.md`
always gestured at ("identity, and optionally file storage / email / notifications... as a service or
small internal library") — this project is that "optionally," finally given its own name and home
instead of staying a hypothetical.

## Repo layout

Mirrors `Identity/`'s shape exactly (backend at the project root, not nested under `BE/` — unlike
`Innoventa/`/`Moneta/`, which split `BE/`+`UI/` as two separately-git-tracked repos):

```
Central/
  pom.xml                 — Spring Boot 3.3.2 / Java 21 / Maven, groupId net.innoventa,
                             artifactId central-api, package net.innoventa.central
  src/main/java/...
  src/main/resources/
    application.yml
    db/migration/{h2,mysql,postgresql}/   — same 3-dialect Flyway convention as Innoventa/BE and
                                             Identity (H2 for local dev, MySQL/Postgres profiles)
  UI/                      — separate git repo (own package.json), React 19/TS/Vite, forked from
                             Moneta/UI (see "UI" section below)
  CLAUDE.md, README.md, PLAN.md (this file)
```

Two separate git repos under one product folder, same pattern as `Identity` (backend) +
`Identity/UI` (frontend) already use — **not** the `Innoventa`/`Moneta` pattern of `BE/`+`UI/` each
being their own repo one level deeper. Ports: backend on **9095** (Identity 9090, Innoventa 8080,
Moneta 8090), UI dev server on **5040** (Innoventa 5010, Moneta 5020, Identity 5030) — the whole
workspace's ports were renumbered onto a deliberate `80x0`/`90x0`/`50x0` scheme; see the root
`jMouseProjects/CLAUDE.md` if this ever needs to be re-derived.

## Backend

**Stack**: identical to `Identity/pom.xml`'s baseline (Spring Boot 3.3.2, Java 21, Spring Data JPA +
Hibernate + Flyway, MapStruct + Lombok, records as DTOs) minus Spring Authorization Server itself —
this service is a **Resource Server only**, same role Innoventa and Moneta already play relative to
Identity. It never issues tokens.

**Security model** — this is the one genuinely new wrinkle relative to Innoventa/Moneta, both of
which only ever validate tokens minted *for themselves*:

- Innoventa Central's `GET /api/translations?lang=` needs to be callable by **both** Innoventa's and
  Moneta's frontends, using tokens *they already have* from their own Identity logins — not a third,
  separate login. So the audience check here can't be the strict single-value match Innoventa/BE and
  Moneta/BE each use (`token aud must equal my-own-audience`); it has to accept a token whose `aud`
  contains **either** `innoventa` **or** `moneta`. Model this as a configurable allow-list
  (`innoventa-central.security.accepted-audiences: innoventa,moneta`), not a hardcoded pair — a third
  product joining the workspace later should be one config line, not a code change.
- Innoventa Central's **own** UI (translation management, future admin screens) still needs its own
  login. Register a **third** client in Identity's `application.yml` (`identity.clients.central`,
  public client + PKCE, same shape as `moneta`'s entry) so this UI's users authenticate the normal
  way. Its issued tokens carry `aud: innoventa_central`, which the accepted-audiences list above
  should also include for this service's own write/admin endpoints.
- Net effect: **read** endpoints (`GET /api/translations`) accept `innoventa` / `moneta` /
  `innoventa_central` tokens alike; **write** endpoints (creating/editing a translation key) require
  `innoventa_central` specifically (only this service's own logged-in admin UI can edit content) —
  don't let an Innoventa or Moneta user's ordinary session token modify shared translation data just
  because it's accepted for reads.
- **Flag for review, not yet decided for you**: should read access require a bearer token at all, or
  should `GET /api/translations` be `permitAll()`? Moneta's current translations endpoint requires
  one today (see `Moneta/BE/CLAUDE.md`'s "Translations" section — "the endpoint still requires a
  bearer token like everything else here... this app's frontend only ever renders post-login"), and
  this plan defaults to keeping that same posture for consistency. But an unauthenticated landing
  page (Innoventa's own `LandingPage.tsx`, or a future logged-out Moneta screen) would need
  translated copy before a user has a token at all — worth deciding once that need is concrete,
  not preemptively.

**Data migration**: `Translation` moves from `Moneta/BE`'s schema to here — same dump/restore pattern
already used for the `finance_monitor`→`moneta` database rename (mysqldump the `translations` table
out of `moneta`, restore into a new `innoventa_central` database, then remove `TranslationController`
/`TranslationService`/`Translation` entity/repository from `Moneta/BE` and point its
`LanguageContext`/`useLanguage()` at this service's URL instead — see `Moneta/UI/CLAUDE.md`'s
"Localization (i18n)" section for the consumer contract to preserve exactly: `GET
/api/translations?lang=` returning a flat `Map<String,String>`, no wrapper DTO). Innoventa's own UI
doesn't consume translations at all yet (no `LanguageContext` there) — nothing to migrate on that
side, just a future consumer once/if Innoventa adopts i18n too.

**First migration** seeds the `translations` table with every row currently in `moneta.translations`
(same values, don't re-invent copy) plus creates whatever `admin_*`-style tables an eventual
translation-management UI needs (none required for a first pass — plain CRUD over the existing
`Translation` shape is enough).

## UI

Forked from `Moneta/UI`, not built from scratch — copy the **shell only**, not the product:

**Keep** (copy verbatim, then adapt import paths/branding):
- Theme system in full: `index.css`'s 27 named palettes, `ThemeContext.tsx` (mode/font-scale/
  contrast-mode/seasonal-effect), `theming.ts`, `SeasonalEffect.tsx` — this is the whole point of
  "look exactly like Moneta," and it's already a verbatim port of Innoventa's own theme, so this
  becomes the *third* copy of the same token set. Still not extracted into a shared package (per the
  existing precedent in `Moneta/UI/CLAUDE.md`'s "Styling" section — each app owns its own token
  files) — revisit that non-extraction decision only if maintaining three copies actually becomes
  painful, don't preemptively build an npm workspace for it now.
- Layout shell: `ApplicationLayout.tsx`, `ApplicationSidebar.tsx` (brand block swapped to "Innoventa
  Central" + a new mark — placeholder icon is fine to start, don't block scaffolding on a logo
  decision the way the Moneta rename did), `PersonaSwitcher`-equivalent **removed entirely** (no
  personas here — replace with nothing, or a plain user-menu if one's needed later), `SidebarPopover`,
  `LanguageSwitcher` (this app *manages* translations — it should also *use* them, dogfooding its own
  data), `PageHeader.tsx`, `EmptyState.tsx`, `SearchInput.tsx`, `useDebouncedValue`, `ResourceCard.tsx`
  if a future module needs card-grid lists.
- shadcn/ui primitives under `components/ui/` — copy the whole generated set, it's regenerable via
  the shadcn CLI either way, no reason to hand-pick a subset.
- Auth wiring: `src/auth/userManager.ts` + `AuthProviderWithNavigate.tsx`, pointed at Identity with
  `client_id: innoventa_central-web` (the third registered client from the Security Model section
  above).

**Drop** (do not copy): every business-domain page and API file — `AccountsPage`, `TransactionsPage`,
`BudgetsPage`, all of `api/accounts.ts`/`api/transactions.ts`/etc., `PersonaContext`, `navigation.ts`'s
Moneta-specific nav groups (Money/Planning), the Dashboard/Analytics chart work, `AttachmentsPanel`
and everything attachment-related (no owner entities here yet). None of Moneta's business logic
belongs here — this app's `navigation.ts` starts with a single "Translations" item and grows from
there as new shared concerns land.

**First real page**: a Translations management screen — list existing keys grouped by
`translation_key` prefix (mirrors the dotted-namespace convention already in use, e.g. `nav.*`,
`dashboard.*`), inline edit per language, add-new-key form. Reuse `Moneta/UI`'s `AdminPage.tsx` tab
structure as the closest existing precedent for an admin-style CRUD screen, not any of the financial
pages.

## Build order

1. **Backend skeleton** — pom.xml, `MainApplication` class, `SecurityConfiguration` (resource-server
   config, ported from Innoventa/BE's or Moneta/BE's own, with the multi-audience allow-list from
   the Security Model section), `application.yml` (H2 default profile + mysql/postgresql profiles,
   matching Identity's three-profile convention), first Flyway migration creating `translations`.
2. **Backend Translation module** — entity/repository/service/controller, ported from
   `Moneta/BE`'s existing `Translation`-related classes (read the actual current implementation there
   first — don't re-derive the shape from this plan alone).
3. **Data migration** — dump `moneta.translations`, restore into the new `innoventa_central`
   database, verify row counts match before touching `Moneta/BE`.
4. **Remove Translation from Moneta/BE** — delete the entity/repository/service/controller, drop the
   `translations` table via a new Moneta migration (`RENAME`/`DROP`, not editing old migrations in
   place — same rule as the `app_*`→`admin_*` rename earlier), point `Moneta/UI`'s
   `api/translations.ts` at Innoventa Central's URL instead of its own backend.
5. **Identity**: register the third `central` client in `application.yml`.
6. **UI scaffold** — fork `Moneta/UI` per the "UI" section above, strip business pages, wire the new
   Translations management screen against step 2's API.
7. **Verify end-to-end**: log into the new UI via Identity, confirm Moneta's own UI still renders
   translated copy correctly now that it's fetching from a different service, confirm Innoventa's
   (currently nonexistent) translation consumption isn't broken since there isn't any yet.

Steps 1-2 and 6 can run in parallel once step 1's API contract (the exact request/response shape) is
settled, the same way `Moneta/BE` and `Moneta/UI` work was parallelized earlier — steps 3-5 are
sequential and touch live data/config, do those one at a time, not concurrently.

## Explicitly deferred, not forgotten

- A real brand mark/favicon for Innoventa Central (placeholder icon until designed, same
  "unblock scaffolding, revisit visuals later" call already made once for Moneta).
- Whether `GET /api/translations` should be `permitAll()` — see Security Model above.
- Any second tenant (file storage / email / notifications) — nothing about their design is decided
  here; each gets its own plan when it's actually being built, not speculatively designed now.
