# Contracts

Source of truth for inter-service and client-facing contracts.

- `openapi/` — one OpenAPI 3.1 document per Hypertext Transfer Protocol (HTTP) service. Endpoints land here when (or before) they are implemented; springdoc auto-generated specs at `/v3/api-docs` are validated against these files in Continuous Integration (CI).
- `events/` — JavaScript Object Notation (JSON) Schema documents for Kafka payloads. Topic ↔ schema mapping mirrors architecture-blueprint.md §6.4. Schemas are versioned by file suffix (`v1.json`, `v2.json`); breaking changes require a new version, never an in-place edit.

Producers MUST validate outgoing payloads against the schema; consumers MUST tolerate unknown fields (forward-compatible). When a new Kafka topic is introduced, add its schema here in the same Pull Request (PR) as the producer code.
