package io.github.jdholmes48.datadict.core;

/**
 * Driving port that reads a dictionary for display, with redaction applied for the caller's view
 * level.
 *
 * <p>Implemented in the core, so redaction happens in one place. Called by the UI, REST and MCP
 * adapters, which only ever receive already-redacted data.
 *
 * <p>Placeholder: operations are added when the first caller needs them.
 */
public interface QueryDictionary {}
