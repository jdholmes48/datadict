package io.github.jdholmes48.datadict.testkit;

import io.github.jdholmes48.datadict.core.MappingDialect;
import java.util.Map;

/**
 * Runs the contract against {@link ReferenceDialect}, which proves the contract is coherent. Its
 * annotations in package {@code reference} are compiled test classes, not fixture sources, so the
 * fixtures must find them on the classpath the way real fixtures find a store's annotations.
 */
class ReferenceDialectContractTest extends MappingDialectContractTest {

  @Override
  protected MappingDialect dialect() {
    return new ReferenceDialect();
  }

  @Override
  protected Map<String, String> fixtureSources() {
    return loadSources(
        "reference-fixtures",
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
