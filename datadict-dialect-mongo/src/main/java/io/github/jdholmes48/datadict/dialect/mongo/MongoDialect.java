package io.github.jdholmes48.datadict.dialect.mongo;

import static java.lang.String.format;

import io.github.jdholmes48.datadict.core.DialectContext;
import io.github.jdholmes48.datadict.core.MappingDialect;
import io.github.jdholmes48.datadict.core.model.EntityDescriptor;
import io.github.jdholmes48.datadict.core.model.SourceLocation;
import java.util.Map;
import java.util.Optional;
import javax.lang.model.element.TypeElement;

/**
 * The Spring Data MongoDB dialect. It describes classes annotated with {@code @Document}, reading
 * Spring Data's mapping annotations by fully qualified name, so neither Spring nor the MongoDB
 * driver has to be on the annotation processor path.
 *
 * <p>Found by the annotation processor through {@link java.util.ServiceLoader}; applications do not
 * call it directly.
 */
public final class MongoDialect implements MappingDialect {

  static final String DOCUMENT = "org.springframework.data.mongodb.core.mapping.Document";

  /** Creates the dialect. Called by {@link java.util.ServiceLoader}. */
  public MongoDialect() {}

  @Override
  public String id() {
    return "mongo";
  }

  @Override
  public boolean supports(TypeElement type) {
    return Mirrors.has(type, DOCUMENT);
  }

  @Override
  public EntityDescriptor describe(TypeElement type, DialectContext context) {
    EntityReader reader = new EntityReader(type, context);
    return new EntityDescriptor(
        type.getSimpleName().toString(),
        collection(type, context),
        context.javadoc(type),
        "",
        reader.fields(),
        reader.indexes(),
        reader.relationships(),
        Optional.empty(),
        Optional.of(SourceLocation.ofType(type.getQualifiedName().toString())),
        Map.of());
  }

  /**
   * The collection name from {@code @Document}, or Spring Data's default: the uncapitalized name.
   */
  private static String collection(TypeElement type, DialectContext context) {
    Optional<String> named =
        Mirrors.find(type, DOCUMENT).flatMap(d -> Mirrors.text(d, "collection", "value"));
    if (named.isPresent() && named.get().contains("#{")) {
      context.warning(
          "@Document names its collection with a SpEL expression, which is only known at run time;"
              + " the expression is recorded as the collection name",
          type);
    }
    return named.orElseGet(() -> {
      String name = type.getSimpleName().toString();
      return format("%s%s", Character.toLowerCase(name.charAt(0)), name.substring(1));
    });
  }
}
