package io.github.jdholmes48.datadict.core.model;

/**
 * Where a model element was declared in the application's source.
 *
 * @param typeName fully qualified name of the declaring class
 * @param memberName the field or accessor name, or empty when the location is the class itself
 */
public record SourceLocation(String typeName, String memberName) {

  public SourceLocation {
    Checks.requireText(typeName, "typeName");
    memberName = Checks.orEmpty(memberName);
  }

  /** The location of a class itself. */
  public static SourceLocation ofType(String typeName) {
    return new SourceLocation(typeName, "");
  }
}
