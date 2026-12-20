package io.github.jdholmes48.datadict.core.model;

/**
 * The store-independent type of a field. Dialects map each native type to one of these and keep the
 * original in {@link FieldDescriptor#nativeType()}.
 */
public enum LogicalType {
  ID,
  STRING,
  INTEGER,
  DECIMAL,
  BOOLEAN,
  TIMESTAMP,
  DATE,
  ENUM,
  OBJECT,
  ARRAY,
  REFERENCE,
  BINARY,
  /** The dialect could not map the native type. */
  UNKNOWN
}
