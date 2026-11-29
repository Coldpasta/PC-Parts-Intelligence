# CAR HUNTER — final demo sprint

Updated: 2026-11-29
Target: Hacksgiving demo on 2026-11-30
Timebox: 3 hours maximum for the final discovery fix

## Goal

Get one credible end-to-end demo flow working against the live Sprite deployment. The flow should search US dealer/private listings, select only real individual vehicle listings, preserve source evidence, run the investigation agents, and show the illustrative Poland import estimate with its assumptions clearly visible.

The demo must never imply that seller wording proves legal title history, that a listing proves vehicle condition, or that the illustrative Poland estimator is a statutory customs/tax calculation.

## Current verified baseline

- PRs #8–#15 are merged into `main`.
- PR #14 provides Tavily-backed web discovery and keeps OpenAI responsible for agent reasoning.
- PR #15 exercises the complete SCOUT → INVESTIGATOR → SKEPTIC → DECISION flow using local stub servers. It does not prove live provider or marketplace access.
- The live Sprite health endpoint returned UP.
- Live Tavily requests succeeded, including domain-restricted searches against Cars.com, Autotrader and CarGurus.
- Exact planner queries currently return mostly marketplace category/search pages rather than direct individual vehicle detail pages.
- The live investigation passed the previous OpenAI connector 403 and reached SCOUT, but SCOUT returned no eligible candidates. The live end-to-end flow is therefore not yet demonstrated.
- The Poland import estimator is `ILLUSTRATIVE_ONLY`, not a production destination profile.

## Non-negotiable guardrails

1. Keep the marketplace allowlist and HTTPS restrictions.
2. A candidate URL must be present verbatim in Tavily results.
3. Accept only individual vehicle detail pages, never category/search pages as vehicles.
4. Keep deterministic checks for make/model, year, mileage, price, seller type, US location and currency.
5. Require explicit Clean/Clear Title seller wording and exact quote confirmation on the public listing page.
6. Seller wording and page-text confirmation are not legal title-history verification.
7. Do not bypass CAPTCHA, authentication, anti-bot controls or marketplace restrictions.
8. Do not fabricate listing facts, direct URLs, costs, tax rates or source evidence.
9. Keep the Poland estimate clearly marked `ILLUSTRATIVE_ONLY`.

## Three-hour implementation plan

### 0. Baseline and diagnostics — 20 minutes

- Confirm Sprite is running the current merged `main` code and `GET /api/health` returns UP.
- Capture one live investigation request and response.
- Record for each marketplace query: query text, result count, URL, title and a short content excerpt.
- Separate failures into: no Tavily results, no approved-domain URLs, only category/search pages, SCOUT returned zero, deterministic rejection, or listing-page verification failure.

Exit: we know exactly which stage prevents a candidate from reaching the report.

### 1. Improve search query generation — 40 minutes

- Review `UsListingQueryPlanner` output against the real request payload.
- Generate focused queries per approved marketplace; include make/model, narrow year range, price/mileage bounds and individual-listing intent.
- Avoid adding unsupported claims such as Clean Title unless the result itself contains that evidence.
- Keep query count and Tavily result limits bounded to protect quota and latency.
- Do not add new marketplaces during this sprint.

Exit: at least one search result is a plausible direct listing page, or evidence shows search indexing is the limiting factor.

### 2. Improve result handling and SCOUT diagnostics — 40 minutes

- Preserve exact Tavily URL provenance.
- Make SCOUT explicitly distinguish detail pages from search/category pages.
- Ensure result title/content is passed with enough context to classify the page.
- Record raw SCOUT candidate count and deterministic rejection reasons.
- Return useful stage diagnostics when zero candidates survive; do not replace failure with fabricated sample data.

Exit: a failed run tells us why it failed, and valid candidates are not lost due to ambiguous diagnostics.

### 3. Live verification and minimal correction — 40 minutes

- Re-run the same Toyota RAV4 test against live Tavily and OpenAI connectors.
- If SCOUT returns a candidate, verify all deterministic filters and exact page quote.
- If the marketplace blocks page retrieval or the quote is absent, reject it and record the reason.
- Make only a small correction directly tied to observed evidence.

Exit: one candidate passes every gate, or we have a reproducible explanation why live marketplace data cannot support the flow.

### 4. Regression, deployment and demo rehearsal — 40 minutes

- Run `mvn --batch-mode --no-transfer-progress clean verify`.
- Deploy/restart the Sprite service from the tested commit.
- Confirm health and run one full live request.
- Rehearse the UI flow, including the illustrative cost calculator and its disclaimer.
- Confirm no secrets appear in logs, docs or screenshots.

Exit: deployed build matches tested commit and demo script is repeatable.

## Stop conditions

- Stop implementation after 3 hours.
- Do not build a marketplace category-page crawler or a general-purpose HTML extraction framework during this sprint.
- Do not loosen candidate eligibility or title evidence requirements to force a result.
- If live discovery still produces no verified candidate, use a clearly labelled, manually verified example only for a controlled presentation. Never describe it as a live search result.
- Keep the live-search limitation visible in the demo narrative.

## Demo acceptance checklist

- [ ] Sprite health is UP.
- [ ] Live Tavily call succeeds.
- [ ] Search results and their source URLs are visible in diagnostics.
- [ ] At least one real individual listing passes all deterministic gates, or the limitation is explicitly demonstrated.
- [ ] No category/search page is presented as a vehicle.
- [ ] Clean/Clear Title quote is visible on the fetched listing page.
- [ ] Investigation report separates seller claims, corroborated evidence, model-level risks and unknowns.
- [ ] Poland cost result is visibly labelled `ILLUSTRATIVE_ONLY` and shows assumptions.
- [ ] `mvn clean verify` passes on the deployed commit.
- [ ] No credentials or connector URLs are exposed in demo materials.

## Deferred until after the demo

- Marketplace-specific category-page extraction/crawling.
- Additional marketplaces and source adapters.
- NMVTIS or other paid vehicle-history integration.
- Live TARIC/ISZTAR4 ingestion and production Polish tax calculation.
- Live shipping, port, broker and compliance quotes.
- Broader architecture refactoring or hosting migration.

## Relevant implementation files

- `src/main/java/dev/carhunter/service/UsListingQueryPlanner.java`
- `src/main/java/dev/carhunter/service/CarHunterService.java`
- `src/main/java/dev/carhunter/agent/TavilySearchGateway.java`
- `src/main/java/dev/carhunter/service/ListingPageVerifier.java`
- `src/test/java/dev/carhunter/service/CarHunterServiceTest.java`
- `docs/hackathon-mvp.md`
- `docs/progress-v0.2.md`
- `docs/session-handoff-v0.2.md`
