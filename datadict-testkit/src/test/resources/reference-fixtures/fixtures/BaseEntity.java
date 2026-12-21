package fixtures;

import java.time.Instant;
import reference.Id;

public abstract class BaseEntity {
  @Id String id;
  Instant createdAt;
}
