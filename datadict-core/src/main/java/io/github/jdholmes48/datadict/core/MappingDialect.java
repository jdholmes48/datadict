package io.github.jdholmes48.datadict.core;

import io.github.jdholmes48.datadict.core.model.EntityDescriptor;
import javax.lang.model.element.TypeElement;

/**
 * Driven port that turns a store's mapping annotations into the canonical model.
 *
 * <p>Implemented by dialect modules such as {@code datadict-dialect-mongo}, and registered in
 * {@code META-INF/services/io.github.jdholmes48.datadict.core.MappingDialect}. Called by the
 * annotation processor, which finds dialects with {@link java.util.ServiceLoader}.
 *
 * <p>Dialects run inside the compiler: they read source elements through {@code javax.lang.model}
 * and match annotations by fully qualified name as a string, never by loading annotation classes.
 * Implementations must pass {@code MappingDialectContractTest} in {@code datadict-testkit}.
 */
public interface MappingDialect {

  /**
   * A short, stable name for this dialect, such as {@code mongo}. Used in messages and to tell
   * dialects apart; it never changes between releases.
   *
   * @return the dialect id
   */
  String id();

  /**
   * Whether this dialect understands the type, usually because it carries the store's entity
   * annotation. The processor calls {@link #describe} only for types where this returns {@code
   * true}.
   *
   * @param type a class from the application being compiled
   * @return {@code true} if this dialect can describe the type
   */
  boolean supports(TypeElement type);

  /**
   * Describes one entity. Problems in the user's code are reported through {@code context} rather
   * than thrown; the dialect still returns its best description.
   *
   * @param type a type for which {@link #supports} returned {@code true}
   * @param context compiler utilities and message reporting for this compilation
   * @return the entity, with every field the dialect could read
   */
  EntityDescriptor describe(TypeElement type, DialectContext context);
}
