package io.github.jdholmes48.datadict.core.validation;

import io.github.jdholmes48.datadict.core.model.Constraint;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.lang.model.element.PackageElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;

/**
 * Reads Jakarta Validation constraints from a field, accessor or record component. Constraints mean
 * the same whatever the store, so every dialect shares this reader.
 *
 * <p>Called by the annotation processor's {@code DialectContext}, which dialects reach through
 * {@code DialectContext.constraints}. Annotations are matched by fully qualified name, so the
 * Jakarta Validation API only has to be on the user's classpath.
 *
 * <p>It lives in core rather than the processor so that the testkit can use it too: depending on
 * the processor module would register datadict's annotation processor on every dialect's test
 * classpath.
 *
 * <p>Every annotation in {@code jakarta.validation.constraints} is read, as is any custom
 * constraint meta-annotated with {@code @jakarta.validation.Constraint}. The kind is the simple
 * name for Jakarta Validation's own constraints, such as {@code NotNull}, and the fully qualified
 * name for custom ones, so a custom {@code NotNull} is neither confused with Jakarta's nor makes a
 * field required. Parameters are the attributes set in source, rendered as text, except {@code
 * message}, {@code groups} and {@code payload}, which describe reporting rather than data.
 */
public final class ConstraintReader {

  private static final String CONSTRAINTS_PACKAGE = "jakarta.validation.constraints";
  private static final String CONSTRAINT_META_ANNOTATION = "jakarta.validation.Constraint";
  private static final Set<String> REPORTING_ATTRIBUTES = Set.of("message", "groups", "payload");
  private static final Set<String> REQUIRED_KINDS = Set.of("NotNull", "NotBlank", "NotEmpty");

  private ConstraintReader() {}

  /**
   * Reads the constraints on an element.
   *
   * @param element a field, accessor or record component
   * @return the constraints in declaration order, possibly empty
   */
  public static List<Constraint> read(Element element) {
    List<Constraint> constraints = new ArrayList<>();
    for (AnnotationMirror annotation : element.getAnnotationMirrors()) {
      add(annotation, constraints);
    }
    return List.copyOf(constraints);
  }

  /**
   * Whether constraints make a field required: {@code NotNull}, {@code NotBlank} or {@code
   * NotEmpty}.
   *
   * @param constraints constraints from {@link #read}
   * @return {@code true} if every stored value must be present
   */
  public static boolean required(List<Constraint> constraints) {
    return constraints.stream().anyMatch(c -> REQUIRED_KINDS.contains(c.kind()));
  }

  private static void add(AnnotationMirror annotation, List<Constraint> constraints) {
    TypeElement type = type(annotation);
    if (isRepeatedContainer(type)) {
      for (AnnotationValue repeated : values(annotation)) {
        add((AnnotationMirror) repeated.getValue(), constraints);
      }
    } else if (isConstraint(type)) {
      String kind =
          isJakarta(type) ? type.getSimpleName().toString() : type.getQualifiedName().toString();
      constraints.add(new Constraint(kind, parameters(annotation)));
    }
  }

  private static boolean isConstraint(TypeElement type) {
    return isJakarta(type)
        || type.getAnnotationMirrors().stream()
            .anyMatch(m -> type(m).getQualifiedName().contentEquals(CONSTRAINT_META_ANNOTATION));
  }

  private static boolean isJakarta(TypeElement type) {
    return type.getEnclosingElement() instanceof PackageElement p
        && p.getQualifiedName().contentEquals(CONSTRAINTS_PACKAGE);
  }

  // Repeated constraints, such as two @Size, arrive wrapped in the nested container @Size.List.
  private static boolean isRepeatedContainer(TypeElement type) {
    return type.getSimpleName().contentEquals("List")
        && type.getEnclosingElement() instanceof TypeElement outer
        && isConstraint(outer);
  }

  private static List<AnnotationValue> values(AnnotationMirror container) {
    List<AnnotationValue> values = new ArrayList<>();
    container
        .getElementValues()
        .forEach((attribute, value) -> {
          if (attribute.getSimpleName().contentEquals("value")
              && value.getValue() instanceof List<?> items) {
            items.forEach(item -> values.add((AnnotationValue) item));
          }
        });
    return values;
  }

  private static Map<String, String> parameters(AnnotationMirror annotation) {
    Map<String, String> parameters = new TreeMap<>();
    annotation
        .getElementValues()
        .forEach((attribute, value) -> {
          String name = attribute.getSimpleName().toString();
          if (!REPORTING_ATTRIBUTES.contains(name)) {
            parameters.put(name, render(value));
          }
        });
    return parameters;
  }

  private static String render(AnnotationValue value) {
    return switch (value.getValue()) {
      case VariableElement enumConstant -> enumConstant.getSimpleName().toString();
      case List<?> items ->
          items.stream()
              .map(item -> render((AnnotationValue) item))
              .collect(Collectors.joining(","));
      case Object other -> String.valueOf(other);
    };
  }

  private static TypeElement type(AnnotationMirror annotation) {
    return (TypeElement) annotation.getAnnotationType().asElement();
  }
}
