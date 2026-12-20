/**
 * The database-neutral canonical model of a data dictionary. Dialects build it, the processor
 * writes it to JSON, and the UI, REST and MCP adapters read it.
 *
 * <p>All types are immutable. Collections are copied into unmodifiable ones; a {@code null}
 * collection or optional text becomes empty, and required values reject {@code null}.
 * Store-specific detail goes in {@code nativeType} or {@code dialectAttributes}, never in new
 * shared fields.
 */
package io.github.jdholmes48.datadict.core.model;
