package io.github.jdholmes48.datadict.core.model;

import static java.lang.String.format;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Shared null handling for the model's compact constructors. */
final class Checks {

  private Checks() {}

  static String requireText(String value, String name) {
    Objects.requireNonNull(value, name);
    if (value.isBlank()) {
      throw new IllegalArgumentException(format("%s must not be blank", name));
    }
    return value;
  }

  static String orEmpty(String value) {
    return value == null ? "" : value;
  }

  /** Copies to an unmodifiable list; {@code null} becomes empty, {@code null} elements throw. */
  static <T> List<T> copy(List<T> list) {
    return list == null ? List.of() : List.copyOf(list);
  }

  /**
   * Copies to an unmodifiable map; {@code null} becomes empty, {@code null} keys or values throw.
   */
  static Map<String, String> copy(Map<String, String> map) {
    return map == null ? Map.of() : Map.copyOf(map);
  }
}
