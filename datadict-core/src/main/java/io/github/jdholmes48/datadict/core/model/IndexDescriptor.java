package io.github.jdholmes48.datadict.core.model;

import static java.lang.String.format;

import java.util.List;
import java.util.Map;

/**
 * An index on an entity. Sort direction, TTL and similar store-specific options go in {@code
 * dialectAttributes}.
 *
 * @param name the index name
 * @param fieldPaths the indexed field paths, in index order
 * @param unique whether the index enforces uniqueness
 * @param dialectAttributes store-specific detail that has no shared field
 */
public record IndexDescriptor(
    String name, List<String> fieldPaths, boolean unique, Map<String, String> dialectAttributes) {

  /**
   * Validates the components and copies collections.
   *
   * @throws IllegalArgumentException if the name is blank or no fields are given
   */
  public IndexDescriptor {
    Checks.requireText(name, "name");
    fieldPaths = Checks.copy(fieldPaths);
    if (fieldPaths.isEmpty()) {
      throw new IllegalArgumentException(format("Index %s must cover at least one field", name));
    }
    dialectAttributes = Checks.copy(dialectAttributes);
  }
}
