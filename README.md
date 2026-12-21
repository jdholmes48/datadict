<p align="center"><img src="docs/assets/datadict-banner.png" alt="datadict: build-time data dictionary for your persistence model"></p>

**datadict** generates a data dictionary of your persistence model at build time.

datadict reads your entity classes while they compile and produces a dictionary of every collection or table, field, type, constraint, index and relationship, with descriptions taken from your Javadoc. It serves that dictionary through a secure browser UI and API, fails CI on breaking schema changes, and exposes it to coding agents over MCP.

> **Status: early development.** Nothing is released yet. MongoDB (Spring Data) is the first supported database; JPA follows.

## Planned features

- **Compile-time generation.** An annotation processor builds the dictionary from your mapping annotations and Javadoc. No running application or database needed.
- **Secure browser UI and REST API.** Off by default, behind Spring Security, with a restricted view that hides PII markers and internal details.
- **Schema change detection in CI.** A Maven plugin compares each build with the last release and fails on breaking changes such as removed or renamed fields.
- **Drift detection.** Compares the indexes your code declares with the ones that actually exist in the database.
- **MCP server.** Lets coding agents look up what a field means, who owns it and whether it holds PII.

## Design

datadict uses a ports-and-adapters architecture. The core has no framework or database dependencies, and each database is a separate adapter, so new databases plug in without changing the core. See [ADR 0001](docs/adr/0001-ports-and-adapters.md).

| Module | Purpose |
| --- | --- |
| `datadict-annotations` | Optional `@DataField` and `@DataEntity` metadata |
| `datadict-core` | Canonical model, ports, diff engine, redaction policy |
| `datadict-processor` | Compile-time generator |
| `datadict-dialect-mongo` | Spring Data MongoDB support |
| `datadict-testkit` | Contract tests every database dialect must pass |
| `datadict-bom` | Bill of materials for aligning module versions |

## Building

Requires Java 21 or newer.

```bash
./mvnw verify
```

If the formatting check fails, run `./mvnw spotless:apply` and commit the result.

## Security

See [SECURITY.md](SECURITY.md) for how to report a vulnerability.

## License

[Apache License 2.0](LICENSE)
