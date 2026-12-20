/**
 * The compile-time annotation processor. It discovers entity classes, delegates to {@code
 * MappingDialect} adapters loaded through {@link java.util.ServiceLoader}, and writes the data
 * dictionary JSON into the build output.
 */
package io.github.jdholmes48.datadict.processor;
