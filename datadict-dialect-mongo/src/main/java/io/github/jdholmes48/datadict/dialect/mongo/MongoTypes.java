package io.github.jdholmes48.datadict.dialect.mongo;

import io.github.jdholmes48.datadict.core.DialectContext;
import io.github.jdholmes48.datadict.core.model.LogicalType;
import java.util.Map;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.ArrayType;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;

/** Maps Java types to logical types the way Spring Data MongoDB stores them. */
final class MongoTypes {

  private static final Map<String, LogicalType> DECLARED =
      Map.ofEntries(
          Map.entry("java.lang.String", LogicalType.STRING),
          Map.entry("java.lang.Character", LogicalType.STRING),
          Map.entry("java.util.UUID", LogicalType.STRING),
          Map.entry("org.bson.types.ObjectId", LogicalType.STRING),
          Map.entry("java.lang.Integer", LogicalType.INTEGER),
          Map.entry("java.lang.Long", LogicalType.INTEGER),
          Map.entry("java.lang.Short", LogicalType.INTEGER),
          Map.entry("java.lang.Byte", LogicalType.INTEGER),
          Map.entry("java.math.BigInteger", LogicalType.INTEGER),
          Map.entry("java.lang.Float", LogicalType.DECIMAL),
          Map.entry("java.lang.Double", LogicalType.DECIMAL),
          Map.entry("java.math.BigDecimal", LogicalType.DECIMAL),
          Map.entry("org.bson.types.Decimal128", LogicalType.DECIMAL),
          Map.entry("java.lang.Boolean", LogicalType.BOOLEAN),
          Map.entry("java.time.Instant", LogicalType.TIMESTAMP),
          Map.entry("java.time.LocalDateTime", LogicalType.TIMESTAMP),
          Map.entry("java.time.OffsetDateTime", LogicalType.TIMESTAMP),
          Map.entry("java.time.ZonedDateTime", LogicalType.TIMESTAMP),
          // Spring Data stores LocalTime as a BSON date on 1970-01-01.
          Map.entry("java.time.LocalTime", LogicalType.TIMESTAMP),
          Map.entry("java.util.Date", LogicalType.TIMESTAMP),
          Map.entry("java.time.LocalDate", LogicalType.DATE),
          Map.entry("org.bson.types.Binary", LogicalType.BINARY));

  private MongoTypes() {}

  /**
   * The logical type of a Java type. Classes outside the JDK that are not listed become {@code
   * OBJECT}, because Spring Data embeds them; unlisted JDK types become {@code UNKNOWN}.
   */
  static LogicalType of(TypeMirror type, DialectContext context) {
    return switch (type.getKind()) {
      case INT, LONG, SHORT, BYTE -> LogicalType.INTEGER;
      case FLOAT, DOUBLE -> LogicalType.DECIMAL;
      case BOOLEAN -> LogicalType.BOOLEAN;
      case CHAR -> LogicalType.STRING;
      case ARRAY ->
          ((ArrayType) type).getComponentType().getKind() == TypeKind.BYTE
              ? LogicalType.BINARY
              : LogicalType.ARRAY;
      case DECLARED -> declared((DeclaredType) type, context);
      default -> LogicalType.UNKNOWN;
    };
  }

  /** Whether Spring Data embeds the type as a document whose fields datadict lists. */
  static boolean embeds(TypeMirror type, DialectContext context) {
    return of(type, context) == LogicalType.OBJECT && !inJdk(element(type));
  }

  static TypeElement element(TypeMirror type) {
    return (TypeElement) ((DeclaredType) type).asElement();
  }

  private static LogicalType declared(DeclaredType type, DialectContext context) {
    TypeElement element = element(type);
    if (element.getKind() == ElementKind.ENUM) {
      return LogicalType.ENUM;
    }
    LogicalType listed = DECLARED.get(element.getQualifiedName().toString());
    if (listed != null) {
      return listed;
    }
    if (isA(type, "java.util.Collection", context)) {
      return LogicalType.ARRAY;
    }
    if (isA(type, "java.util.Map", context)) {
      return LogicalType.OBJECT;
    }
    return inJdk(element) ? LogicalType.UNKNOWN : LogicalType.OBJECT;
  }

  private static boolean isA(DeclaredType type, String qualifiedName, DialectContext context) {
    TypeElement target = context.elements().getTypeElement(qualifiedName);
    return context
        .types()
        .isAssignable(context.types().erasure(type), context.types().erasure(target.asType()));
  }

  private static boolean inJdk(TypeElement element) {
    String name = element.getQualifiedName().toString();
    return name.startsWith("java.") || name.startsWith("javax.");
  }
}
