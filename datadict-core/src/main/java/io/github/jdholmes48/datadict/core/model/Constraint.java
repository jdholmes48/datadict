package io.github.jdholmes48.datadict.core.model;

import java.util.Map;

/**
 * A rule a field's values must satisfy, such as {@code NotNull} or {@code Size} with {@code min}
 * and {@code max} parameters.
 *
 * @param kind the constraint name: the simple name for Jakarta Validation's own constraints, such
 *     as {@code NotNull}, and the fully qualified annotation name for custom ones
 * @param parameters constraint arguments by name, rendered as text. Only arguments set in source
 *     appear; a missing one has the annotation's default, so {@code Size} with only {@code max} has
 *     the default {@code min}
 */
public record Constraint(String kind, Map<String, String> parameters) {

  /**
   * Validates the components and copies collections.
   *
   * @throws IllegalArgumentException if kind is blank
   */
  public Constraint {
    Checks.requireText(kind, "kind");
    parameters = Checks.copy(parameters);
  }

  /**
   * A constraint without parameters.
   *
   * @param kind the constraint name
   * @return the constraint
   */
  public static Constraint of(String kind) {
    return new Constraint(kind, Map.of());
  }
}
