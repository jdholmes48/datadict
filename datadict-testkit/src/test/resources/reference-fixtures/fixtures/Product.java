package fixtures;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import reference.Entity;
import reference.Id;

/** A product for sale. */
@Entity("products")
public class Product {
  @Id String id;

  /** Display name. */
  @NotNull String name;

  BigDecimal price;
  int stock;
  boolean active;
  Instant createdAt;
  LocalDate releaseDate;
}
