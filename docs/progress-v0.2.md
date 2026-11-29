> **HISTORICAL / SUPERSEDED (2026-11-29):** This document tracks the former Car Hunter vehicle-import product. The current repository direction is **PC Parts Intelligence**. Use [PC Parts MVP](./pc-parts-mvp.md) and [README](../README.md) for current scope and agent roles. Retained for historical context only.

# CAR HUNTER — v0.2 delivery status

Updated: 2026-11-29  
Baseline: `main` at `0ccb192c` (PR #15)

This file tracks implementation evidence, not aspirational scope. A task is marked partial when its acceptance criteria are not met end to end.

## Latest delivery state

PRs #8–#15 are merged into `main`.

| PR | Delivery | Result |
|---|---|---|
| #8 | Scout diagnostics and listing verifier hardening | Merged |
| #9 | Poland destination-profile research | Merged; research only |
| #10 | Deterministic landed-cost scenario foundations | Merged |
| #11 | Purpose-specific, effective-dated FX records | Merged |
| #12 | Vehicle classification, origin and tariff resolution foundations | Merged; no live TARIC/ISZTAR4 feed |
| #13 | Hackathon Poland import estimator | Merged; `ILLUSTRATIVE_ONLY` |
| #14 | Tavily search integration | Merged |
| #15 | Application-level end-to-end investigation test | Merged |

An older PR #1 contains an earlier Tavily integration attempt and is superseded by PR #14. It must not be merged.

## Current live-demo status (2026-11-29)

- Sprite health endpoint returned HTTP 200 and status UP.
- Tavily connector requests succeeded.
- Domain-restricted Tavily searches returned Cars.com, Autotrader and CarGurus results.
- Exact queries produced mainly category/search pages rather than individual vehicle detail pages.
- The OpenAI connector 403 was resolved by correcting the configured base URL. The live investigation progressed to SCOUT.
- The live investigation currently returns no eligible independently verified listings. The latest failure indicates SCOUT returned no structured candidate/rejection details.
- PR #15 proves the application-level agent sequence with local stubs only; it does not prove live connector or marketplace success.

## Delivery increments

| Increment | Status | Evidence / remaining work |
|---|---|---|
| A — Contract | Mostly complete | PR #3 introduced request/domain contracts and destination-profile interface/registry. |
| B — Discovery | Implemented with live-search limitation | PRs #4–#6 and #8 add US query planning, deterministic eligibility, seller normalization, deduplication, title quote verification and diagnostics. PR #14 adds Tavily. Direct individual listings are not reliably returned by current queries. |
| C — Import economics | Foundations + demo estimator | PRs #9–#13 add Poland research, deterministic scenario aggregation, FX/tariff/origin foundations and a clearly illustrative estimator. No production Polish landed-cost calculation exists. |
| D — Investigation | Partial | SCOUT, INVESTIGATOR, SKEPTIC and DECISION roles plus bounded follow-up exist. Vehicle-specific history and structured recall evidence are not implemented as deterministic product features. |
| E — Productization | Partial | UI/API and illustrative calculator exist. Live discovery acceptance, full evidence provenance and release hardening remain. |

## Immediate priority: final demo sprint

See [Final demo sprint plan](./final-demo-plan.md).

Timebox: 3 hours maximum. Focus only on:
1. Diagnose the live SCOUT zero-candidate result.
2. Improve marketplace query specificity without expanding the marketplace allowlist.
3. Improve diagnostics and SCOUT detail-page classification.
4. Run regression tests and one live deployment test.

Do not build a category-page crawler or loosen evidence gates during the final sprint. If live discovery remains unreliable, use a clearly labelled manually verified example for presentation; never present it as a live search result.

## Important product limitations

- A seller's Clean/Clear Title wording and its presence in fetched page HTML do not prove legal title history, accident history, odometer accuracy or mechanical condition.
- Vehicle-history provider integration (e.g. NMVTIS) is not implemented.
- Poland is not a production-supported destination profile.
- The demo import estimator is `ILLUSTRATIVE_ONLY`; it does not query live TARIC/ISZTAR4 or implement the complete statutory tax calculation sequence.
- No live freight, port, broker or compliance pricing is integrated.
- The application must not invent missing rates, evidence or listing details.
