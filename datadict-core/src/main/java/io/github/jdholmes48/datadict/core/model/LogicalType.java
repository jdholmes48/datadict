package io.github.jdholmes48.datadict.core.model;

/**
 * The store-independent type of a field. Dialects map each native type to one of these and keep the
 * original in {@link FieldDescriptor#nativeType()}.
 */
public enum LogicalType {
  /** Primary key or document identifier. */
  ID,
  /** Text. */
  STRING,
  /** Whole number of any width. */
  INTEGER,
  /** Fractional or arbitrary-precision number. */
  DECIMAL,
  /** True or false. */
  BOOLEAN,
  /** Instant in time, with or without a zone. */
  TIMESTAMP,
  /** Calendar date without a time. */
  DATE,
  /** One of a fixed set of named values. */
  ENUM,
  /** Embedded object; its fields are listed separately. */
  OBJECT,
  /** List or set; element fields use a {@code []} path. */
  ARRAY,
  /** Reference to another entity. */
  REFERENCE,
  /** Raw bytes. */
  BINARY,
  /** The dialect could not map the native type. */
  UNKNOWN
}
