# ADR 0001: Ports and adapters, with compile-time generation

- **Status:** Accepted
- **Date:** 2026-12-20

## Context

datadict documents an application's persistence model. Version 1 targets Spring Data MongoDB, but the same need exists for JPA and other stores, and the project should support them without a rewrite.

There are two broad ways to gather the model: inspect classes at runtime through reflection and a running Spring context, or read source elements at compile time. Runtime reflection loses Javadoc, needs the application to start, and ties the library to Spring. Compile time keeps Javadoc and needs nothing running, but there is no Spring context, no database and no loaded application classes.

## Decision

1. **Ports and adapters.** `datadict-core` holds a database-neutral canonical model and the ports. It depends on no framework or database; an ArchUnit test fails the build if that changes.
   - Driven ports, implemented by adapters: `MappingDialect` (reads mapping annotations), `SchemaIntrospector` (reads a live database), `BaselineStore` (loads a previous dictionary).
   - Driving ports, called by adapters: `GenerateDictionary`, `QueryDictionary`, `DiffDictionaries`, `DetectDrift`.
2. **Compile-time generation.** An annotation processor builds the dictionary. Dialects read annotations as `AnnotationMirror`s matched by fully qualified name through `javax.lang.model`, never through reflection, and are discovered with `ServiceLoader`.
3. **An escape hatch for store-specific detail.** Model elements carry `nativeType` and a `dialectAttributes` map, so features unique to one store (such as MongoDB TTL indexes) do not widen the shared model.
4. **Contract tests.** `datadict-testkit` defines fixture entities and contract tests that every dialect must pass.

## Consequences

- Adding a database means adding an adapter module; the core does not change. The JPA dialect in phase 6 is the test of this.
- Dialect code is harder to write than reflection-based code, because it works with compiler types rather than classes.
- Redaction lives in the core's `QueryDictionary`, so every adapter (UI, REST, MCP) receives already-filtered data.
- The dictionary is available without starting the application, which makes the CI diff in phase 3 cheap.
