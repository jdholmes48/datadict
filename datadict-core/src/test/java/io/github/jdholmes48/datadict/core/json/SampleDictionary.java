package io.github.jdholmes48.datadict.core.json;

import io.github.jdholmes48.datadict.core.model.Classification;
import io.github.jdholmes48.datadict.core.model.Constraint;
import io.github.jdholmes48.datadict.core.model.Deprecation;
import io.github.jdholmes48.datadict.core.model.Dictionary;
import io.github.jdholmes48.datadict.core.model.EntityDescriptor;
import io.github.jdholmes48.datadict.core.model.FieldDescriptor;
import io.github.jdholmes48.datadict.core.model.IndexDescriptor;
import io.github.jdholmes48.datadict.core.model.LogicalType;
import io.github.jdholmes48.datadict.core.model.Relationship;
import io.github.jdholmes48.datadict.core.model.SourceLocation;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** A dictionary that uses every part of the model, for serialization tests. */
final class SampleDictionary {

  private SampleDictionary() {}

  static Dictionary create() {
    return new Dictionary("shop", "1.2.0", List.of(order(), customer()));
  }

  static EntityDescriptor order() {
    return new EntityDescriptor(
        "Order",
        "orders",
        "A customer's order. Quotes \"and\" back\\slashes,\ttabs and ünïcödé.",
        "orders-team",
        List.of(
            field("Order", "id", "_id", LogicalType.ID, true, Classification.NONE, List.of()),
            field(
                "Order",
                "shippingAddress.postalCode",
                "postalCode",
                LogicalType.STRING,
                false,
                Classification.PII,
                List.of(new Constraint("Size", Map.of("min", "3", "max", "10")))),
            field(
                "Order",
                "items[].sku",
                "sku",
                LogicalType.STRING,
                true,
                Classification.NONE,
                List.of(Constraint.of("NotBlank"))),
            new FieldDescriptor(
                "customerId",
                "customerId",
                LogicalType.REFERENCE,
                "ObjectId",
                true,
                Classification.NONE,
                "",
                "",
                "",
                true,
                "0.1",
                List.of(),
                Optional.of(new Deprecation("Use customer", "0.2")),
                Optional.empty(),
                Map.of("dbref", "false"))),
        List.of(
            new IndexDescriptor(
                "sku_idx",
                List.of("items[].sku"),
                false,
                Map.of("direction", "1", "sparse", "true"))),
        List.of(new Relationship("customerId", "Customer", Map.of())),
        Optional.empty(),
        Optional.of(SourceLocation.ofType("com.example.shop.Order")),
        Map.of("collation", "en", "capped", "false"));
  }

  static EntityDescriptor customer() {
    return new EntityDescriptor(
        "Customer",
        "customers",
        "",
        "",
        List.of(
            field(
                "Customer",
                "email",
                "email",
                LogicalType.STRING,
                true,
                Classification.PII,
                List.of(Constraint.of("Email")))),
        List.of(),
        List.of(),
        Optional.of(new Deprecation("", "")),
        Optional.empty(),
        Map.of());
  }

  private static FieldDescriptor field(
      String owner,
      String path,
      String storageName,
      LogicalType type,
      boolean required,
      Classification classification,
      List<Constraint> constraints) {
    return new FieldDescriptor(
        path,
        storageName,
        type,
        "String",
        required,
        classification,
        "The " + path + ".",
        classification == Classification.PII ? "privacy-team" : "",
        classification == Classification.PII ? "fake-value" : "",
        false,
        "",
        constraints,
        Optional.empty(),
        Optional.of(new SourceLocation("com.example.shop." + owner, storageName)),
        Map.of());
  }
}
