package fixtures;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

@Document("customers")
public class Customer {
  static final String KIND = "customer";

  @Id String id;

  @Field("email_address")
  String email;

  Address shippingAddress;

  @Transient String displayName;
}
