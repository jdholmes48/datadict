package io.github.jdholmes48.datadict.testkit;

import static java.lang.String.format;

import io.github.jdholmes48.datadict.core.MappingDialect;
import io.github.jdholmes48.datadict.core.model.EntityDescriptor;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.ElementFilter;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;

/**
 * Compiles fixture sources in memory and hands every top-level type to a dialect while the
 * compiler's elements are still valid.
 *
 * <p>Used by {@link MappingDialectContractTest}, and by dialect modules' own tests for behavior
 * that is specific to one store and so not part of the shared contract.
 */
public final class FixtureCompiler {

  /**
   * What the dialect produced.
   *
   * @param supported qualified names of the types the dialect supports
   * @param entities descriptors by qualified type name
   * @param errors errors the dialect reported
   * @param warnings warnings the dialect reported
   */
  public record Result(
      Set<String> supported,
      Map<String, EntityDescriptor> entities,
      List<String> errors,
      List<String> warnings) {}

  private FixtureCompiler() {}

  /**
   * Compiles the sources with the test's classpath and describes every supported type.
   *
   * @param dialect the dialect under test
   * @param sources source text by qualified class name
   * @return what the dialect produced
   * @throws AssertionError if the sources do not compile
   */
  public static Result compile(MappingDialect dialect, Map<String, String> sources) {
    JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
    if (compiler == null) {
      throw new IllegalStateException("No Java compiler found: run the tests on a JDK, not a JRE");
    }
    List<JavaFileObject> files =
        sources.entrySet().stream().map(e -> source(e.getKey(), e.getValue())).toList();
    DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
    DescribingProcessor processor = new DescribingProcessor(dialect);
    JavaCompiler.CompilationTask task =
        compiler.getTask(
            null,
            null,
            diagnostics,
            List.of("-proc:only", "-classpath", System.getProperty("java.class.path")),
            null,
            files);
    task.setProcessors(List.of(processor));
    boolean compiled = task.call();

    List<String> compileErrors =
        diagnostics.getDiagnostics().stream()
            .filter(d -> d.getKind() == Diagnostic.Kind.ERROR)
            .map(Object::toString)
            .toList();
    if (!compiled || !compileErrors.isEmpty()) {
      throw new AssertionError(
          format("Fixture sources do not compile:%n%s", String.join("\n", compileErrors)));
    }
    return new Result(
        Set.copyOf(processor.supported),
        Map.copyOf(processor.entities),
        processor.context.errors(),
        processor.context.warnings());
  }

  private static JavaFileObject source(String qualifiedName, String text) {
    URI uri = URI.create(format("string:///%s.java", qualifiedName.replace('.', '/')));
    return new SimpleJavaFileObject(uri, JavaFileObject.Kind.SOURCE) {
      @Override
      public CharSequence getCharContent(boolean ignoreEncodingErrors) {
        return text;
      }
    };
  }

  /** Runs in the first round, when every fixture type is a root element. */
  private static final class DescribingProcessor extends AbstractProcessor {

    private final MappingDialect dialect;
    private final Set<String> supported = new LinkedHashSet<>();
    private final Map<String, EntityDescriptor> entities = new LinkedHashMap<>();
    private CollectingDialectContext context;

    DescribingProcessor(MappingDialect dialect) {
      this.dialect = dialect;
    }

    @Override
    public Set<String> getSupportedAnnotationTypes() {
      return Set.of("*");
    }

    @Override
    public SourceVersion getSupportedSourceVersion() {
      return SourceVersion.latestSupported();
    }

    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment round) {
      if (context == null) {
        context = new CollectingDialectContext(processingEnv);
      }
      for (TypeElement type : ElementFilter.typesIn(round.getRootElements())) {
        if (dialect.supports(type)) {
          String name = type.getQualifiedName().toString();
          supported.add(name);
          entities.put(name, dialect.describe(type, context));
        }
      }
      return false;
    }
  }
}
