package io.github.jdholmes48.datadict.core.model;

import static java.lang.String.format;

import java.util.Comparator;
import java.util.List;

/**
 * The data dictionary of one application: every persisted entity. The annotation processor builds
 * it and writes it as {@code META-INF/datadict/data-dictionary.json}.
 *
 * @param service the name of the application, or empty when the build does not set it
 * @param version the application version, or empty when the build does not set it
 * @param entities the entities, sorted by name so that output does not depend on compile order;
 *     names must be unique
 */
public record Dictionary(String service, String version, List<EntityDescriptor> entities) {

  /**
   * Validates the components, copies collections and sorts entities by name.
   *
   * @throws IllegalArgumentException if two entities share a name
   */
  public Dictionary {
    service = Checks.orEmpty(service);
    version = Checks.orEmpty(version);
    entities =
        Checks.copy(entities).stream()
            .sorted(Comparator.comparing(EntityDescriptor::name))
            .toList();

    String prev = null;
    for (EntityDescriptor entity : entities) {
      if (entity.name().equals(prev)) {
        throw new IllegalArgumentException(format("Duplicate entity name: %s", entity.name()));
      }
      prev = entity.name();
    }
  }
}
