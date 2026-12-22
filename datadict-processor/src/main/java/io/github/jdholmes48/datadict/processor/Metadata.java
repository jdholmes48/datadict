package io.github.jdholmes48.datadict.processor;

import io.github.jdholmes48.datadict.annotations.DataEntity;
import io.github.jdholmes48.datadict.annotations.DataField;
import io.github.jdholmes48.datadict.core.model.Classification;
import io.github.jdholmes48.datadict.core.model.EntityDescriptor;
import io.github.jdholmes48.datadict.core.model.FieldDescriptor;
import io.github.jdholmes48.datadict.core.model.SourceLocation;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import javax.annotation.processing.ProcessingEnvironment;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.TypeElement;

/**
 * Merges {@code @DataEntity} and {@code @DataField} into what a dialect described. A dialect knows
 * only the store's mapping; this business metadata is the same for every store.
 */
final class Metadata {

  private Metadata() {}

  /**
   * Merges the annotations into an entity.
   *
   * @param examples called with each annotated member and its non-blank example, for linting
   */
  static EntityDescriptor apply(
      EntityDescriptor entity,
      TypeElement type,
      ProcessingEnvironment environment,
      BiConsumer<Element, String> examples) {
    List<FieldDescriptor> fields = new ArrayList<>();
    for (FieldDescriptor field : entity.fields()) {
      Optional<Element> member = field.source().flatMap(source -> member(source, environment));
      DataField annotation = member.map(m -> m.getAnnotation(DataField.class)).orElse(null);
      if (annotation == null) {
        fields.add(field);
        continue;
      }
      if (!annotation.example().isBlank()) {
        examples.accept(member.get(), annotation.example());
      }
      fields.add(apply(field, annotation));
    }
    fields = inherit(fields);
    DataEntity annotation = type.getAnnotation(DataEntity.class);
    return new EntityDescriptor(
        entity.name(),
        entity.storageName(),
        annotation == null
            ? entity.description()
            : or(annotation.description(), entity.description()),
        annotation == null ? entity.owner() : or(annotation.owner(), entity.owner()),
        fields,
        entity.indexes(),
        entity.relationships(),
        entity.deprecation(),
        entity.source(),
        entity.dialectAttributes());
  }

  /**
   * The list entry carries the description, owner, example and version; the entry for its elements,
   * such as {@code tags[]}, shares only the classification and visibility.
   */
  private static FieldDescriptor apply(FieldDescriptor field, DataField annotation) {
    boolean element = field.path().endsWith("[]");
    Classification classification =
        annotation.pii()
            ? Classification.PII
            : annotation.sensitive() ? Classification.SENSITIVE : field.classification();
    return new FieldDescriptor(
        field.path(),
        field.storageName(),
        field.logicalType(),
        field.nativeType(),
        field.required(),
        classification,
        element ? field.description() : or(annotation.description(), field.description()),
        element ? field.owner() : or(annotation.owner(), field.owner()),
        element ? field.example() : or(annotation.example(), field.example()),
        annotation.internal() || field.internal(),
        element ? field.since() : or(annotation.since(), field.since()),
        field.constraints(),
        field.deprecation(),
        field.source(),
        field.dialectAttributes());
  }

  /**
   * Gives each field the strongest classification of itself and the fields that contain it, and
   * makes it internal if any of them is, so marking an embedded object or a list marks everything
   * inside it.
   */
  private static List<FieldDescriptor> inherit(List<FieldDescriptor> fields) {
    List<FieldDescriptor> result = new ArrayList<>();
    for (FieldDescriptor field : fields) {
      Classification strongest = field.classification();
      boolean internal = field.internal();
      for (FieldDescriptor other : fields) {
        if (contains(other.path(), field.path())) {
          if (rank(other.classification()) > rank(strongest)) {
            strongest = other.classification();
          }
          internal |= other.internal();
        }
      }
      result.add(
          strongest == field.classification() && internal == field.internal()
              ? field
              : inherited(field, strongest, internal));
    }
    return result;
  }

  /**
   * Whether {@code inner}, such as {@code items[].sku}, lies inside {@code outer}, such as {@code
   * items}.
   */
  private static boolean contains(String outer, String inner) {
    return inner.length() > outer.length()
        && inner.startsWith(outer)
        && (inner.charAt(outer.length()) == '.' || inner.charAt(outer.length()) == '[');
  }

  /** PII outranks other sensitive data, as {@code @DataField} documents. */
  private static int rank(Classification classification) {
    return switch (classification) {
      case NONE -> 0;
      case SENSITIVE -> 1;
      case PII -> 2;
    };
  }

  private static FieldDescriptor inherited(
      FieldDescriptor field, Classification classification, boolean internal) {
    return new FieldDescriptor(
        field.path(),
        field.storageName(),
        field.logicalType(),
        field.nativeType(),
        field.required(),
        classification,
        field.description(),
        field.owner(),
        field.example(),
        internal,
        field.since(),
        field.constraints(),
        field.deprecation(),
        field.source(),
        field.dialectAttributes());
  }

  /** The field or record component a dialect said a field came from. */
  private static Optional<Element> member(
      SourceLocation source, ProcessingEnvironment environment) {
    TypeElement type = environment.getElementUtils().getTypeElement(source.typeName());
    if (type == null) {
      return Optional.empty();
    }
    return type.getEnclosedElements().stream()
        .filter(
            e -> e.getKind() == ElementKind.FIELD || e.getKind() == ElementKind.RECORD_COMPONENT)
        .filter(e -> e.getSimpleName().contentEquals(source.memberName()))
        .map(e -> (Element) e)
        .findFirst();
  }

  private static String or(String value, String fallback) {
    return value.isBlank() ? fallback : value.strip();
  }
}
