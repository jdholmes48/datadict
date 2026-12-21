# ADR 0002: Hand-written JSON serialization in the core

- **Status:** Accepted
- **Date:** 2026-12-20

## Context

The annotation processor writes the dictionary to `META-INF/datadict/data-dictionary.json`, and later modules read it back: the Spring Boot starter, the Maven plugin and the MCP server. Something has to turn the canonical model into JSON and back.

`datadict-core` must have no third-party dependencies (ADR 0001). The processor runs inside every user's compiler, so anything it pulls in also lands on their annotation processor path, where version clashes are hard to diagnose.

The format is small: objects, arrays, strings, booleans and one integer. It must be deterministic, so diffs between builds show only real schema changes.

Options considered:

1. **Jackson as a regular dependency of core.** Mature and fast, but breaks the no-dependency rule for every user.
2. **Jackson as an optional or shaded dependency.** Optional means core cannot rely on it at runtime. Shading avoids clashes but adds a relocation step to the build, adds about 2 MB to the jar, and still needs explicit configuration for key order and sorted maps.
3. **A small hand-written writer and reader in core.** A few hundred lines, no dependencies, with deterministic output built into its design.

## Decision

Write and read JSON with hand-written code in `io.github.jdholmes48.datadict.core.json`. `DictionaryJson` is the public entry point; the parser and writer are package-private.

- The document has a top-level `schemaVersion`, starting at `1`. The reader rejects any other version.
- Output is deterministic. Keys appear in a fixed order; `Dictionary` sorts entities by name; fields, indexes, relationships and constraints keep the model's order; maps are sorted by key. Text is UTF-8, pretty-printed with two-space indentation and ends with a newline.
- Every field is written, with `null` for an absent optional value and empty strings, arrays and objects for empty values, so the document shape never changes.
- The reader ignores unknown keys, so a newer writer can add optional data without a version bump. Missing keys fall back to the model's defaults, or fail where the model requires a value.
- The parser is strict: it rejects duplicate keys, trailing content and nesting deeper than 64 levels.

## Consequences

- Core stays dependency-free, and the processor adds nothing to users' annotation processor path.
- We own a JSON parser. It is covered by round-trip, golden-file and invalid-input tests. It treats its input as untrusted, because a baseline file may come from another build or be edited by hand: errors are reported as `IllegalArgumentException`, never as a crash or a hang.
- Changing the format means changing the golden file under `datadict-core/src/test/resources/json/`. A change that older readers cannot handle bumps `schemaVersion`.
- If a later module needs general-purpose JSON (for REST or MCP), it can use Jackson in that adapter module; the core format does not depend on that choice.
