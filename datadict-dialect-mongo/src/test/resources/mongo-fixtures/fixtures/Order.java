package fixtures;

import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.DBRef;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "orders")
public class Order {
  @Id String id;
  OrderStatus status;
  List<OrderItem> items;
  List<String> tags;
  @DBRef Customer customer;
}
