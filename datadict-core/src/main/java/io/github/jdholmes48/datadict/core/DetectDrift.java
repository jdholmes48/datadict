package io.github.jdholmes48.datadict.core;

/**
 * Driving port that compares the indexes and fields a dictionary declares with those in a live
 * database.
 *
 * <p>Implemented in the core, using a store's schema introspector. Called by the Spring Boot
 * starter and the Maven plugin.
 *
 * <p>Placeholder: operations are added when the first caller needs them.
 */
public interface DetectDrift {}
