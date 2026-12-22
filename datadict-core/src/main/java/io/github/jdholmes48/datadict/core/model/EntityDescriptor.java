package io.github.jdholmes48.datadict.core.model;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * One persisted type: a collection, table or similar.
 *
 * @param name the logical name, usually the class's simple name; unique within a dictionary
 * @param storageName the collection or table name in the store
 * @param description human-readable description, usually from Javadoc, or empty
 * @param owner the team or person responsible for the entity's data, or empty
 * @param fields every field, nested ones included, in declaration order
 * @param indexes indexes declared on the entity
 * @param relationships references to other entities
 * @param deprecation present when the entity is deprecated
 * @param source where the entity was declared, when known
 * @param dialectAttributes store-specific detail that has no shared field
 */
public record EntityDescriptor(
    String name,
    String storageName,
    String description,
    String owner,
    List<FieldDescriptor> fields,
    List<IndexDescriptor> indexes,
    List<Relationship> relationships,
    Optional<Deprecation> deprecation,
    Optional<SourceLocation> source,
    Map<String, String> dialectAttributes) {

  /**
   * Validates the components and copies collections.
   *
   * @throws IllegalArgumentException if a name is blank
   */
  public EntityDescriptor {
    Checks.requireText(name, "name");
    Checks.requireText(storageName, "storageName");
    description = Checks.orEmpty(description);
    owner = Checks.orEmpty(owner);
    fields = Checks.copy(fields);
    indexes = Checks.copy(indexes);
    relationships = Checks.copy(relationships);
    Objects.requireNonNull(deprecation, "deprecation");
    Objects.requireNonNull(source, "source");
    dialectAttributes = Checks.copy(dialectAttributes);
  }
}
