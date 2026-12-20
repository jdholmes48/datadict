package io.github.jdholmes48.datadict.core.model;

import java.util.Comparator;
import java.util.List;

/**
 * The data dictionary of one application: every persisted entity. The annotation processor builds
 * it and writes it as {@code META-INF/datadict/data-dictionary.json}.
 *
 * @param entities the entities, sorted by name so that output does not depend on compile order;
 *     names must be unique
 */
public record Dictionary(List<EntityDescriptor> entities) {

  /**
   * Validates the components, copies collections and sorts entities by name.
   *
   * @throws IllegalArgumentException if two entities share a name
   */
  public Dictionary {
    entities =
        Checks.copy(entities).stream()
            .sorted(Comparator.comparing(EntityDescriptor::name))
            .toList();
    for (int i = 1; i < entities.size(); i++) {
      if (entities.get(i).name().equals(entities.get(i - 1).name())) {
        throw new IllegalArgumentException("Duplicate entity name: " + entities.get(i).name());
      }
    }
  }
}
