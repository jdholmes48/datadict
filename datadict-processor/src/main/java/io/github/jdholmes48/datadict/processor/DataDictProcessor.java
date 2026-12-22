package io.github.jdholmes48.datadict.processor;

import static java.lang.String.format;
import static java.nio.charset.StandardCharsets.UTF_8;

import io.github.jdholmes48.datadict.core.MappingDialect;
import io.github.jdholmes48.datadict.core.json.DictionaryJson;
import io.github.jdholmes48.datadict.core.lint.ExampleLinter;
import io.github.jdholmes48.datadict.core.lint.ExampleRule;
import io.github.jdholmes48.datadict.core.model.Dictionary;
import io.github.jdholmes48.datadict.core.model.EntityDescriptor;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.stream.Collectors;
import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.Messager;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.ElementFilter;
import javax.tools.Diagnostic;
import javax.tools.FileObject;
import javax.tools.StandardLocation;

/**
 * Generates {@code META-INF/datadict/data-dictionary.json} while the application compiles.
 *
 * <p>Found by the compiler through {@code META-INF/services/javax.annotation.processing.Processor}
 * when this module is on the annotation processor path; applications do not call it. It hands every
 * type to the first {@link MappingDialect} that supports it, merges {@code @DataEntity} and
 * {@code @DataField} metadata into the result, and writes the dictionary once compilation is over.
 *
 * <p>Options, passed as {@code -A<name>=<value>}: {@value #SERVICE_OPTION} names the application
 * and {@value #VERSION_OPTION} gives its version; both are empty when not set. {@value
 * #LINT_OPTION} set to {@code warn} reports real-looking examples as warnings instead of errors.
 */
public final class DataDictProcessor extends AbstractProcessor {

  /** The processor option that names the application. */
  public static final String SERVICE_OPTION = "datadict.service";

  /** The processor option that gives the application's version. */
  public static final String VERSION_OPTION = "datadict.version";

  /**
   * The processor option that sets how real-looking {@code @DataField(example)} values are
   * reported: {@code error}, the default, or {@code warn}.
   */
  public static final String LINT_OPTION = "datadict.lint.examples";

  static final String RESOURCE = "META-INF/datadict/data-dictionary.json";

  private final Map<String, EntityDescriptor> entities = new LinkedHashMap<>();
  private final Map<String, TypeElement> typesByEntityName = new LinkedHashMap<>();
  private List<MappingDialect> dialects = List.of();
  private ProcessorContext context;
  private Messager messager;
  private Diagnostic.Kind lintKind = Diagnostic.Kind.ERROR;
  private final Set<Element> linted = new HashSet<>();

  /** Creates the processor; called by the compiler. */
  public DataDictProcessor() {}

  @Override
  public synchronized void init(ProcessingEnvironment environment) {
    super.init(environment);
    messager = environment.getMessager();
    context = new ProcessorContext(environment);
    String lint = environment.getOptions().getOrDefault(LINT_OPTION, "error");
    switch (lint) {
      case "error" -> lintKind = Diagnostic.Kind.ERROR;
      case "warn" -> lintKind = Diagnostic.Kind.WARNING;
      default ->
          messager.printMessage(
              Diagnostic.Kind.WARNING,
              format(
                  "datadict: -A%s=%s is not error or warn, so examples are checked as errors",
                  LINT_OPTION, lint));
    }
    try {
      dialects =
          ServiceLoader.load(MappingDialect.class, getClass().getClassLoader()).stream()
              .map(ServiceLoader.Provider::get)
              .sorted(Comparator.comparing(MappingDialect::id))
              .toList();
    } catch (ServiceConfigurationError e) {
      messager.printMessage(
          Diagnostic.Kind.ERROR, format("datadict: could not load a dialect: %s", e.getMessage()));
      return;
    }
    if (dialects.isEmpty()) {
      messager.printMessage(
          Diagnostic.Kind.WARNING,
          "datadict: no dialect found on the annotation processor path, so no dictionary is"
              + " written; add one such as datadict-dialect-mongo");
    }
  }

  @Override
  public Set<String> getSupportedAnnotationTypes() {
    return Set.of("*");
  }

  @Override
  public Set<String> getSupportedOptions() {
    return Set.of(SERVICE_OPTION, VERSION_OPTION, LINT_OPTION);
  }

  @Override
  public SourceVersion getSupportedSourceVersion() {
    return SourceVersion.latestSupported();
  }

  @Override
  public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment round) {
    if (round.processingOver()) {
      if (!round.errorRaised()) {
        write();
      }
    } else {
      for (TypeElement type : withNested(ElementFilter.typesIn(round.getRootElements()))) {
        describe(type);
      }
    }
    // Other processors may also want these annotations.
    return false;
  }

  private static List<TypeElement> withNested(Iterable<TypeElement> types) {
    List<TypeElement> all = new ArrayList<>();
    for (TypeElement type : types) {
      all.add(type);
      all.addAll(withNested(ElementFilter.typesIn(type.getEnclosedElements())));
    }
    return all;
  }

  private void describe(TypeElement type) {
    List<MappingDialect> supporting = new ArrayList<>();
    for (MappingDialect dialect : dialects) {
      try {
        if (dialect.supports(type)) {
          supporting.add(dialect);
        }
      } catch (RuntimeException e) {
        reportFailure(dialect, e, type);
        return;
      }
    }
    if (supporting.isEmpty()) {
      return;
    }
    if (supporting.size() > 1) {
      messager.printMessage(
          Diagnostic.Kind.ERROR,
          format(
              "datadict: the %s dialects all support this type, so its mapping is ambiguous;"
                  + " keep only one store's mapping annotations on it",
              supporting.stream().map(MappingDialect::id).collect(Collectors.joining(", "))),
          type);
      return;
    }
    MappingDialect dialect = supporting.getFirst();
    EntityDescriptor entity;
    try {
      entity = Metadata.apply(dialect.describe(type, context), type, processingEnv, this::lint);
    } catch (RuntimeException e) {
      reportFailure(dialect, e, type);
      return;
    }
    TypeElement clash = typesByEntityName.putIfAbsent(entity.name(), type);
    if (clash != null) {
      messager.printMessage(
          Diagnostic.Kind.ERROR,
          format(
              "datadict: %s is also named %s; entity names must be unique, so rename one",
              clash.getQualifiedName(), entity.name()),
          type);
      return;
    }
    entities.put(entity.name(), entity);
  }

  /**
   * Reports each rule an example breaks, once per member even when the member is embedded in
   * several places. The message names the rule, never the value.
   */
  private void lint(Element member, String example) {
    if (!linted.add(member)) {
      return;
    }
    for (ExampleRule rule : ExampleLinter.check(example)) {
      String downgrade =
          lintKind == Diagnostic.Kind.ERROR
              ? format(", or pass -A%s=warn to report this as a warning", LINT_OPTION)
              : "";
      messager.printMessage(
          lintKind,
          format(
              "datadict: the example looks like %s; %s%s",
              rule.description(), rule.advice(), downgrade),
          member);
    }
  }

  /** The user cannot fix a dialect bug, but a stack trace in their build helps nobody. */
  private void reportFailure(MappingDialect dialect, RuntimeException e, TypeElement type) {
    messager.printMessage(
        Diagnostic.Kind.ERROR,
        format(
            "datadict: the %s dialect failed on this type (%s); please report it as a datadict bug",
            dialect.id(), e),
        type);
  }

  private void write() {
    if (entities.isEmpty()) {
      return;
    }
    Map<String, String> options = processingEnv.getOptions();
    String service = options.getOrDefault(SERVICE_OPTION, "");
    if (service.isBlank()) {
      messager.printMessage(
          Diagnostic.Kind.WARNING,
          format(
              "datadict: no service name set; pass -A%s=<name> to the compiler", SERVICE_OPTION));
    }
    Dictionary dictionary =
        new Dictionary(
            service, options.getOrDefault(VERSION_OPTION, ""), List.copyOf(entities.values()));
    try {
      FileObject file =
          processingEnv
              .getFiler()
              .createResource(
                  StandardLocation.CLASS_OUTPUT,
                  "",
                  RESOURCE,
                  typesByEntityName.values().toArray(Element[]::new));
      try (Writer writer = new OutputStreamWriter(file.openOutputStream(), UTF_8)) {
        writer.write(DictionaryJson.write(dictionary));
      }
    } catch (IOException | RuntimeException e) {
      messager.printMessage(
          Diagnostic.Kind.ERROR, format("datadict: could not write %s: %s", RESOURCE, e));
    }
  }
}
