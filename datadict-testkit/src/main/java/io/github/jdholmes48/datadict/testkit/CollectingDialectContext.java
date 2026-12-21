package io.github.jdholmes48.datadict.testkit;

import static java.lang.String.format;

import io.github.jdholmes48.datadict.core.DialectContext;
import io.github.jdholmes48.datadict.core.model.Constraint;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.processing.ProcessingEnvironment;
import javax.lang.model.element.Element;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;

/**
 * A {@link DialectContext} for contract tests that records messages instead of failing the build.
 */
final class CollectingDialectContext implements DialectContext {

  private final ProcessingEnvironment environment;
  private final List<String> errors = new ArrayList<>();
  private final List<String> warnings = new ArrayList<>();

  CollectingDialectContext(ProcessingEnvironment environment) {
    this.environment = environment;
  }

  @Override
  public Elements elements() {
    return environment.getElementUtils();
  }

  @Override
  public Types types() {
    return environment.getTypeUtils();
  }

  @Override
  public String javadoc(Element element) {
    // shortcut: only trims whitespace; switch to the shared core function from #6 when it lands.
    String comment = elements().getDocComment(element);
    return comment == null ? "" : comment.strip();
  }

  @Override
  public List<Constraint> constraints(Element element) {
    // shortcut: no constraints until the shared Jakarta Validation reader lands in #8; use it then.
    return List.of();
  }

  @Override
  public void warning(String message, Element element) {
    warnings.add(format("%s: %s", element, message));
  }

  @Override
  public void error(String message, Element element) {
    errors.add(format("%s: %s", element, message));
  }

  List<String> errors() {
    return List.copyOf(errors);
  }

  List<String> warnings() {
    return List.copyOf(warnings);
  }
}
