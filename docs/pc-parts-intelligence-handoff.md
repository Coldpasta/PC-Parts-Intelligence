# PC Parts Intelligence — session handoff

The canonical product and engineering documentation is:
- [README](../README.md)
- [MVP 0.1 specification](./pc-parts-mvp.md)
- [Engineering handover](./pc-parts-agent-handover.md)

The current product is PC Parts Intelligence only. The implementation uses SCOUT, deterministic offer validation, INVESTIGATOR, SKEPTIC and DECISION as sequential request-scoped stages. The Java package is `dev.pcpartsagent`; the Spring configuration prefix is `pcpartsagent`.

Before continuing development, fetch the latest PR #20 branch and verify its exact HEAD. Run `mvn --batch-mode --no-transfer-progress clean verify` before edits. A green mocked test suite does not establish live OpenAI/Tavily integration; follow the engineering handover for the separate live check. Never claim live integration succeeded unless the request was executed against real providers.
