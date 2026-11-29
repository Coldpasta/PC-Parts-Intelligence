# PC Parts Agent — engineering handover

Updated: 2026-11-29  
Repository: https://github.com/Coldpasta/PC-Parts-Intelligence  
Active PR: https://github.com/Coldpasta/PC-Parts-Intelligence/pull/20  
Working branch: `fix/openai-response-diagnostics`

## Product source of truth

The repository contains only PC Parts Intelligence. Do not reintroduce vehicle-import workflows, identifiers, classes or documentation.

Read in this order:
1. [README](../README.md) — setup and product overview.
2. [MVP 0.1 specification](./pc-parts-mvp.md) — product scope and acceptance criteria.
3. This handover — code structure, verification and live test procedure.

## Architecture

Request flow:
1. `PcPartsInvestigationController` accepts `POST /api/pc-parts/investigations`.
2. `PcPartsIntelligenceService` performs four bounded Tavily searches (GPU, CPU, DDR5 RAM, NVMe SSD).
3. SCOUT extracts structured candidate offers from retrieved evidence.
4. Deterministic validation checks category, required fields, HTTPS, exact Tavily URL provenance and exact price evidence/numeric price equality. Availability remains UNKNOWN without matching evidence.
5. INVESTIGATOR, SKEPTIC and DECISION run sequentially only when at least one offer passes validation.
6. The API returns the report, source evidence, activity and diagnostics. The UI is served from `src/main/resources/static/index.html`.

These are sequential request-scoped roles, not autonomous background agents. LLM output cannot override deterministic validation.

## Package and runtime

- Java namespace: `dev.pcpartsagent`
- Main class: `dev.pcpartsagent.PcPartsAgentApplication`
- Maven artifact: `dev.pcpartsagent:pc-parts-intelligence:0.1.0-SNAPSHOT`
- Spring configuration prefix: `pcpartsagent`
- Java: 21
- Maven: required

## Environment variables

The app does not load `.env` automatically. Export variables in the same shell that starts Maven.

PowerShell:
```powershell
$env:OPENAI_BASE_URL = "https://api.openai.com"
$env:OPENAI_API_KEY = "YOUR_OPENAI_API_KEY"
$env:OPENAI_MODEL = "gpt-5-mini"
$env:OPENAI_MAX_OUTPUT_TOKENS = "4000"
$env:TAVILY_BASE_URL = "YOUR_TAVILY_CONNECTOR_BASE_URL"
$env:SERVER_PORT = "8080"
```

Git Bash/macOS/Linux:
```bash
export OPENAI_BASE_URL="https://api.openai.com"
export OPENAI_API_KEY="YOUR_OPENAI_API_KEY"
export OPENAI_MODEL="gpt-5-mini"
export OPENAI_MAX_OUTPUT_TOKENS="4000"
export TAVILY_BASE_URL="YOUR_TAVILY_CONNECTOR_BASE_URL"
export SERVER_PORT="8080"
```

For the Sprite OpenAI connector, use `OPENAI_BASE_URL=https://api.sprites.dev/v1/gateway/openai`. The client appends `/v1/responses`; do not append another `/v1`. Follow the connector's credential convention; leave `OPENAI_API_KEY` unset when the gateway injects credentials. For direct OpenAI API use `https://api.openai.com` and a project key.

`TAVILY_BASE_URL` is the Tavily connector base URL without `/search`; the gateway appends that path. Never commit credentials or paste them into logs.

## Local test procedure

Run from repository root.

1. Full compile and unit/integration test suite:
```bash
mvn --batch-mode --no-transfer-progress clean verify
```

2. OpenAI response parsing tests (fixture-only; no network):
```bash
mvn -Dtest=OpenAiAgentGatewayTest test
```

3. PC Parts service tests (mock Tavily and agent gateway; no network):
```bash
mvn -Dtest=PcPartsIntelligenceServiceTest test
```

4. Start application:
```bash
mvn spring-boot:run
```

5. Health check (second terminal):
```bash
curl -i http://localhost:8080/actuator/health
```
Expected: HTTP 200 and JSON `{"status":"UP"}`. UI: http://localhost:8080/.

6. Live end-to-end investigation (only after steps 1–5; calls real providers and consumes quota).

PowerShell:
```powershell
$body = @{
  budgetPln = 6000
  useCase = "gaming"
  targetResolution = "1440p"
  priorities = "Best value, quiet operation, upgradeability"
} | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/pc-parts/investigations" -ContentType "application/json" -Body $body
```

Git Bash/macOS/Linux:
```bash
curl -i -X POST "http://localhost:8080/api/pc-parts/investigations" \
  -H "Content-Type: application/json" \
  -d '{"budgetPln":6000,"useCase":"gaming","targetResolution":"1440p","priorities":"Best value, quiet operation, upgradeability"}'
```

Expected successful response: HTTP 201 with request criteria, offers, investigation, skeptic review, recommendation, activity and search diagnostics. Zero accepted offers with an explicit insufficient-evidence explanation is also a valid result; do not fabricate offers.

## Troubleshooting and safety

If live investigation fails, record HTTP status, failing stage and safe OpenAI diagnostics (response ID, status, incomplete reason, output item types and token counts). Redact credentials. Never log full prompts, retrieved source corpus, encrypted reasoning or raw response bodies. Reproduce parsing/validation defects with focused fixture tests before changing logic.

A verified price means only that retrieved content contains the quoted amount. This MVP does not validate full-build compatibility, motherboard/socket, PSU, case clearance, cooling, BIOS, total build price, checkout stock or seller guarantees.

## Verification status

Do not describe a test, CI run, health check or live provider flow as successful unless it was executed on the current branch head. CI runs `mvn --batch-mode --no-transfer-progress clean verify` for pull requests to `main`.

After any refactor:
- run the full Maven verification;
- inspect CI for the exact resulting HEAD;
- run health check;
- run one live investigation with working OpenAI and Tavily connector credentials;
- inspect the UI and report;
- search the repository for obsolete product identifiers and terms.

## Deployment note

The Fly app identifier in `fly.toml` is now `pc-parts-intelligence`. Before deploying, ensure that Fly.io app exists or intentionally update the deployment target. Do not silently deploy to the former product's app.
