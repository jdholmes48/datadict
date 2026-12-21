package fixtures;

import java.math.BigDecimal;
import reference.Entity;

@Entity("invoices")
public class Invoice extends BaseEntity {
  BigDecimal total;
}
