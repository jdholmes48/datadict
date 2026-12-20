package io.github.jdholmes48.datadict.core.model;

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

  public IndexDescriptor {
    Checks.requireText(name, "name");
    fieldPaths = Checks.copy(fieldPaths);
    if (fieldPaths.isEmpty()) {
      throw new IllegalArgumentException("Index " + name + " must cover at least one field");
    }
    dialectAttributes = Checks.copy(dialectAttributes);
  }
}
