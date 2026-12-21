package fixtures;

import java.util.List;
import reference.Entity;
import reference.Id;
import reference.Ref;

@Entity("orders")
public class Order {
  @Id String id;
  OrderStatus status;
  List<OrderItem> items;
  List<String> tags;
  @Ref Customer customer;
}
