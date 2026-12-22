package shop;

import io.github.jdholmes48.datadict.annotations.DataField;

/** A postal address. */
public class Address {
  /** Street and house number. */
  @DataField(pii = true, example = "1 Example Street")
  private String street;

  /** Inherits PII from the field that holds the address. */
  private String postalCode;
}
