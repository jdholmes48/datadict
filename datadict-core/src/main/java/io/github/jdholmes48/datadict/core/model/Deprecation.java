package io.github.jdholmes48.datadict.core.model;

/**
 * Marks an entity or field as deprecated.
 *
 * @param reason why it is deprecated and what to use instead, or empty
 * @param since the version it was deprecated in, or empty
 */
public record Deprecation(String reason, String since) {

  /** Validates the components and copies collections. */
  public Deprecation {
    reason = Checks.orEmpty(reason);
    since = Checks.orEmpty(since);
  }
}
