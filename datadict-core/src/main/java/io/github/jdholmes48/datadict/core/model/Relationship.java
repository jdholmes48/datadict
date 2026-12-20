package io.github.jdholmes48.datadict.core.model;

import java.util.Map;

/**
 * A reference from a field of one entity to another entity.
 *
 * @param fieldPath path of the referencing field; a path ending in {@code []} means many
 * @param targetEntity {@link EntityDescriptor#name()} of the referenced entity
 * @param dialectAttributes store-specific detail, such as whether the reference is loaded lazily
 */
public record Relationship(
    String fieldPath, String targetEntity, Map<String, String> dialectAttributes) {

  /**
   * Validates the components and copies collections.
   *
   * @throws IllegalArgumentException if the field path or target is blank
   */
  public Relationship {
    Checks.requireText(fieldPath, "fieldPath");
    Checks.requireText(targetEntity, "targetEntity");
    dialectAttributes = Checks.copy(dialectAttributes);
  }
}
