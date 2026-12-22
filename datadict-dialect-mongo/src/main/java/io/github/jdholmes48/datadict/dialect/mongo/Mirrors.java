package io.github.jdholmes48.datadict.dialect.mongo;

import static java.util.stream.Collectors.joining;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;

/**
 * Reads annotations by fully qualified name. Only attributes set in source are seen, so callers
 * supply Spring Data's defaults themselves.
 */
final class Mirrors {

  private Mirrors() {}

  static Optional<AnnotationMirror> find(Element element, String qualifiedName) {
    return element.getAnnotationMirrors().stream()
        .filter(a -> name(a).equals(qualifiedName))
        .map(a -> (AnnotationMirror) a)
        .findFirst();
  }

  static boolean has(Element element, String qualifiedName) {
    return find(element, qualifiedName).isPresent();
  }

  static String name(AnnotationMirror annotation) {
    return ((TypeElement) annotation.getAnnotationType().asElement()).getQualifiedName().toString();
  }

  static Optional<Object> value(AnnotationMirror annotation, String attribute) {
    return annotation.getElementValues().entrySet().stream()
        .filter(e -> e.getKey().getSimpleName().contentEquals(attribute))
        .map(e -> e.getValue().getValue())
        .findFirst();
  }

  /** The first of the aliased attributes that is set to non-empty text. */
  static Optional<String> text(AnnotationMirror annotation, String... aliases) {
    for (String alias : aliases) {
      Optional<String> text =
          value(annotation, alias).map(Object::toString).filter(s -> !s.isEmpty());
      if (text.isPresent()) {
        return text;
      }
    }
    return Optional.empty();
  }

  static boolean flag(AnnotationMirror annotation, String attribute) {
    return value(annotation, attribute).map(Boolean.TRUE::equals).orElse(false);
  }

  /** Attributes set in source, rendered as text and sorted by name, except those listed. */
  static Map<String, String> attributes(AnnotationMirror annotation, Set<String> except) {
    Map<String, String> attributes = new TreeMap<>();
    annotation
        .getElementValues()
        .forEach((attribute, value) -> {
          String name = attribute.getSimpleName().toString();
          if (!except.contains(name)) {
            attributes.put(name, render(value));
          }
        });
    return attributes;
  }

  /** The annotations inside a container's {@code value}, such as each {@code CompoundIndex}. */
  static List<AnnotationMirror> nested(AnnotationMirror container) {
    return value(container, "value").stream()
        .flatMap(v -> ((List<?>) v).stream())
        .map(v -> (AnnotationMirror) ((AnnotationValue) v).getValue())
        .toList();
  }

  private static String render(AnnotationValue value) {
    return switch (value.getValue()) {
      case VariableElement enumConstant -> enumConstant.getSimpleName().toString();
      case List<?> items ->
          items.stream().map(i -> render((AnnotationValue) i)).collect(joining(","));
      case Object other -> String.valueOf(other);
    };
  }
}
