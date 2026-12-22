package io.github.jdholmes48.datadict.core;

import io.github.jdholmes48.datadict.core.model.Constraint;
import java.util.List;
import javax.lang.model.element.Element;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;

/**
 * What a {@link MappingDialect} can use while describing an entity: compiler utilities, Javadoc,
 * the shared constraint reader and message reporting.
 *
 * <p>Implemented by the annotation processor, one instance per compilation round. Called by
 * dialects from {@link MappingDialect#describe}.
 */
public interface DialectContext {

  /**
   * The compiler's element utilities.
   *
   * @return the element utilities for this compilation
   */
  Elements elements();

  /**
   * The compiler's type utilities.
   *
   * @return the type utilities for this compilation
   */
  Types types();

  /**
   * The Javadoc of an element as plain text, or an empty string when it has none.
   *
   * @param element a class, field or accessor
   * @return the description, never {@code null}
   */
  String javadoc(Element element);

  /**
   * Reads the Jakarta Validation constraints on an element. Shared by every dialect, because
   * constraints mean the same whatever the store. Pass the result to {@link
   * io.github.jdholmes48.datadict.core.validation.ConstraintReader#required} to decide whether the
   * field is required.
   *
   * @param element a field or accessor
   * @return the constraints in declaration order, possibly empty
   */
  List<Constraint> constraints(Element element);

  /**
   * Reports a warning about an element in the user's code. The build continues.
   *
   * @param message what is wrong and how to fix it; must not contain example values
   * @param element the element the warning is about
   */
  void warning(String message, Element element);

  /**
   * Reports an error about an element in the user's code. The build fails once the processor
   * finishes.
   *
   * @param message what is wrong and how to fix it; must not contain example values
   * @param element the element the error is about
   */
  void error(String message, Element element);
}
