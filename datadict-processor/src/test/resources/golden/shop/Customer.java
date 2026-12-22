package shop;

import io.github.jdholmes48.datadict.annotations.DataEntity;
import io.github.jdholmes48.datadict.annotations.DataField;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/** Javadoc that the annotation replaces. */
@DataEntity(description = "Someone who buys from the shop.", owner = "customers-team")
@Document("customers")
public class Customer {
  @Id private String id;

  /** How to reach the customer &amp; send receipts. */
  @DataField(pii = true, example = "someone@example.com", owner = "privacy-team")
  @Indexed(unique = true)
  private String email;
}
