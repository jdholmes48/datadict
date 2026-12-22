package io.github.jdholmes48.datadict.processor;

import static java.lang.String.format;

import io.github.jdholmes48.datadict.core.DialectContext;
import io.github.jdholmes48.datadict.core.javadoc.Javadoc;
import io.github.jdholmes48.datadict.core.model.Constraint;
import io.github.jdholmes48.datadict.core.validation.ConstraintReader;
import java.util.List;
import javax.annotation.processing.ProcessingEnvironment;
import javax.lang.model.element.Element;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import javax.tools.Diagnostic;

/** The {@link DialectContext} of a real build: messages go to the compiler. */
final class ProcessorContext implements DialectContext {

  private final ProcessingEnvironment environment;

  ProcessorContext(ProcessingEnvironment environment) {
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
    return Javadoc.toDescription(elements().getDocComment(element));
  }

  @Override
  public List<Constraint> constraints(Element element) {
    return ConstraintReader.read(element);
  }

  @Override
  public void warning(String message, Element element) {
    print(Diagnostic.Kind.WARNING, message, element);
  }

  @Override
  public void error(String message, Element element) {
    print(Diagnostic.Kind.ERROR, message, element);
  }

  private void print(Diagnostic.Kind kind, String message, Element element) {
    environment.getMessager().printMessage(kind, format("datadict: %s", message), element);
  }
}
