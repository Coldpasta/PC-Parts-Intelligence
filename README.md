# PC Parts Intelligence

Evidence-grounded PC component research assistant. The application searches Polish retail sources through the existing Tavily connector, extracts candidate offers with a SCOUT agent, applies deterministic source/price checks, and then uses INVESTIGATOR, SKEPTIC and DECISION roles to produce a qualified shortlist.

## MVP scope

- Four bounded searches: GPU, CPU, DDR5 RAM and NVMe SSD.
- User inputs: total budget in PLN, primary use, target resolution/workload and priorities.
- Exact source URL provenance: an offer must reference a URL returned by Tavily.
- Price verification: the quoted price must appear in retrieved source content and numerically match the extracted PLN amount.
- Availability is reported only when a supporting phrase is present in the same source; otherwise it remains UNKNOWN.
- No recommendation is generated when no offer passes deterministic validation.

## API

`POST /api/pc-parts/investigations`

```json
{
  "budgetPln": 6000,
  "useCase": "gaming",
  "targetResolution": "1440p",
  "priorities": "Best value, quiet operation, upgradeability"
}
```

The response contains verified offers, source evidence, investigation, skeptic review, recommendation, activity trace and search diagnostics.

## Agent workflow

1. **SCOUT** extracts candidate offers as JSON from bounded Tavily evidence.
2. **Deterministic validation** checks category, URL provenance, HTTPS, exact price evidence and availability evidence.
3. **INVESTIGATOR** compares accepted offers to user criteria.
4. **SKEPTIC** challenges stale sources, weak evidence and unsupported assumptions.
5. **DECISION** creates an evidence-qualified shortlist.

These are sequential roles in one bounded investigation, not autonomous background agents. Deterministic validation remains outside the LLM workflow and cannot be overridden by agent output.

## OpenAI integration diagnostics

The application uses the OpenAI Responses API. The configured base URL must be the Sprite connector base path without a trailing `/v1`, because the Java client appends `/v1/responses`. Configure `OPENAI_BASE_URL`, `OPENAI_API_KEY` (placeholder `sprites` for the connector) and `OPENAI_MODEL`.

Agent requests set low reasoning effort to reserve output budget for structured role output. If a response contains no text, the gateway reports response ID, status, incomplete reason, output item types and token usage. It does not log the full prompt or raw response.

## Important limitations

This is a research MVP, not a complete PC configurator. It currently researches GPU, CPU, RAM and SSD only. It does not validate motherboard/socket compatibility, PSU capacity, case clearance, cooling, BIOS support, total build price or live checkout stock. Search results may include category pages, comparison pages or stale content; source type and freshness must be checked before purchase. The price check proves that the retrieved content contains the quoted price, not that the seller will honor it.

## Configuration

- `OPENAI_BASE_URL`, `OPENAI_API_KEY`, `OPENAI_MODEL`, `OPENAI_MAX_OUTPUT_TOKENS`
- `TAVILY_BASE_URL` (existing Fly.io Tavily Connector base URL, without `/search`)
- `SERVER_PORT` (default 8080)

Java 21 and Maven are required. Run `mvn spring-boot:run`.
