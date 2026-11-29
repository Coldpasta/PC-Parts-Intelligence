# PC Parts Intelligence — current session handoff

Updated: 2026-11-29

## Product direction

The active product is **PC Parts Intelligence**, not the former Car Hunter US vehicle-import product.

Current scope is defined by:
- [README](../README.md)
- [PC Parts MVP 0.1](./pc-parts-mvp.md)

The old [Car Hunter v0.2 specification](./spec-v0.2.md), [progress log](./progress-v0.2.md) and [session handoff](./session-handoff-v0.2.md) are retained as historical documents and marked superseded. Do not use their vehicle-agent workflow as the current implementation target.

## Current agent workflow

1. **SCOUT** — extract GPU, CPU, DDR5 RAM and NVMe SSD offers from Tavily search evidence.
2. **Deterministic validation** — enforce category, URL provenance, HTTPS, price quote and numeric price equality.
3. **INVESTIGATOR** — compare validated offers with the requested use case and budget.
4. **SKEPTIC** — challenge evidence quality, freshness, prices and assumptions.
5. **DECISION** — produce a qualified shortlist or report insufficient evidence.

These are sequential request-scoped roles. Deterministic validation remains authoritative and cannot be overridden by an LLM.

## Current integration diagnosis

- Sprite OpenAI gateway was verified directly: `GET /v1/models` and `POST /v1/responses` both returned HTTP 200.
- `gpt-5-mini` returned a completed response containing `output_text` in the direct test.
- Tavily connector is configured and the application health endpoint starts successfully.
- The live application request previously failed at SCOUT with a generic "OpenAI returned no text output" message.
- Root cause is not yet proven. A likely possibility is a Responses API result containing only reasoning output or an incomplete result after consuming the output-token budget.

## Current branch

Branch: `fix/openai-response-diagnostics`

Changes in this branch:
- Send low reasoning effort for role tasks to leave more of the output budget for structured output.
- Parse typed Responses API output items, including refusal items.
- When no text exists, include response ID, status, incomplete reason, model, output item types and input/output/reasoning token usage in the exception.
- Avoid logging full prompts, raw response bodies or encrypted reasoning content.
- Add tests for text extraction, incomplete responses, refusals and empty response bodies.
- Align README and PC Parts MVP docs with this behavior and mark legacy Car Hunter docs as superseded.

## Verification still required

Run `mvn --batch-mode --no-transfer-progress clean verify` on this branch, then perform one live investigation with the Sprite OpenAI and Tavily connectors. The live SCOUT failure is not considered resolved until the report returns successfully or diagnostics identify a specific failure reason.
