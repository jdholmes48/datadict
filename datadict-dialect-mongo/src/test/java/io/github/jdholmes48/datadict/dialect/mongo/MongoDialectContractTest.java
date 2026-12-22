package io.github.jdholmes48.datadict.dialect.mongo;

import io.github.jdholmes48.datadict.core.MappingDialect;
import io.github.jdholmes48.datadict.testkit.MappingDialectContractTest;
import java.util.Map;

/**
 * Runs the shared dialect contract against {@link MongoDialect} and real Spring Data annotations.
 */
class MongoDialectContractTest extends MappingDialectContractTest {

  @Override
  protected MappingDialect dialect() {
    return new MongoDialect();
  }

  @Override
  protected Map<String, String> fixtureSources() {
    return loadSources(
        "mongo-fixtures",
        "fixtures.Product",
        "fixtures.Customer",
        "fixtures.Address",
        "fixtures.Order",
        "fixtures.OrderItem",
        "fixtures.OrderStatus",
        "fixtures.BaseEntity",
        "fixtures.Invoice");
  }
}
