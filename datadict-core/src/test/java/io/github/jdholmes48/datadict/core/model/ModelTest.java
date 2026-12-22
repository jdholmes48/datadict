package io.github.jdholmes48.datadict.core.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ModelTest {

  private static FieldDescriptor field(String path) {
    return new FieldDescriptor(
        path,
        "sku",
        LogicalType.STRING,
        "String",
        true,
        Classification.NONE,
        "Stock keeping unit.",
        "",
        "",
        false,
        "",
        List.of(Constraint.of("NotNull")),
        Optional.empty(),
        Optional.of(new SourceLocation("com.example.Order", "sku")),
        Map.of());
  }

  private static EntityDescriptor entity(String name, List<FieldDescriptor> fields) {
    return new EntityDescriptor(
        name,
        "orders",
        "An order.",
        "",
        fields,
        null,
        null,
        Optional.empty(),
        Optional.empty(),
        null);
  }

  @Test
  void buildsAFullDictionary() {
    FieldDescriptor sku = field("items[].sku");
    IndexDescriptor index =
        new IndexDescriptor("sku_idx", List.of("items[].sku"), true, Map.of("direction", "1"));
    Relationship customer = new Relationship("customerId", "Customer", null);
    EntityDescriptor order =
        new EntityDescriptor(
            "Order",
            "orders",
            "An order.",
            "",
            List.of(sku),
            List.of(index),
            List.of(customer),
            Optional.of(new Deprecation("Use PurchaseOrder", "0.2")),
            Optional.of(SourceLocation.ofType("com.example.Order")),
            Map.of("collation", "en"));

    Dictionary dictionary = new Dictionary("", "", List.of(order));

    assertThat(dictionary.entities()).containsExactly(order);
    assertThat(order.fields().getFirst().path()).isEqualTo("items[].sku");
    assertThat(order.source()).contains(new SourceLocation("com.example.Order", ""));
    assertThat(order.deprecation().orElseThrow().since()).isEqualTo("0.2");
  }

  @Test
  void defaultsNullTextAndCollections() {
    FieldDescriptor f =
        new FieldDescriptor(
            "name",
            "name",
            LogicalType.STRING,
            null,
            false,
            null,
            null,
            null,
            null,
            false,
            null,
            null,
            Optional.empty(),
            Optional.empty(),
            null);

    assertThat(f.nativeType()).isEmpty();
    assertThat(f.classification()).isEqualTo(Classification.NONE);
    assertThat(f.description()).isEmpty();
    assertThat(f.owner()).isEmpty();
    assertThat(f.example()).isEmpty();
    assertThat(f.since()).isEmpty();
    assertThat(f.constraints()).isEmpty();
    assertThat(f.dialectAttributes()).isEmpty();
    assertThat(new Deprecation(null, null)).isEqualTo(new Deprecation("", ""));
    assertThat(new Dictionary(null, null, null).entities()).isEmpty();
    assertThat(new Dictionary(null, null, null).service()).isEmpty();
    assertThat(new Constraint("Size", null).parameters()).isEmpty();
  }

  @Test
  void rejectsMissingRequiredValues() {
    assertThatThrownBy(() ->
            new FieldDescriptor(
                "a",
                "a",
                null,
                null,
                false,
                null,
                null,
                null,
                null,
                false,
                null,
                null,
                Optional.empty(),
                Optional.empty(),
                null))
        .isInstanceOf(NullPointerException.class)
        .hasMessage("logicalType");
    assertThatThrownBy(() -> entity(" ", List.of())).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new SourceLocation(null, "x"))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> new Relationship("a", "", null))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new IndexDescriptor("idx", List.of(), false, null))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new Dictionary("", "", Arrays.asList((EntityDescriptor) null)))
        .isInstanceOf(NullPointerException.class);
  }

  @Test
  void rejectsNullInsideMaps() {
    Map<String, String> attributes = new HashMap<>();
    attributes.put("ttl", null);

    assertThatThrownBy(() -> new Constraint("Size", attributes))
        .isInstanceOf(NullPointerException.class);
  }

  @Test
  void sortsEntitiesByName() {
    Dictionary dictionary =
        new Dictionary(
            "", "", List.of(entity("Product", List.of()), entity("Customer", List.of())));

    assertThat(dictionary.entities())
        .extracting(EntityDescriptor::name)
        .containsExactly("Customer", "Product");
  }

  @Test
  void rejectsDuplicateEntityNames() {
    assertThatThrownBy(() ->
            new Dictionary("", "", List.of(entity("Order", List.of()), entity("Order", List.of()))))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Order");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "sku",
        "_id",
        "shippingAddress.postalCode",
        "items[].sku",
        "matrix[][]",
        "a.b[].c"
      })
  void acceptsValidPaths(String path) {
    assertThat(field(path).path()).isEqualTo(path);
  }

  @ParameterizedTest
  @ValueSource(strings = {"a..b", ".a", "a.", "items[0]", "a[]b", "[]", "a[", "a]"})
  void rejectsInvalidPaths(String path) {
    assertThatThrownBy(() -> field(path))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining(path);
  }

  @Test
  void copiesCollectionsDefensively() {
    List<FieldDescriptor> fields = new ArrayList<>(List.of(field("sku")));
    Map<String, String> attributes = new HashMap<>(Map.of("min", "1"));
    EntityDescriptor order = entity("Order", fields);
    Constraint size = new Constraint("Size", attributes);

    fields.add(field("other"));
    attributes.put("max", "9");

    assertThat(order.fields()).hasSize(1);
    assertThat(size.parameters()).containsOnlyKeys("min");
    assertThatThrownBy(() -> order.fields().add(field("x")))
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(() -> size.parameters().put("k", "v"))
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void equalByValue() {
    assertThat(field("items[].sku"))
        .isEqualTo(field("items[].sku"))
        .hasSameHashCodeAs(field("items[].sku"));
    assertThat(entity("Order", List.of(field("sku"))))
        .isEqualTo(entity("Order", List.of(field("sku"))))
        .isNotEqualTo(entity("Order", List.of(field("id"))));
    assertThat(new Dictionary("", "", List.of(entity("Order", List.of()))))
        .isEqualTo(new Dictionary("", "", List.of(entity("Order", List.of()))));
  }
}
