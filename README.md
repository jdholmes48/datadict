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

## Usage

Nothing is published to Maven Central yet. To try datadict, build it from source with `./mvnw install`, then use version `0.1.0-SNAPSHOT`.

**1. Add the annotation processor and the MongoDB dialect** to the compiler plugin, and the optional annotations as a `provided` dependency. Spring Data does not need to be on the processor path: the dialect reads its annotations by name.

```xml
<dependencies>
  <dependency>
    <groupId>io.github.jdholmes48</groupId>
    <artifactId>datadict-annotations</artifactId>
    <version>0.1.0-SNAPSHOT</version>
    <scope>provided</scope>
  </dependency>
</dependencies>

<build>
  <plugins>
    <plugin>
      <groupId>org.apache.maven.plugins</groupId>
      <artifactId>maven-compiler-plugin</artifactId>
      <configuration>
        <annotationProcessorPaths>
          <path>
            <groupId>io.github.jdholmes48</groupId>
            <artifactId>datadict-processor</artifactId>
            <version>0.1.0-SNAPSHOT</version>
          </path>
          <path>
            <groupId>io.github.jdholmes48</groupId>
            <artifactId>datadict-dialect-mongo</artifactId>
            <version>0.1.0-SNAPSHOT</version>
          </path>
        </annotationProcessorPaths>
        <compilerArgs>
          <arg>-Adatadict.service=${project.artifactId}</arg>
          <arg>-Adatadict.version=${project.version}</arg>
        </compilerArgs>
      </configuration>
    </plugin>
  </plugins>
</build>
```

If you list other annotation processors, such as Lombok, add them to the same `annotationProcessorPaths`.

**2. Annotate your entities.** Descriptions come from Javadoc. `@DataEntity` and `@DataField` are optional and add what the mapping cannot say: owners, PII markers and examples.

```java
/** Someone who buys from the shop. */
@DataEntity(owner = "customers-team")
@Document("customers")
public class Customer {
  @Id private String id;

  /** How to reach the customer and send receipts. */
  @DataField(pii = true, example = "someone@example.com")
  @Indexed(unique = true)
  private String email;
}
```

Examples must be obviously fake. The build fails on values that look like real email addresses, phone numbers, Social Security numbers or card numbers; see `@DataField.example()` for the rules.

**3. Compile.** `./mvnw compile` writes the dictionary to `target/classes/META-INF/datadict/data-dictionary.json`, so it ships inside your JAR:

```json
{
  "schemaVersion": 1,
  "service": "shop",
  "version": "1.4.0",
  "entities": [
    {
      "name": "Customer",
      "storageName": "customers",
      "description": "Someone who buys from the shop.",
      "owner": "customers-team",
      "fields": [
        {
          "path": "email",
          "storageName": "email",
          "logicalType": "STRING",
          "classification": "PII",
          "description": "How to reach the customer and send receipts.",
          "example": "someone@example.com",
          ...
        }
      ],
      "indexes": [{ "name": "email", "fieldPaths": ["email"], "unique": true, ... }],
      ...
    }
  ]
}
```

The output is abbreviated here; every key is always written, so the file's shape never changes. The same sources always produce byte-identical output, so the file diffs cleanly between builds.

## Design

datadict uses a ports-and-adapters architecture. The core has no framework or database dependencies, and each database is a separate adapter, so new databases plug in without changing the core. See [ADR 0001](docs/adr/0001-ports-and-adapters.md).

| Module | Purpose |
| --- | --- |
| `datadict-annotations` | Optional `@DataField` and `@DataEntity` metadata |
| `datadict-core` | Canonical model, ports, diff engine, redaction policy, example linter |
| `datadict-processor` | Compile-time generator |
| `datadict-dialect-mongo` | Spring Data MongoDB support |
| `datadict-testkit` | Contract tests every database dialect must pass |
| `datadict-spring-boot-starter` | Spring Boot auto-configuration for the UI and REST API (off by default) |
| `datadict-sample-app` | Example Spring Boot app (not published) |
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
