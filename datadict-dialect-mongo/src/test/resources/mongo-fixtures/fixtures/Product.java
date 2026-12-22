package fixtures;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** A product for sale. */
@Document("products")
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
