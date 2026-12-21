package io.github.jdholmes48.datadict.core.model;

import static java.lang.String.format;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * One field of an entity, including fields nested inside embedded objects and arrays.
 *
 * @param path location of the field in the entity, using dot notation for nesting and {@code []}
 *     for arrays, such as {@code shippingAddress.postalCode} or {@code items[].sku}. A list of
 *     scalars has two entries: the list itself, such as {@code tags} of type {@code ARRAY}, and
 *     {@code tags[]} with the element's type
 * @param storageName the name the store uses for the last path segment, such as {@code _id}
 * @param logicalType the store-independent type
 * @param nativeType the store's own name for the type, or empty
 * @param required whether every stored entity must have a value
 * @param classification how sensitive the data is
 * @param description human-readable description, usually from Javadoc, or empty
 * @param constraints rules the values must satisfy
 * @param deprecation present when the field is deprecated
 * @param source where the field was declared, when known
 * @param dialectAttributes store-specific detail that has no shared field
 */
public record FieldDescriptor(
    String path,
    String storageName,
    LogicalType logicalType,
    String nativeType,
    boolean required,
    Classification classification,
    String description,
    List<Constraint> constraints,
    Optional<Deprecation> deprecation,
    Optional<SourceLocation> source,
    Map<String, String> dialectAttributes) {

  // Segments contain no dots or brackets and may end in one or more "[]".
  private static final Pattern PATH = Pattern.compile("[^.\\[\\]]+(\\[])*(\\.[^.\\[\\]]+(\\[])*)*");

  /**
   * Validates the components and copies collections.
   *
   * @throws IllegalArgumentException if a name is blank or the path is malformed
   */
  public FieldDescriptor {
    Checks.requireText(path, "path");
    if (!PATH.matcher(path).matches()) {
      throw new IllegalArgumentException(format("Invalid field path: %s", path));
    }
    Checks.requireText(storageName, "storageName");
    Objects.requireNonNull(logicalType, "logicalType");
    nativeType = Checks.orEmpty(nativeType);
    classification = classification == null ? Classification.NONE : classification;
    description = Checks.orEmpty(description);
    constraints = Checks.copy(constraints);
    Objects.requireNonNull(deprecation, "deprecation");
    Objects.requireNonNull(source, "source");
    dialectAttributes = Checks.copy(dialectAttributes);
  }
}
