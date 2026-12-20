package io.github.jdholmes48.datadict.core.model;

/** How sensitive a field's data is. Redaction in the core uses this to decide what to hide. */
public enum Classification {
  /** Not sensitive. */
  NONE,
  /** Personally identifiable information. */
  PII,
  /** Sensitive but not personal, such as secrets or internal financial data. */
  SENSITIVE
}
