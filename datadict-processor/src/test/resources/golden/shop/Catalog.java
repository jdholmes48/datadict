package shop;

import org.springframework.data.mongodb.core.mapping.Document;

/** Not an entity itself, but holds one. */
public final class Catalog {
  private Catalog() {}

  /** Something the shop sells. */
  @Document("products")
  public static class Product {
    private String id;

    private String sku;
  }
}
