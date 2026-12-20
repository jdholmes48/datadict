package io.github.jdholmes48.datadict.core.model;

import java.util.Map;

/**
 * A rule a field's values must satisfy, such as {@code NotNull} or {@code Size} with {@code min}
 * and {@code max} parameters.
 *
 * @param kind the constraint name, usually the simple name of the annotation it came from
 * @param parameters constraint arguments by name, rendered as text
 */
public record Constraint(String kind, Map<String, String> parameters) {

  public Constraint {
    Checks.requireText(kind, "kind");
    parameters = Checks.copy(parameters);
  }

  /** A constraint without parameters. */
  public static Constraint of(String kind) {
    return new Constraint(kind, Map.of());
  }
}
