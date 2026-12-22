package io.github.jdholmes48.datadict.dialect.mongo;

import static java.lang.String.format;
import static java.util.stream.Collectors.toMap;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

import io.github.jdholmes48.datadict.core.MappingDialect;
import io.github.jdholmes48.datadict.core.model.EntityDescriptor;
import io.github.jdholmes48.datadict.core.model.FieldDescriptor;
import io.github.jdholmes48.datadict.core.model.IndexDescriptor;
import io.github.jdholmes48.datadict.core.model.LogicalType;
import io.github.jdholmes48.datadict.core.model.Relationship;
import io.github.jdholmes48.datadict.testkit.FixtureCompiler;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Mongo behavior that is specific to this store, so not part of the shared contract. */
class MongoDialectTest {

  private static final Map<String, String> VALID =
      Map.of(
          "sample.Catalog",
          """
          package sample;

          import java.math.BigInteger;
          import java.time.Instant;
          import java.time.LocalDateTime;
          import java.util.Date;
          import java.util.List;
          import java.util.Map;
          import java.util.Set;
          import java.util.UUID;
          import org.bson.types.Decimal128;
          import org.bson.types.ObjectId;
          import org.springframework.data.mongodb.core.index.CompoundIndex;
          import org.springframework.data.mongodb.core.index.IndexDirection;
          import org.springframework.data.mongodb.core.index.Indexed;
          import org.springframework.data.mongodb.core.mapping.DBRef;
          import org.springframework.data.mongodb.core.mapping.Document;
          import org.springframework.data.mongodb.core.mapping.DocumentReference;
          import org.springframework.data.mongodb.core.mapping.Field;

          @Document
          @CompoundIndex(name = "by_sku_and_stock", def = "{'sku': 1, 'stock': -1}", unique = true)
          @CompoundIndex(def = "{\\"details.colour\\": 1, created_on: -1}")
          @CompoundIndex(name = "ignored", useGeneratedName = true, def = "{'views': 1}")
          class Catalog {
            String id;
            @Indexed(unique = true) String sku;
            @Indexed(direction = IndexDirection.DESCENDING, name = "stock_desc") int stock;
            @Field(name = "created_on") @Indexed(expireAfterSeconds = 3600) Instant createdOn;
            transient String cache;
            Details details;
            List<Variant> variants;
            @DBRef(lazy = true) List<Supplier> suppliers;
            @DocumentReference Supplier mainSupplier;
            Map<String, Integer> stockByStore;
            Set<String> labels;
            String[] aliases;
            byte[] thumbnail;
            @Indexed(useGeneratedName = true) Long views;
            BigInteger big;
            double rating;
            Decimal128 precise;
            ObjectId legacyId;
            UUID reference;
            LocalDateTime updatedAt;
            Date legacyDate;
            char grade;
          }
          """,
          "sample.Details",
          "package sample; @org.springframework.data.mongodb.core.index.CompoundIndex(def = \"{'colour': -1}\") class Details { @org.springframework.data.mongodb.core.mapping.Field(\"colour\") @org.springframework.data.mongodb.core.index.Indexed(name = \"colour_idx\") String color; }",
          "sample.Variant",
          "package sample; @org.springframework.data.mongodb.core.index.CompoundIndex(name = \"by_code\", def = \"{'code': 1}\") class Variant { @org.springframework.data.mongodb.core.index.Indexed String code; }",
          "sample.Supplier",
          "package sample; @org.springframework.data.mongodb.core.mapping.Document(\"suppliers\") class Supplier { String id; }",
          "sample.Owned",
          "package sample; @org.springframework.data.mongodb.core.index.CompoundIndex(def = \"{'owner': 1}\") abstract class Owned<T> { T owner; }",
          "sample.Parcel",
          "package sample; @org.springframework.data.mongodb.core.mapping.Document class Parcel extends Owned<String> { String id; }");

  private static final Map<String, String> UNSUPPORTED =
      Map.of(
          "sample.Odd",
          """
          package sample;

          import org.bson.types.ObjectId;
          import org.springframework.data.mongodb.core.index.CompoundIndex;
          import org.springframework.data.mongodb.core.index.CompoundIndexes;
          import org.springframework.data.mongodb.core.index.TextIndexed;
          import org.springframework.data.mongodb.core.mapping.DBRef;
          import org.springframework.data.mongodb.core.mapping.Document;
          import org.springframework.data.mongodb.core.mapping.MongoId;

          @Document(collection = "#{@tenant}_odd")
          @CompoundIndexes({
            @CompoundIndex(def = "#{@indexDefinition}"),
            @CompoundIndex(def = "{'missing': 1}")
          })
          class Odd {
            @MongoId ObjectId key;
            Object anything;
            @TextIndexed String body;
            Node node;
            @DBRef Note note;
            @DBRef String badReference;
          }
          """,
          "sample.Node",
          "package sample; class Node { String label; Node child; }",
          "sample.Note",
          "package sample; class Note { String text; }");

  private static FixtureCompiler.Result valid;
  private static FixtureCompiler.Result unsupported;

  @BeforeAll
  static void describe() {
    valid = FixtureCompiler.compile(new MongoDialect(), VALID);
    unsupported = FixtureCompiler.compile(new MongoDialect(), UNSUPPORTED);
  }

  @Test
  void isFoundByServiceLoader() {
    assertThat(ServiceLoader.load(MappingDialect.class))
        .extracting(MappingDialect::id)
        .contains("mongo");
  }

  @Test
  void storesIdentifiersAsUnderscoreId() {
    FieldDescriptor implicit = field(entity("Catalog"), "id");
    FieldDescriptor mongoId = field(entity("Odd"), "key");

    assertThat(implicit.logicalType()).isEqualTo(LogicalType.ID);
    assertThat(implicit.storageName()).isEqualTo("_id");
    assertThat(mongoId.logicalType()).isEqualTo(LogicalType.ID);
    assertThat(mongoId.storageName()).isEqualTo("_id");
  }

  @Test
  void defaultsTheCollectionToTheUncapitalizedClassName() {
    assertThat(entity("Catalog").storageName()).isEqualTo("catalog");
    assertThat(entity("Supplier").storageName()).isEqualTo("suppliers");
  }

  @Test
  void readsFieldNameAliasesAndSkipsJavaTransientFields() {
    assertThat(field(entity("Catalog"), "createdOn").storageName()).isEqualTo("created_on");
    assertThat(field(entity("Catalog"), "details.color").storageName()).isEqualTo("colour");
    assertThat(types(entity("Catalog"))).doesNotContainKey("cache");
  }

  @Test
  void mapsTypesTheWaySpringDataStoresThem() {
    assertThat(types(entity("Catalog")))
        .contains(
            entry("labels", LogicalType.ARRAY),
            entry("labels[]", LogicalType.STRING),
            entry("aliases", LogicalType.ARRAY),
            entry("aliases[]", LogicalType.STRING),
            entry("thumbnail", LogicalType.BINARY),
            entry("views", LogicalType.INTEGER),
            entry("big", LogicalType.INTEGER),
            entry("rating", LogicalType.DECIMAL),
            entry("precise", LogicalType.DECIMAL),
            entry("legacyId", LogicalType.STRING),
            entry("reference", LogicalType.STRING),
            entry("updatedAt", LogicalType.TIMESTAMP),
            entry("legacyDate", LogicalType.TIMESTAMP),
            entry("grade", LogicalType.STRING),
            entry("stockByStore", LogicalType.OBJECT));
    assertThat(field(entity("Catalog"), "precise").nativeType())
        .isEqualTo("org.bson.types.Decimal128");
  }

  @Test
  void listsNoFieldsInsideMaps() {
    assertThat(types(entity("Catalog")).keySet()).noneMatch(p -> p.startsWith("stockByStore."));
  }

  @Test
  void resolvesGenericSuperclassFields() {
    assertThat(types(entity("Parcel"))).contains(entry("owner", LogicalType.STRING));
  }

  @Test
  void describesFieldAndCompoundIndexes() {
    assertThat(entity("Catalog").indexes())
        .containsExactly(
            new IndexDescriptor("sku", List.of("sku"), true, Map.of()),
            new IndexDescriptor(
                "stock_desc", List.of("stock"), false, Map.of("direction", "DESCENDING")),
            new IndexDescriptor(
                "created_on", List.of("createdOn"), false, Map.of("expireAfterSeconds", "3600")),
            new IndexDescriptor("details.colour_idx", List.of("details.color"), false, Map.of()),
            new IndexDescriptor(
                "details", List.of("details.color"), false, Map.of("def", "{'colour': -1}")),
            new IndexDescriptor("variants.code", List.of("variants[].code"), false, Map.of()),
            new IndexDescriptor(
                "variants.by_code",
                List.of("variants[].code"),
                false,
                Map.of("def", "{'code': 1}")),
            new IndexDescriptor("views_1", List.of("views"), false, Map.of()),
            new IndexDescriptor(
                "by_sku_and_stock",
                List.of("sku", "stock"),
                true,
                Map.of("def", "{'sku': 1, 'stock': -1}")),
            new IndexDescriptor(
                "details.colour_1_created_on_-1",
                List.of("details.color", "createdOn"),
                false,
                Map.of("def", "{\"details.colour\": 1, created_on: -1}")),
            new IndexDescriptor("views_1", List.of("views"), false, Map.of("def", "{'views': 1}")));
  }

  @Test
  void readsCompoundIndexesFromSuperclasses() {
    assertThat(entity("Parcel").indexes())
        .containsExactly(
            new IndexDescriptor("owner_1", List.of("owner"), false, Map.of("def", "{'owner': 1}")));
  }

  @Test
  void describesReferencesIncludingListsOfReferences() {
    EntityDescriptor catalog = entity("Catalog");

    assertThat(types(catalog))
        .contains(
            entry("suppliers", LogicalType.ARRAY),
            entry("suppliers[]", LogicalType.REFERENCE),
            entry("mainSupplier", LogicalType.REFERENCE));
    assertThat(catalog.relationships())
        .containsExactly(
            new Relationship(
                "suppliers[]", "Supplier", Map.of("annotation", "DBRef", "lazy", "true")),
            new Relationship(
                "mainSupplier", "Supplier", Map.of("annotation", "DocumentReference")));
  }

  @Test
  void reportsNoWarningsOrErrorsForSupportedMappings() {
    assertThat(valid.warnings()).isEmpty();
    assertThat(valid.errors()).isEmpty();
  }

  @Test
  void warnsAboutUnsupportedConstructsWithoutFailing() {
    assertThat(unsupported.errors()).isEmpty();
    assertThat(unsupported.warnings())
        .anySatisfy(w -> assertThat(w).startsWith("sample.Odd: @Document").contains("SpEL"))
        .anySatisfy(w -> assertThat(w).startsWith("anything: has type java.lang.Object"))
        .anySatisfy(w -> assertThat(w).startsWith("body: has @TextIndexed"))
        .anySatisfy(w -> assertThat(w).startsWith("child: embeds Node inside itself"))
        .anySatisfy(w -> assertThat(w).startsWith("note: refers to Note, which is not a @Document"))
        .anySatisfy(w -> assertThat(w).startsWith("badReference: has @DBRef on type"))
        .anySatisfy(w -> assertThat(w).contains("def is not a literal key document"))
        .anySatisfy(w -> assertThat(w).contains("@CompoundIndex on missing"));
  }

  @Test
  void stillDescribesWhatItCanAroundUnsupportedConstructs() {
    EntityDescriptor odd = entity("Odd");

    assertThat(odd.storageName()).isEqualTo("#{@tenant}_odd");
    assertThat(types(odd))
        .contains(
            entry("anything", LogicalType.UNKNOWN),
            entry("body", LogicalType.STRING),
            entry("node", LogicalType.OBJECT),
            entry("node.label", LogicalType.STRING),
            entry("node.child", LogicalType.OBJECT),
            entry("badReference", LogicalType.STRING));
    assertThat(types(odd)).doesNotContainKey("node.child.label");
    assertThat(odd.indexes())
        .containsExactly(
            new IndexDescriptor(
                "missing_1", List.of("missing"), false, Map.of("def", "{'missing': 1}")));
  }

  private static EntityDescriptor entity(String simpleName) {
    String name = format("sample.%s", simpleName);
    EntityDescriptor entity = valid.entities().get(name);
    return entity != null ? entity : unsupported.entities().get(name);
  }

  private static FieldDescriptor field(EntityDescriptor entity, String path) {
    return entity.fields().stream()
        .filter(f -> f.path().equals(path))
        .findFirst()
        .orElseThrow(() -> new AssertionError(format("%s has no field %s", entity.name(), path)));
  }

  private static Map<String, LogicalType> types(EntityDescriptor entity) {
    return entity.fields().stream()
        .collect(toMap(FieldDescriptor::path, FieldDescriptor::logicalType));
  }
}
