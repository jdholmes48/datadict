package io.github.jdholmes48.datadict.testkit;

import io.github.jdholmes48.datadict.core.DialectContext;
import io.github.jdholmes48.datadict.core.MappingDialect;
import io.github.jdholmes48.datadict.core.model.Classification;
import io.github.jdholmes48.datadict.core.model.Constraint;
import io.github.jdholmes48.datadict.core.model.EntityDescriptor;
import io.github.jdholmes48.datadict.core.model.FieldDescriptor;
import io.github.jdholmes48.datadict.core.model.LogicalType;
import io.github.jdholmes48.datadict.core.model.Relationship;
import io.github.jdholmes48.datadict.core.model.SourceLocation;
import io.github.jdholmes48.datadict.core.validation.ConstraintReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.ElementFilter;

/**
 * A minimal dialect for stand-in annotations in package {@code reference}. It proves the contract
 * can be met with {@code javax.lang.model} alone, and shows dialect authors the shape of one.
 */
final class ReferenceDialect implements MappingDialect {

  private static final String ENTITY = "reference.Entity";
  private static final String ID = "reference.Id";
  private static final String STORED = "reference.Stored";
  private static final String REF = "reference.Ref";
  private static final String IGNORE = "reference.Ignore";

  @Override
  public String id() {
    return "reference";
  }

  @Override
  public boolean supports(TypeElement type) {
    return annotation(type, ENTITY).isPresent();
  }

  @Override
  public EntityDescriptor describe(TypeElement type, DialectContext context) {
    Builder builder = new Builder(context);
    builder.addFields(type, "");
    return new EntityDescriptor(
        type.getSimpleName().toString(),
        value(type, ENTITY).orElseThrow(),
        context.javadoc(type),
        "",
        builder.fields,
        List.of(),
        builder.relationships,
        Optional.empty(),
        Optional.of(SourceLocation.ofType(type.getQualifiedName().toString())),
        Map.of());
  }

  /** Collects the fields of one entity, walking superclasses and embedded types. */
  private static final class Builder {

    private final DialectContext context;
    private final List<FieldDescriptor> fields = new ArrayList<>();
    private final List<Relationship> relationships = new ArrayList<>();

    Builder(DialectContext context) {
      this.context = context;
    }

    void addFields(TypeElement type, String prefix) {
      if (type.getSuperclass() instanceof DeclaredType superclass
          && !superclass.asElement().toString().equals("java.lang.Object")) {
        addFields((TypeElement) superclass.asElement(), prefix);
      }
      for (VariableElement field : ElementFilter.fieldsIn(type.getEnclosedElements())) {
        if (!field.getModifiers().contains(Modifier.STATIC)
            && annotation(field, IGNORE).isEmpty()) {
          String name = field.getSimpleName().toString();
          addField(type, field, field.asType(), prefix + name, value(field, STORED).orElse(name));
        }
      }
    }

    private void addField(
        TypeElement declaring,
        VariableElement field,
        TypeMirror type,
        String path,
        String storageName) {
      LogicalType logicalType =
          annotation(field, ID).isPresent()
              ? LogicalType.ID
              : annotation(field, REF).isPresent() ? LogicalType.REFERENCE : logicalType(type);
      List<Constraint> constraints = context.constraints(field);
      fields.add(
          new FieldDescriptor(
              path,
              storageName,
              logicalType,
              type.toString(),
              ConstraintReader.required(constraints),
              Classification.NONE,
              context.javadoc(field),
              "",
              "",
              false,
              "",
              constraints,
              Optional.empty(),
              Optional.of(
                  new SourceLocation(
                      declaring.getQualifiedName().toString(), field.getSimpleName().toString())),
              Map.of()));
      switch (logicalType) {
        case REFERENCE ->
            relationships.add(
                new Relationship(path, element(type).getSimpleName().toString(), Map.of()));
        case OBJECT -> addFields(element(type), path + ".");
        case ARRAY ->
            addElement(declaring, field, ((DeclaredType) type).getTypeArguments().getFirst(), path);
        default -> {}
      }
    }

    private void addElement(
        TypeElement declaring, VariableElement field, TypeMirror elementType, String path) {
      if (logicalType(elementType) == LogicalType.OBJECT) {
        addFields(element(elementType), path + "[].");
      } else {
        addField(declaring, field, elementType, path + "[]", field.getSimpleName().toString());
      }
    }
  }

  private static LogicalType logicalType(TypeMirror type) {
    return switch (type.getKind()) {
      case INT, LONG, SHORT, BYTE -> LogicalType.INTEGER;
      case FLOAT, DOUBLE -> LogicalType.DECIMAL;
      case BOOLEAN -> LogicalType.BOOLEAN;
      case DECLARED -> declaredType(element(type));
      default -> LogicalType.UNKNOWN;
    };
  }

  private static LogicalType declaredType(TypeElement element) {
    if (element.getKind() == ElementKind.ENUM) {
      return LogicalType.ENUM;
    }
    return switch (element.getQualifiedName().toString()) {
      case "java.lang.String" -> LogicalType.STRING;
      case "java.lang.Integer", "java.lang.Long" -> LogicalType.INTEGER;
      case "java.math.BigDecimal", "java.lang.Double" -> LogicalType.DECIMAL;
      case "java.lang.Boolean" -> LogicalType.BOOLEAN;
      case "java.time.Instant" -> LogicalType.TIMESTAMP;
      case "java.time.LocalDate" -> LogicalType.DATE;
      case "java.util.List", "java.util.Set" -> LogicalType.ARRAY;
      default -> LogicalType.OBJECT;
    };
  }

  private static TypeElement element(TypeMirror type) {
    return (TypeElement) ((DeclaredType) type).asElement();
  }

  private static Optional<? extends AnnotationMirror> annotation(Element element, String name) {
    return element.getAnnotationMirrors().stream()
        .filter(a -> element(a.getAnnotationType()).getQualifiedName().contentEquals(name))
        .findFirst();
  }

  private static Optional<String> value(Element element, String annotationName) {
    return annotation(element, annotationName)
        .flatMap(a ->
            a.getElementValues().entrySet().stream()
                .filter(e -> e.getKey().getSimpleName().contentEquals("value"))
                .map(e -> (String) e.getValue().getValue())
                .findFirst());
  }
}
