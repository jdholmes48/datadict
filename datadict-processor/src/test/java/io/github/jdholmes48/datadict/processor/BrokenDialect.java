package io.github.jdholmes48.datadict.processor;

import io.github.jdholmes48.datadict.core.DialectContext;
import io.github.jdholmes48.datadict.core.MappingDialect;
import io.github.jdholmes48.datadict.core.model.EntityDescriptor;
import javax.lang.model.element.TypeElement;

/**
 * A dialect with a bug, to check that the processor reports it without a stack trace. Registered
 * for tests only; it claims nothing but classes named {@code Broken}, and fails to decide on
 * classes named {@code Fragile}.
 */
public final class BrokenDialect implements MappingDialect {

  @Override
  public String id() {
    return "broken";
  }

  @Override
  public boolean supports(TypeElement type) {
    if (type.getSimpleName().contentEquals("Fragile")) {
      throw new IllegalStateException("bug in supports");
    }
    return type.getSimpleName().contentEquals("Broken");
  }

  @Override
  public EntityDescriptor describe(TypeElement type, DialectContext context) {
    throw new IllegalStateException("bug in the dialect");
  }
}
