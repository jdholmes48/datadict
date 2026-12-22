package fixtures;

import java.math.BigDecimal;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("invoices")
public class Invoice extends BaseEntity {
  BigDecimal total;
}
