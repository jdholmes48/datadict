package shop;

import io.github.jdholmes48.datadict.annotations.DataEntity;
import io.github.jdholmes48.datadict.annotations.DataField;
import java.time.Instant;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.DBRef;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * A customer's order, from checkout to delivery.
 *
 * <p>Totals are in the {@code currency} of the shop.
 *
 * @since 1.0
 */
@DataEntity(owner = "orders-team")
@Document("orders")
public class Order {
  @Id private String id;

  /** When the customer placed the order. */
  private Instant placedAt;

  /** Replaced by the annotation's description. */
  @DataField(description = "Where the parcel goes.", pii = true)
  private Address shippingAddress;

  private List<OrderItem> items;

  @DataField(sensitive = true, since = "1.2")
  private List<String> couponCodes;

  @DataField(internal = true, since = "1.4")
  private String riskScore;

  @DBRef private Customer customer;
}
