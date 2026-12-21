package io.github.jdholmes48.datadict.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Adds business metadata to a field or record component that its mapping annotations do not carry.
 *
 * <p>Optional: datadict documents fields without it, taking descriptions from Javadoc. Read only by
 * the datadict annotation processor at compile time, so nothing ships in your bytecode.
 *
 * {@snippet :
 * public class Customer {
 *   @DataField(pii = true, example = "someone@example.com")
 *   private String email;
 *
 *   @DataField(internal = true, since = "1.4")
 *   private String fraudScore;
 * }
 * }
 */
@Retention(RetentionPolicy.SOURCE)
@Target({ElementType.FIELD, ElementType.RECORD_COMPONENT})
public @interface DataField {

  /**
   * Describes the field. Leave empty to use the field's Javadoc.
   *
   * @return the description, or empty
   */
  String description() default "";

  /**
   * The team or person responsible for the field's data, when it differs from the entity's owner.
   *
   * @return the owner, or empty to inherit the entity's
   */
  String owner() default "";

  /**
   * Whether the field holds personally identifiable information. Takes precedence over {@link
   * #sensitive()}.
   *
   * @return {@code true} for personal data
   */
  boolean pii() default false;

  /**
   * Whether the field holds sensitive data that is not personal, such as secrets or internal
   * financial figures.
   *
   * @return {@code true} for sensitive data
   */
  boolean sensitive() default false;

  /**
   * An illustrative value. Must be obviously fake: datadict checks examples and fails the build on
   * values that look real, such as a real-looking card number.
   *
   * @return the example, or empty
   */
  String example() default "";

  /**
   * Whether the field is an implementation detail, hidden from the restricted view of the
   * dictionary.
   *
   * @return {@code true} to hide the field from restricted views
   */
  boolean internal() default false;

  /**
   * The application version that added the field.
   *
   * @return the version, or empty when not set
   */
  String since() default "";
}
