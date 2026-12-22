package io.github.jdholmes48.datadict.testkit;

import static java.lang.String.format;
import static java.util.stream.Collectors.toMap;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

import io.github.jdholmes48.datadict.core.MappingDialect;
import io.github.jdholmes48.datadict.core.model.Constraint;
import io.github.jdholmes48.datadict.core.model.EntityDescriptor;
import io.github.jdholmes48.datadict.core.model.FieldDescriptor;
import io.github.jdholmes48.datadict.core.model.LogicalType;
import io.github.jdholmes48.datadict.core.model.SourceLocation;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * The behavior every {@link MappingDialect} must support. Each dialect module extends this class in
 * its tests, supplies the dialect and writes the fixture entities below using its own mapping
 * annotations. Passing it is what makes dialects interchangeable.
 *
 * <p>Write these classes in package {@code fixtures}. Give every entity an explicit storage name,
 * because default naming differs between stores.
 *
 * <ul>
 *   <li>{@code Product}, an entity stored as {@code products}, with the class Javadoc "A product
 *       for sale." Fields: {@code String id} (the identifier), {@code String name} with the Javadoc
 *       "Display name." and Jakarta Validation's {@code @NotNull}, {@code BigDecimal price}, {@code
 *       int stock}, {@code boolean active}, {@code Instant createdAt} and {@code LocalDate
 *       releaseDate}.
 *   <li>{@code Customer}, an entity stored as {@code customers}. Fields: {@code String id} (the
 *       identifier); {@code String email} stored as {@code email_address}; {@code Address
 *       shippingAddress}, embedded; {@code String displayName}, excluded from storage with the
 *       dialect's transient mechanism; and a {@code static final String KIND} constant.
 *   <li>{@code Address}, embedded and not an entity: {@code String street}, {@code String
 *       postalCode}.
 *   <li>{@code Order}, an entity stored as {@code orders}. Fields: {@code String id} (the
 *       identifier), {@code OrderStatus status}, {@code List<OrderItem> items} (embedded), {@code
 *       List<String> tags} and {@code Customer customer}, a reference to the {@code Customer}
 *       entity.
 *   <li>{@code OrderItem}, embedded and not an entity: {@code String sku}, {@code int quantity}.
 *   <li>{@code OrderStatus}, an enum with {@code PLACED} and {@code SHIPPED}.
 *   <li>{@code BaseEntity}, an abstract superclass that is not itself an entity, with mapped fields
 *       {@code String id} (the identifier) and {@code Instant createdAt}.
 *   <li>{@code Invoice}, an entity stored as {@code invoices} that extends {@code BaseEntity}, with
 *       {@code BigDecimal total}.
 * </ul>
 *
 * <p>Supporting sources, such as stand-in annotations, may be added under any other package.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public abstract class MappingDialectContractTest {

  private FixtureCompiler.Result result;

  /** For dialect modules' contract tests to extend. */
  protected MappingDialectContractTest() {}

  /**
   * Creates the dialect under test.
   *
   * @return a new dialect instance
   */
  protected abstract MappingDialect dialect();

  /**
   * The fixture sources described in the class Javadoc, plus any supporting sources. They are
   * compiled with the test's classpath, so the dialect's mapping annotations must be on it.
   *
   * @return source text by qualified class name, such as {@code fixtures.Product}
   */
  protected abstract Map<String, String> fixtureSources();

  /**
   * Loads fixture sources from classpath resources, one file per class.
   *
   * @param resourceDirectory the directory holding the sources, such as {@code mongo-fixtures}
   * @param qualifiedNames the classes to load, each from {@code <resourceDirectory>/<package
   *     path>/<Name>.java}
   * @return source text by qualified class name, ready to return from {@link #fixtureSources()}
   */
  protected static Map<String, String> loadSources(
      String resourceDirectory, String... qualifiedNames) {
    Map<String, String> sources = new LinkedHashMap<>();
    for (String name : qualifiedNames) {
      String path = format("/%s/%s.java", resourceDirectory, name.replace('.', '/'));
      try (InputStream in = MappingDialectContractTest.class.getResourceAsStream(path)) {
        if (in == null) {
          throw new IllegalArgumentException(format("Fixture source not found: %s", path));
        }
        sources.put(name, new String(in.readAllBytes(), StandardCharsets.UTF_8));
      } catch (IOException e) {
        throw new UncheckedIOException(e);
      }
    }
    return sources;
  }

  @BeforeAll
  void describeFixtures() {
    result = FixtureCompiler.compile(dialect(), fixtureSources());
  }

  /**
   * Only classes mapped as entities are supported; embedded types, enums and superclasses are not.
   */
  @Test
  public void supportsOnlyEntities() {
    assertThat(result.supported())
        .containsExactlyInAnyOrder(
            "fixtures.Product", "fixtures.Customer", "fixtures.Order", "fixtures.Invoice");
  }

  /** The entity name is the simple class name; the storage name comes from the mapping. */
  @Test
  public void namesEntitiesAndTheirStorage() {
    assertThat(entity("Product").name()).isEqualTo("Product");
    assertThat(entity("Product").storageName()).isEqualTo("products");
    assertThat(entity("Customer").storageName()).isEqualTo("customers");
    assertThat(entity("Order").storageName()).isEqualTo("orders");
    assertThat(entity("Invoice").storageName()).isEqualTo("invoices");
  }

  /** Scalar Java types map to logical types, and the identifier is {@code ID}. */
  @Test
  public void mapsScalarTypes() {
    assertThat(types(entity("Product")))
        .containsOnly(
            entry("id", LogicalType.ID),
            entry("name", LogicalType.STRING),
            entry("price", LogicalType.DECIMAL),
            entry("stock", LogicalType.INTEGER),
            entry("active", LogicalType.BOOLEAN),
            entry("createdAt", LogicalType.TIMESTAMP),
            entry("releaseDate", LogicalType.DATE));
  }

  /** An embedded object is an {@code OBJECT} field, followed by its fields with dotted paths. */
  @Test
  public void flattensNestedObjects() {
    assertThat(types(entity("Customer")))
        .contains(
            entry("shippingAddress", LogicalType.OBJECT),
            entry("shippingAddress.street", LogicalType.STRING),
            entry("shippingAddress.postalCode", LogicalType.STRING));
  }

  /** A list of objects is an {@code ARRAY} field; element fields use {@code []} in the path. */
  @Test
  public void describesListsOfObjects() {
    assertThat(types(entity("Order")))
        .contains(
            entry("items", LogicalType.ARRAY),
            entry("items[].sku", LogicalType.STRING),
            entry("items[].quantity", LogicalType.INTEGER));
  }

  /** A list of scalars is an {@code ARRAY} field plus a {@code []} entry for the element type. */
  @Test
  public void describesListsOfScalars() {
    assertThat(types(entity("Order")))
        .contains(entry("tags", LogicalType.ARRAY), entry("tags[]", LogicalType.STRING));
  }

  /** Enum-typed fields are {@code ENUM}. */
  @Test
  public void mapsEnums() {
    assertThat(types(entity("Order"))).contains(entry("status", LogicalType.ENUM));
  }

  /** A reference is a {@code REFERENCE} field and a relationship to the target entity's name. */
  @Test
  public void describesReferences() {
    EntityDescriptor order = entity("Order");

    assertThat(types(order)).contains(entry("customer", LogicalType.REFERENCE));
    assertThat(order.relationships())
        .anySatisfy(relationship -> {
          assertThat(relationship.fieldPath()).isEqualTo("customer");
          assertThat(relationship.targetEntity()).isEqualTo("Customer");
        });
  }

  /** The path keeps the Java name; the storage name is the renamed one. */
  @Test
  public void usesTheStoredNameForRenamedFields() {
    FieldDescriptor email = field(entity("Customer"), "email");

    assertThat(email.storageName()).isEqualTo("email_address");
  }

  /** Transient and static fields are not part of the stored shape. */
  @Test
  public void skipsTransientAndStaticFields() {
    assertThat(types(entity("Customer")).keySet())
        .containsExactlyInAnyOrder(
            "id",
            "email",
            "shippingAddress",
            "shippingAddress.street",
            "shippingAddress.postalCode");
  }

  /** Fields declared in a mapped superclass belong to the entity. */
  @Test
  public void includesInheritedFields() {
    assertThat(types(entity("Invoice")))
        .containsOnly(
            entry("id", LogicalType.ID),
            entry("createdAt", LogicalType.TIMESTAMP),
            entry("total", LogicalType.DECIMAL));
  }

  /** Descriptions come from Javadoc, and are empty where there is none. */
  @Test
  public void takesDescriptionsFromJavadoc() {
    EntityDescriptor product = entity("Product");

    assertThat(product.description()).isEqualTo("A product for sale.");
    assertThat(field(product, "name").description()).isEqualTo("Display name.");
    assertThat(field(product, "price").description()).isEmpty();
  }

  /** Constraints come from the shared reader, and {@code @NotNull} makes a field required. */
  @Test
  public void readsConstraintsAndRequiredness() {
    FieldDescriptor name = field(entity("Product"), "name");

    assertThat(name.constraints()).extracting(Constraint::kind).containsExactly("NotNull");
    assertThat(name.required()).isTrue();
    assertThat(field(entity("Product"), "price").required()).isFalse();
  }

  /** Superclass fields come first, then fields in declaration order. */
  @Test
  public void keepsFieldOrder() {
    assertThat(entity("Invoice").fields())
        .extracting(FieldDescriptor::path)
        .containsExactly("id", "createdAt", "total");
    assertThat(entity("Product").fields())
        .extracting(FieldDescriptor::path)
        .containsExactly("id", "name", "price", "stock", "active", "createdAt", "releaseDate");
  }

  /**
   * Entities and fields carry where they were declared, so messages can point at the source.
   * Inherited and embedded fields name the class that declares them.
   */
  @Test
  public void recordsSourceLocations() {
    assertThat(entity("Product").source()).contains(SourceLocation.ofType("fixtures.Product"));
    assertThat(field(entity("Product"), "name").source())
        .contains(new SourceLocation("fixtures.Product", "name"));
    assertThat(field(entity("Invoice"), "id").source())
        .contains(new SourceLocation("fixtures.BaseEntity", "id"));
    assertThat(field(entity("Customer"), "shippingAddress.street").source())
        .contains(new SourceLocation("fixtures.Address", "street"));
  }

  /** Valid fixtures produce no errors. */
  @Test
  public void reportsNoErrorsForValidEntities() {
    assertThat(result.errors()).isEmpty();
  }

  private EntityDescriptor entity(String simpleName) {
    String name = format("fixtures.%s", simpleName);
    assertThat(result.entities()).as("described entities").containsKey(name);
    return result.entities().get(name);
  }

  private static FieldDescriptor field(EntityDescriptor entity, String path) {
    return entity.fields().stream()
        .filter(f -> f.path().equals(path))
        .findFirst()
        .orElseThrow(() -> new AssertionError(format("%s has no field %s", entity.name(), path)));
  }

  /** Logical type by path; fails on duplicate paths. */
  private static Map<String, LogicalType> types(EntityDescriptor entity) {
    return entity.fields().stream()
        .collect(toMap(FieldDescriptor::path, FieldDescriptor::logicalType));
  }
}
