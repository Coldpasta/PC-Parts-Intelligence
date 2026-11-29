# PC Parts Intelligence

Evidence-grounded PC component research assistant. The application searches Polish retail sources through the configured Tavily connector, extracts candidate offers with SCOUT, applies deterministic source/price checks, and then uses INVESTIGATOR, SKEPTIC and DECISION roles to produce a qualified shortlist.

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

## Agent workflow

1. **SCOUT** extracts candidate offers as JSON from bounded Tavily evidence.
2. **Deterministic validation** checks category, URL provenance, HTTPS, exact price evidence and availability evidence.
3. **INVESTIGATOR** compares accepted offers to user criteria.
4. **SKEPTIC** challenges stale sources, weak evidence and unsupported assumptions.
5. **DECISION** creates an evidence-qualified shortlist.

These are sequential roles in one bounded investigation, not autonomous background agents. Deterministic validation remains outside the LLM workflow and cannot be overridden by agent output.

## OpenAI integration

The application uses the OpenAI Responses API. Configure `OPENAI_BASE_URL`, `OPENAI_API_KEY` (only for direct OpenAI access or when required by the gateway), `OPENAI_MODEL` and `OPENAI_MAX_OUTPUT_TOKENS`. The Java client appends `/v1/responses`; therefore use `https://api.openai.com` for direct API access or the Sprite connector base URL `https://api.sprites.dev/v1/gateway/openai`, without adding another `/v1`.

Responses are parsed from typed output items. Refusals and incomplete responses are distinguished from empty output. Safe diagnostics include response ID, status, incomplete reason, output item types and token usage. Full prompts and raw provider responses are not logged.

## Configuration

- `OPENAI_BASE_URL`, `OPENAI_API_KEY`, `OPENAI_MODEL`, `OPENAI_MAX_OUTPUT_TOKENS`
- `TAVILY_BASE_URL` (connector base URL, without `/search`)
- `SERVER_PORT` (default 8080)

The application does not automatically load a `.env` file. Export variables in the terminal running Maven or configure them in your IDE/deployment environment.

## Local verification

Requirements: Java 21 and Maven.

```bash
mvn --batch-mode --no-transfer-progress clean verify
mvn -Dtest=OpenAiAgentGatewayTest test
mvn -Dtest=PcPartsIntelligenceServiceTest test
mvn spring-boot:run
```

Health: `http://localhost:8080/actuator/health`  
UI: `http://localhost:8080/`

The automated tests use fixtures and mocks; they do not consume provider quota. A live investigation calls Tavily and OpenAI and may consume quota. See [the detailed handover](docs/pc-parts-agent-handover.md) for PowerShell and curl examples.

## Limitations

This is a research MVP, not a complete PC configurator. It researches GPU, CPU, RAM and SSD only. It does not validate motherboard/socket compatibility, PSU capacity, case clearance, cooling, BIOS support, total build price or live checkout stock. Retrieved price evidence is not a seller price guarantee.
