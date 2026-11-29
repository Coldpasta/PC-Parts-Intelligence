# PC Parts Intelligence — MVP 0.1

## Goal
Turn product search into an evidence-backed purchasing decision. The system must prefer an honest "not enough evidence" result over an invented offer or recommendation.

## User input
- Total budget in PLN
- Primary use (gaming, streaming, development, content creation, workstation/AI)
- Target resolution or workload
- Free-text priorities

## Search scope
Four bounded Tavily searches: GPU, CPU, DDR5 RAM and NVMe SSD. Each query requests at most eight results. Exact duplicate URLs are removed before agent extraction.

## Agent workflow
1. SCOUT extracts candidate offers as JSON from retrieved title, URL and content.
2. Deterministic validation checks category, required fields, public HTTPS URL, exact URL provenance, price quote substring and numeric price equality.
3. INVESTIGATOR compares accepted offers to user criteria without inventing benchmarks or compatibility.
4. SKEPTIC challenges stale or weak sources, unsupported claims and missing checks.
5. DECISION produces a qualified shortlist or says evidence is insufficient.

## Evidence contract
- Every accepted offer must use a URL returned by Tavily, unchanged.
- Price evidence must be copied from that URL's retrieved content and parse to the same PLN amount as the extracted price.
- Availability is UNKNOWN unless a quoted availability phrase is present in the same source and matches a recognized status.
- Agent-generated text cannot override deterministic validation.
- The UI must show the source link and evidence quote.

## Explicit non-goals
No complete compatibility validation, motherboard selection, PSU sizing, case clearance, cooling/BIOS validation, full-build price optimization, live checkout or stock guarantee, seller contact, purchase or payment flow.

## Acceptance criteria
- API accepts valid budget/use-case/resolution criteria and returns a structured report.
- Four category searches are executed.
- Offers with unreturned URLs or mismatched price evidence are rejected.
- No investigator/skeptic/decision calls occur when no offers pass validation.
- UI renders offers, source evidence, role outputs and search diagnostics.
- Tests cover valid evidence, URL provenance failure and price mismatch.
