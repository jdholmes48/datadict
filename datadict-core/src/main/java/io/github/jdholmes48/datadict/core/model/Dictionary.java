package io.github.jdholmes48.datadict.core.model;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The data dictionary of one application: every persisted entity. The annotation processor builds
 * it and writes it as {@code META-INF/datadict/data-dictionary.json}.
 *
 * @param entities the entities, in a stable order chosen by the producer; names must be unique
 */
public record Dictionary(List<EntityDescriptor> entities) {

  /**
   * Validates the components and copies collections.
   *
   * @throws IllegalArgumentException if two entities share a name
   */
  public Dictionary {
    entities = Checks.copy(entities);
    Set<String> names = new HashSet<>();
    for (EntityDescriptor entity : entities) {
      if (!names.add(entity.name())) {
        throw new IllegalArgumentException("Duplicate entity name: " + entity.name());
      }
    }
  }
}
