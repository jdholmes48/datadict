package io.github.jdholmes48.datadict.core.lint;

/**
 * A kind of real-looking value that {@link ExampleLinter} rejects in {@code @DataField(example)}.
 *
 * <p>Used by the annotation processor to build its message. Neither text includes the example, so
 * messages never repeat a real value.
 */
public enum ExampleRule {

  /** An email address outside the domains reserved for documentation. */
  EMAIL(
      "a real email address",
      "use an address at example.com, example.org or example.net, or at a .test domain"),

  /** A phone number outside the 555-0100 to 555-0199 range reserved for fiction. */
  PHONE(
      "a real phone number",
      "use a number in the reserved 555-0100 to 555-0199 range, such as 202-555-0143"),

  /** A US Social Security number that could have been issued. */
  SSN(
      "a US Social Security number",
      "use a number that is never issued, such as one starting with 000, 666 or 9"),

  /** A card number that passes the Luhn check. */
  CARD_NUMBER(
      "a card number, because it passes the Luhn check",
      "change a digit so the check fails, or use the same digit throughout");

  private final String description;
  private final String advice;

  ExampleRule(String description, String advice) {
    this.description = description;
    this.advice = advice;
  }

  /**
   * What the example looks like, such as {@code a real email address}.
   *
   * @return the description, without the example itself
   */
  public String description() {
    return description;
  }

  /**
   * How to fix the example.
   *
   * @return the advice, without the example itself
   */
  public String advice() {
    return advice;
  }
}
