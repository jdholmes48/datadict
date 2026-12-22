package fixtures;

import java.time.Instant;
import org.springframework.data.annotation.Id;

public abstract class BaseEntity {
  @Id String id;
  Instant createdAt;
}
