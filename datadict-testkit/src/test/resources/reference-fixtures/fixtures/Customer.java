package fixtures;

import reference.Entity;
import reference.Id;
import reference.Ignore;
import reference.Stored;

@Entity("customers")
public class Customer {
  static final String KIND = "customer";

  @Id String id;

  @Stored("email_address")
  String email;

  Address shippingAddress;

  @Ignore String displayName;
}
