# Product Requirements Document (PRD)

## MTG Card Search — v4 (Search Only, One Card = One Result)

---

## 1. Executive Summary

- **Vision:** A fast, ad-free way to search and look up Magic: The Gathering cards — oracle text, a representative price, and format legality — backed by Scryfall's data. One card, one result: no printings browser, no set-by-set comparison.
- **Scope change from v2:** Collection tracking, deck building, multi-deck allocation, user accounts, and monetization have all been **cut**. This version is a pure card database and search tool. Nothing is saved per-user; there is nothing to log into.
- **Why this is a reasonable place to start:** the card database (ingestion, search indexing, printings, prices) was always the foundation everything else in v2 sat on top of. Shipping it alone first validates the hardest infrastructure piece — the Scryfall pipeline and search — without betting weeks of work on the allocation engine before knowing if the base product is even useful to you. Collection/deck features can be layered on later without re-architecting this layer (see §7).

---

## 2. Target Users

Any Magic player, judge, or brewer who wants to look up a card faster or in more depth than a plain web search — oracle text, a representative price, and legality across every constructed format, in one place, with no account required.

---

## 3. Core Features (MVP)

### 3.1 Card Search

- Free-text name search, fuzzy/typo-tolerant (`pg_trgm`).
- Full-text search over oracle text (e.g., "cards that draw a card when they enter").
- Structured filters: color, color identity, type line, mana value (CMC) range, rarity, and **format legality** — the last one is just surfacing Scryfall's own per-format legality data, not a rules engine, so it's effectively free to include. No "set" filter — since each card has exactly one representative printing, filtering by set wouldn't mean what a player expects.
- Sort by name, mana value, price, or release date.
- Sub-200ms debounced autocomplete on Postgres indexes.

### 3.2 Card Detail View

- Oracle text, mana cost, type line — including both faces for transform/modal-DFC/split/adventure cards.
- **A single representative image and price** — whichever printing Scryfall designates as canonical for that card. No printings list, no per-set price comparison.
- Full format legality table (Standard, Pioneer, Modern, Legacy, Vintage, Commander, Pauper, etc.), taken directly from Scryfall.
- Price trend line for that one representative printing, since daily price snapshots are already flowing through the sync job (§4) at near-zero extra cost.

### 3.3 Explicitly Out of Scope (for now)

- No printings browser or set-by-set price comparison — one card, one representative image/price.
- No collection tracking, no "do I own this" indicators.
- No deck building, no format-rule validation beyond displaying Scryfall's legality data, no allocation/conflict logic.
- No user accounts, no saved searches, no login.
- No monetization — see §6.

### 3.4 Beta Feedback (added with the Mana Bem mockup)

- An "Opine" (feedback) dialog asks what the person would use the app for and anything else they want to say, plus an optional name. No account, login, e-mail or IP is stored: it is an anonymous form, not a user record, so §3.3 still holds.
- A name appears in the thanks on the "Sobre" page only after it is approved by hand. Anyone can ask (by sending another feedback) for their feedback or name to be removed.
- Each feedback is stored in its own `feedback` table and copied as an issue to a private GitHub repository, which also notifies the maintainer by e-mail.

### 3.5 Cards in Portuguese (added 2026-10-15)

- Search by name accepts the **official Portuguese name** as well as the English one, ignoring accents ("raio" finds Lightning Bolt, "contramagica" finds Counterspell).
- Search by card text also looks in the **official printed Portuguese text**, ignoring accents ("compre um card"); every term must appear in one language.
- The detail view can switch the faces between English and the **official printed Portuguese** name, type line and text, plus that printing's image when Scryfall has a real one (not a placeholder).
- The translation is an attribute of the card, not a printing: each card keeps **one** Portuguese version (the best Portuguese printing Scryfall has), so "one card = one result" and §3.3 still hold. Mana cost, P/T, legality and price stay those of the representative printing.
- Printed text is not Oracle text: it can predate errata. The Portuguese view says so, and the English Oracle text remains the reference, one click away.
- **Only official translations.** Machine-translating the Oracle text was considered and set aside: the app would start generating its own card text, and a wrong translation can mislead on a rule.
- Cards never printed in Portuguese show everything in English, with a notice saying the card was not printed in Portuguese. Coverage measured on 2026-10-15: 73% of the catalog (25.3k of 34.7k cards; Standard 30%, Modern 83%, Commander 79%). Scryfall's last Portuguese printing is from *Modern Horizons 3* (June 2024), so newer cards have no translation and the share will shrink over time.

---

## 4. Technical Architecture

### Tech Stack

- **Frontend:** Quasar Framework (Vue 3, TypeScript) → PWA & mobile web. Two screens: search + filters, and card detail.
- **Backend:** Kotlin + Spring Boot 4.x (Spring Web, Spring Data JPA) — Spring Boot 3.5, the last 3.x line, reached open-source end-of-life on June 30, 2026, so a new project starting now should target the current 4.x line (4.1.x as of this writing) rather than an unsupported one. **No Spring Security needed** — there's nothing to authenticate.
- **Database:** PostgreSQL 16+ (`pg_trgm` for fuzzy/full-text search).
- **Ingestion:** Scheduled Spring job, once daily, pulling Scryfall's **Oracle Cards** bulk file — one row per unique card, already collapsed to a single representative printing. (Not the Default Cards file, which would give one row per printing — that's what §3 deliberately excludes.) A second job, at most weekly, streams the **All Cards** file only to keep one official Portuguese translation per card (§3.5); only the Portuguese lines are parsed.
- **Hosting:** Render (web service + managed Postgres, same project) — see §8.
- **Schema Migrations:** Flyway, versioned SQL, applied automatically on deploy.

### Database Schema

```sql
-- Master card cache — one row per UNIQUE CARD (Scryfall's Oracle Cards bulk file)
CREATE TABLE cached_cards (
    id VARCHAR(64) PRIMARY KEY,           -- Scryfall ID of the representative printing
    oracle_id VARCHAR(64) NOT NULL UNIQUE, -- 1:1 with id in this file; kept as its own column for clarity and for joining card_faces/price_history
    name VARCHAR(255) NOT NULL,
    layout VARCHAR(30) NOT NULL DEFAULT 'normal', -- normal, transform, modal_dfc, split, adventure, meld...
    mana_cost VARCHAR(50),
    cmc NUMERIC(5,2),
    type_line VARCHAR(255),
    oracle_text TEXT,
    colors JSONB,
    color_identity JSONB NOT NULL,
    rarity VARCHAR(20),
    set_code VARCHAR(10),                 -- representative printing only, shown as flavor, not a switchable list
    image_url TEXT,
    price_usd NUMERIC(10,2),              -- representative printing's price only
    legalities JSONB NOT NULL,            -- raw per-format legality object, straight from Scryfall
    updated_at TIMESTAMP WITH TIME ZONE
);
CREATE INDEX idx_cards_name_trgm ON cached_cards USING gin (name gin_trgm_ops);
CREATE INDEX idx_cards_oracle_text_trgm ON cached_cards USING gin (oracle_text gin_trgm_ops);
CREATE INDEX idx_cards_legalities ON cached_cards USING gin (legalities);

-- Secondary faces for DFCs / split / adventure cards
CREATE TABLE card_faces (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    card_id VARCHAR(64) REFERENCES cached_cards(id) ON DELETE CASCADE,
    face_index INT NOT NULL,              -- 0 = front, 1 = back
    name VARCHAR(255) NOT NULL,
    mana_cost VARCHAR(50),
    type_line VARCHAR(255),
    oracle_text TEXT,
    image_url TEXT,
    UNIQUE(card_id, face_index)
);

-- Daily price snapshot for that card's representative printing (trend line on the detail view)
CREATE TABLE price_history (
    id BIGSERIAL PRIMARY KEY,
    card_id VARCHAR(64) REFERENCES cached_cards(id) ON DELETE CASCADE,
    price_usd NUMERIC(10,2),
    captured_at DATE NOT NULL,
    UNIQUE(card_id, captured_at)
);

-- Official Portuguese text, one row per card (§3.5) — not a printings table
CREATE TABLE card_translations (
    oracle_id VARCHAR(64) REFERENCES cached_cards(oracle_id) ON DELETE CASCADE,
    lang VARCHAR(5) NOT NULL,             -- 'pt'
    printed_name VARCHAR(255),
    printed_type_line VARCHAR(255),
    printed_text TEXT,
    faces JSONB,                          -- printed name/type/text per face, by face_index
    image_url TEXT,                       -- null when Scryfall only has a placeholder
    set_code VARCHAR(10),
    released_at DATE,
    PRIMARY KEY (oracle_id, lang)
);
```

No `users`, `collection_cards`, `decks`, `deck_cards`, `deck_commanders`, or `deck_card_assignments` tables — all of v2's allocation-engine schema is deferred, not deleted; it can be reintroduced later on top of this same `cached_cards`/`card_faces` foundation without touching the search layer.

---

## 5. Monetization

**Deferred entirely.** With no accounts and nothing to save, there's nothing to gate a subscription behind, and no user relationship to sell a supporter tier to yet. If you want a low-effort option anyway: a simple "support this project" link (Buy Me a Coffee / Ko-fi) costs nothing to add and doesn't require the account system this version deliberately skips. Revisit real monetization if/when accounts and collection tracking come back (v2's Moxfield-style model still applies at that point).

---

## 6. Revised Development Roadmap

```
Phase 1: Data Pipeline (Weeks 1–2)
  ├── PostgreSQL schema (cached_cards, card_faces, price_history)
  ├── Scryfall Oracle Cards daily bulk sync worker
  └── pg_trgm + full-text search indexes

Phase 2: Search API (Weeks 3–4)
  ├── Search + filter endpoints (color, type, CMC, rarity, legality)
  ├── Card detail endpoint (representative printing + all faces + legality table)
  └── Price trend endpoint from price_history

Phase 3: Frontend (Weeks 5–7)
  ├── Search page with filters and debounced autocomplete
  ├── Card detail page: faces, legality table, price trend (no printings switcher)
  └── Responsive PWA styling in Quasar

Phase 4: Polish, QA & Launch (Weeks 8–9)
  ├── Test suite for search relevance and DFC/split-card rendering edge cases
  ├── Performance tuning on search + autocomplete at full Scryfall data volume
  └── Production deployment to Render

Future (not in this scope, but buildable on top of this foundation without a rewrite):
  ├── User accounts
  ├── Collection tracking
  ├── Commander deck building + allocation engine (full v2 spec)
  └── Monetization (v2's Moxfield-style supporter model)
```

---

## 7. Deployment & Operations

Unchanged in approach from v2, with one meaningful simplification: since there is no user account data in this version, **the catalog is a rebuildable cache** — worst case, a lost database is restored by re-running the Scryfall sync job, not by restoring a backup of irreplaceable user data. The exceptions are the price history and the beta feedback (§3.4), which the sync cannot rebuild — the reason the database runs on a paid plan (no expiry) and feedback is also copied to GitHub issues. Backups are still worth having (for uptime convenience), just no longer a launch-blocking requirement the way they would be once real user data exists.

### Hosting Platform: Render

- App + database in the same Render project, one dashboard, one bill. Deploys from GitHub (Gradle build or Dockerfile).
- Estimated cost: \~$7/month (Starter web service) + \~$19/month (Basic 1 GB Postgres) ≈ **$26–30/month**. Given there's no user data to protect, it's reasonable to start on Render's free Postgres tier during development and only move to the paid tier at actual launch.

### Schema Migrations: Flyway

- All schema changes ship as versioned, checked-in SQL migration files, applied automatically on deploy.

### Connection & Monitoring Baseline

- Modest HikariCP pool (e.g., 10 connections); Render's built-in logs/metrics dashboard is sufficient at this scale.

### Multi-Machine Development Workflow (Home + Work)

1. **GitHub as the single source of truth** — same repo Render deploys from.
2. **Local Postgres via Docker Compose**, version pinned, checked into the repo.
3. **Template secrets, don't sync them** (`.env.example` in git, real `.env` gitignored, real values from a password manager).
4. **Pin Render's auto-deploy to one stable branch**; work on feature branches.
5. **Sync IDE settings** (e.g., JetBrains Settings Sync), not just code.
6. **Flyway migrations are shared, ordered state** — `git pull` before creating a new migration file.
7. **A lightweight task tracker** (GitHub Issues) to preserve context between sessions/machines.
8. **Check the work laptop's policy** before building real time into it, given some employment agreements claim ownership of anything built on company hardware.

---

## 8. Scryfall API Compliance Notes

This version's entire product *is* a Scryfall data viewer, so these apply directly, not incidentally:

- Bulk data refreshes once every 12–24 hours — price fields are explicitly flagged by Scryfall as unsuitable for powering a storefront or sales system; this app only ever displays them as estimates and trend lines, never live transactions.
- Attribution to Scryfall as the data source must appear in the UI (footer or card-detail view).
- Card artwork, if displayed, must not be cropped, recolored, watermarked, or otherwise modified, and artist credit must remain visible.
- Card data and search must remain free to access — trivially satisfied here, since §5 defers monetization entirely.