package io.github.jdholmes48.datadict.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Adds business metadata to an entity class that its mapping annotations do not carry.
 *
 * <p>Optional: datadict documents entities without it, taking descriptions from Javadoc. Read only
 * by the datadict annotation processor at compile time, so nothing ships in your bytecode.
 *
 * {@snippet :
 * @DataEntity(owner = "orders-team")
 * @Document("orders")
 * public class Order { ... }
 * }
 */
@Retention(RetentionPolicy.SOURCE)
@Target(ElementType.TYPE)
public @interface DataEntity {

  /**
   * Describes the entity. Leave empty to use the class's Javadoc.
   *
   * @return the description, or empty
   */
  String description() default "";

  /**
   * The team or person responsible for the entity's data.
   *
   * @return the owner, or empty when not set
   */
  String owner() default "";
}
