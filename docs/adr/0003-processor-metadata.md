# ADR 0003: How the processor builds descriptions and metadata

- **Status:** Accepted
- **Date:** 2026-12-22

## Context

The annotation processor (issue #6) turns what a dialect describes into the dictionary. Three things had no settled answer:

1. Descriptions come from Javadoc, which contains block tags, inline tags and HTML. Dialects, the testkit and the processor must all turn it into the same text, or contract tests and real builds disagree.
2. `@DataEntity` and `@DataField` carry business metadata (owner, example, internal, since) that the model could not hold.
3. The processor takes `datadict.service` and `datadict.version` options, but the dictionary had nowhere to put them, and the processor cannot read the build file.

## Decision

**Descriptions.** One function in the core, `Javadoc.toDescription`, used by the processor's and the testkit's `DialectContext.javadoc()`. It produces plain text:

- Everything from the first block tag (`@since`, `@see`, …) is dropped.
- Inline tags become their text. `{@link Type#member label}` becomes the label, or `Type.member` without one; `{@inheritDoc}` and `{@docRoot}` are dropped.
- HTML tags are removed and entities decoded, except inside inline tags, which keep their text as written.
- Whitespace collapses to single spaces; paragraphs (a blank line or `<p>`) stay separated by one blank line.

The result is not HTML. Adapters still escape it before rendering.

**Metadata.** The model gains `owner` on `EntityDescriptor`, and `owner`, `example`, `internal` and `since` on `FieldDescriptor`. Dialects leave them empty. The processor fills them, finding the annotated member through each field's `source`:

- An annotation's non-blank `description` replaces the Javadoc.
- `pii` sets the classification to `PII`, otherwise `sensitive` sets `SENSITIVE`, otherwise the dialect's classification stays.
- A field's `owner` stays empty when not set: readers inherit the entity's owner, so the dictionary shows which fields set their own.
- A field takes the strongest classification of itself and every field that contains it (`PII` over `SENSITIVE` over `NONE`), so marking an embedded object or a list marks everything inside it. A nested field can raise its own classification but never lower it. `internal` carries down the same way: a field inside an internal one is internal too.
- For a list, the list's entry (`tags`) takes the description, owner, example and since. The entry for its elements (`tags[]`) shares only the classification and `internal`, as it already shares no description.

**One dialect per type.** When more than one dialect supports a type, for example a class with both MongoDB and JPA mapping annotations, the processor reports an error on it rather than picking one. An option to choose a dialect can come later if a real case needs it.

**Service and version.** `Dictionary` gains `service` and `version`, written at the JSON root after `schemaVersion`. Both are empty when the option is not set, and the processor warns once if the service is missing. The build passes them, for example with `-Adatadict.version=${project.version}` in Maven's `compilerArgs`; the Maven plugin and Spring Boot starter can do this later.

Nothing has been released, so `schemaVersion` stays `1`.

## Consequences

- Contract tests and real builds produce the same descriptions.
- Classification and `internal` carry down into embedded objects, so personal data inside a marked object is not missed and a hidden object hides its contents. Description, owner, example and since do not carry down.
- The processor writes no file when a compilation has no entities, and none when the compilation already has errors.
- The golden file `datadict-processor/src/test/resources/golden/data-dictionary.json` fixes the end-to-end output. The test writes what it produced to `target/data-dictionary.actual.json` for review when the output changes on purpose.
