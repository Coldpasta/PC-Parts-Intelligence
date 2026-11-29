# PC Parts Agent — handover for the next session

Updated: 2026-11-29  
Repository: https://github.com/Coldpasta/PC-Parts-Intelligence  
Current PR: https://github.com/Coldpasta/PC-Parts-Intelligence/pull/20

## 1. Product source of truth

This repository is intended to contain only **PC Parts Agent**. The product researches PC component offers in the Polish market and returns an evidence-qualified shortlist. It is not a complete PC configurator and does not place orders.

Read first:
1. [README](../README.md) — product overview and configuration.
2. [PC Parts MVP 0.1 specification](./pc-parts-mvp.md) — scope, evidence rules, agent roles and acceptance criteria.
3. This handover — implementation state, local test procedure and next actions.

Current request-scoped flow:
1. **SCOUT** extracts GPU, CPU, DDR5 RAM and NVMe SSD offers from Tavily results.
2. **Deterministic validation** verifies category, required fields, HTTPS, exact URL provenance, price evidence and numeric price equality. Availability stays UNKNOWN unless the same source contains a recognized evidence phrase.
3. **INVESTIGATOR** compares accepted offers against the user's use case and budget.
4. **SKEPTIC** challenges weak or stale evidence, implausible prices and unsupported assumptions.
5. **DECISION** returns an evidence-qualified shortlist or explains that evidence is insufficient.

These are sequential roles, not independent background agents. The LLM cannot override deterministic offer validation.

## 2. MVP boundaries

The MVP searches four categories only: GPU, CPU, DDR5 RAM and NVMe SSD. Inputs are total budget in PLN, primary use, target resolution/workload and free-text priorities.

The service currently makes four bounded Tavily searches (up to eight results per query), removes duplicate URLs, asks SCOUT for structured offers and validates every extracted offer against retrieved source content.

Do not claim that the MVP validates motherboard/socket compatibility, PSU capacity, case clearance, cooling, BIOS support, full-build price, complete PC optimization, live checkout stock or seller price guarantees. A verified price means only that retrieved content contains the quoted price.

## 3. Current implementation state — important caveat

PR #20 is open and targets main:
- Branch: fix/openai-response-diagnostics
- Head commit at handover: ae63f5046f8630a049cad8ed7dedd1d5bd2519fa
- PR: https://github.com/Coldpasta/PC-Parts-Intelligence/pull/20

PR #20 focuses on OpenAI Responses API diagnostics:
- sends low reasoning effort;
- extracts text from typed Responses API output items;
- distinguishes refusal content;
- rejects known non-completed response statuses;
- reports safe diagnostics: response ID, status, incomplete reason, output item types and token usage;
- adds gateway tests for text extraction, incomplete output, refusal and empty response body;
- updates README and MVP specification.

**PR #20 is not the full repository cleanup.** The current tree still contains old product identifiers and vehicle-import functionality: Java package dev.carhunter, CarHunterApplication, vehicle/import domain and services, old tests and vehicle-oriented documentation. Some old classes are still compiled and tested. The next engineering task is to remove that material safely while preserving the PC Parts Agent flow. Package and configuration renaming are not yet done.

PC Parts implementation to retain and refactor:
- PcPartsInvestigationController
- PcPartsInvestigationRequest, PcPartsInvestigationReport, PcPartsOffer
- PcPartsIntelligenceService
- AgentGateway, OpenAiAgentGateway, TavilySearchGateway
- PcPartsIntelligenceServiceTest, OpenAiAgentGatewayTest
- src/main/resources/static/index.html

Active endpoint:
POST /api/pc-parts/investigations

Example request:
    {
      "budgetPln": 6000,
      "useCase": "gaming",
      "targetResolution": "1440p",
      "priorities": "Best value, quiet operation, upgradeability"
    }

## 4. Local development setup

Requirements: Java 21, Maven, OpenAI API credentials for direct local OpenAI calls, and a working Tavily Connector base URL.

The application does not automatically load a .env file. Set environment variables in the terminal from which Maven is launched.

### PowerShell (Windows)

From the repository root:

    $env:OPENAI_BASE_URL = "https://api.openai.com"
    $env:OPENAI_API_KEY = "YOUR_OPENAI_API_KEY"
    $env:OPENAI_MODEL = "gpt-5-mini"
    $env:OPENAI_MAX_OUTPUT_TOKENS = "4000"
    $env:TAVILY_BASE_URL = "YOUR_TAVILY_CONNECTOR_BASE_URL"
    $env:SERVER_PORT = "8080"

    mvn --batch-mode --no-transfer-progress clean verify
    mvn spring-boot:run

### Git Bash / macOS / Linux

    export OPENAI_BASE_URL="https://api.openai.com"
    export OPENAI_API_KEY="YOUR_OPENAI_API_KEY"
    export OPENAI_MODEL="gpt-5-mini"
    export OPENAI_MAX_OUTPUT_TOKENS="4000"
    export TAVILY_BASE_URL="YOUR_TAVILY_CONNECTOR_BASE_URL"
    export SERVER_PORT="8080"

    mvn --batch-mode --no-transfer-progress clean verify
    mvn spring-boot:run

URL behavior:
- The Java OpenAI gateway appends /v1/responses. For direct OpenAI API use OPENAI_BASE_URL=https://api.openai.com. Do not append /v1 or /v1/responses.
- For the Sprite OpenAI connector, use https://api.sprites.dev/v1/gateway/openai as the base URL (without an extra /v1). Connector credential conventions may differ; do not assume a normal OpenAI key is required there.
- TAVILY_BASE_URL is the connector base URL expected by the existing Tavily gateway. Do not append /search; the gateway owns the endpoint path.
- Never commit real API keys or connector credentials. Do not paste secrets into logs or documentation.

The tracked .env.example documents the Sprite defaults and the expected variables. Review it alongside application.yml before changing configuration.

## 5. Local test procedure

Run these steps in order.

### A. Full compile and test suite

    mvn --batch-mode --no-transfer-progress clean verify

This is the required baseline before and after code changes. It compiles the application and runs the Maven verification lifecycle. A successful build does not prove live OpenAI or Tavily calls work.

### B. Focused OpenAI gateway tests

    mvn -Dtest=OpenAiAgentGatewayTest test

These tests exercise Responses API parsing and error handling using fixture JSON. They do not call OpenAI.

### C. Focused PC Parts service tests

    mvn -Dtest=PcPartsIntelligenceServiceTest test

These tests mock Tavily and the agent gateway. They cover:
- accepting an offer when the exact source contains the quoted price;
- rejecting an offer when numeric price does not match source evidence;
- rejecting an offer whose URL was not returned by Tavily;
- not invoking later roles when no offer passes deterministic validation.

These tests are deterministic and do not require credentials or network access.

### D. Start app and check health

Run in terminal 1:

    mvn spring-boot:run

Run in terminal 2:

    curl -i http://localhost:8080/actuator/health

Expected: HTTP 200 and JSON status UP.

UI: http://localhost:8080/

If port 8080 is occupied, set SERVER_PORT to another value and use that port in the URLs.

### E. Live end-to-end investigation

Do this only after tests pass and environment variables are configured. It calls real providers and may consume OpenAI/Tavily quota.

PowerShell:

    $body = @{
      budgetPln = 6000
      useCase = "gaming"
      targetResolution = "1440p"
      priorities = "Best value, quiet operation, upgradeability"
    } | ConvertTo-Json

    Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/pc-parts/investigations" -ContentType "application/json" -Body $body

Git Bash / macOS / Linux:

    curl -i -X POST "http://localhost:8080/api/pc-parts/investigations" \
      -H "Content-Type: application/json" \
      -d '{
        "budgetPln": 6000,
        "useCase": "gaming",
        "targetResolution": "1440p",
        "priorities": "Best value, quiet operation, upgradeability"
      }'

Expected successful response: HTTP 201 and a structured report containing request, verified offers, investigator analysis, skeptic review, decision, activity trace and diagnostics. A response with no offers and an explicit insufficient-evidence explanation is valid; never fabricate offers to force a recommendation.

If the live request fails:
1. Capture HTTP status and the full application exception message, with credentials redacted.
2. Identify the failing stage: Tavily search, SCOUT response parsing, deterministic validation, INVESTIGATOR, SKEPTIC or DECISION.
3. For OpenAI failures, inspect response ID, status, incomplete reason, output item types and token usage.
4. Do not log full prompts, retrieved source corpus, raw response bodies or secrets.
5. Reproduce the issue with a focused unit test before changing parsing or validation.

## 6. Verified vs not verified at handover

Verified by repository inspection:
- PC Parts endpoint and service exist.
- Four-category search and deterministic evidence validation are implemented.
- Service tests mock Tavily and agent gateways.
- PR #20 contains OpenAI response diagnostics and focused gateway tests.
- CI workflow runs mvn --batch-mode --no-transfer-progress clean verify for pull requests to main.

Not verified at handover:
- A fresh local mvn clean verify on the current PR head.
- A successful live end-to-end investigation through the application after PR #20.
- CI result for the current PR head.
- Completion of repository-wide removal of old product references and implementation.

Earlier direct connector checks returned HTTP 200 for Sprite /v1/models and /v1/responses, and Tavily connector calls succeeded. Those checks do not prove the full Spring application flow works.

## 7. Next-session execution plan

Do these in order:

1. Fetch latest main and PR #20 head; confirm branch and PR status before editing.
2. Run mvn --batch-mode --no-transfer-progress clean verify on PR #20 head and record the actual result.
3. Remove old vehicle/import functionality: legacy controllers, services, domain models, calculators, destination profiles, old tests and vehicle-specific docs. Do not delete shared agent abstractions or PC Parts classes.
4. Rename Java namespace from dev.carhunter to a product-specific namespace such as dev.pcpartsagent. Update package declarations, imports, source paths and tests.
5. Rename CarHunterApplication to PcPartsAgentApplication.
6. Rename the carhunter.* Spring configuration prefix and update every @Value binding consistently.
7. Update Maven groupId and remaining project metadata.
8. Replace legacy docs with a coherent PC Parts Agent documentation set: requirements, architecture, backlog, progress and demo guidance. Do not retain old vehicle-import specs as historical documents if the requirement is zero references.
9. Search the entire repository for old identifiers and domain terms, including case variants. Review all matches manually.
10. Run full Maven verification, then the live end-to-end investigation and inspect the UI.
11. Update PR #20 description so it accurately describes the complete diff. Do not merge until cleanup and tests are verified.

Useful searches after cleanup:

    git grep -niE 'car.?hunter|vehicle|automotive|import.?cost|tariff|customs|landed.?cost'
    git grep -niE 'dev\.carhunter|carhunter\.'

Review matches manually. Generic words such as import may occur in Java import statements; do not remove valid Java syntax. Remove old product concepts and identifiers, not legitimate component-related code.

## 8. Working rules

- Treat PC Parts MVP 0.1 and README as the product source of truth.
- Inspect actual code before deciding whether a reported issue is valid.
- Do not claim tests, CI or live provider flows passed unless the current commit was actually tested.
- Keep source provenance and deterministic price validation authoritative.
- Prefer explicit insufficient evidence over inferred prices or invented offers.
- Distinguish mocked tests, local health checks and live provider end-to-end tests.
