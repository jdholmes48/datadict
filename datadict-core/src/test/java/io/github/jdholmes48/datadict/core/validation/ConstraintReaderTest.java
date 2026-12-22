package io.github.jdholmes48.datadict.core.validation;

import static java.lang.String.format;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.jdholmes48.datadict.core.model.Constraint;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.util.ElementFilter;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Compiles a sample class against stub declarations of the Jakarta Validation annotations. The
 * reader matches by name, so stubs prove the same as the real API without a core dependency.
 */
class ConstraintReaderTest {

  private static final String REPORTING =
      "String message() default \"\"; Class<?>[] groups() default {};";

  /** Stub annotation declarations by simple name, in {@code jakarta.validation.constraints}. */
  private static final Map<String, String> STUBS =
      Map.ofEntries(
          Map.entry("NotNull", ""),
          Map.entry("NotBlank", ""),
          Map.entry("NotEmpty", ""),
          Map.entry(
              "Size",
              "int min() default 0; int max() default Integer.MAX_VALUE;"
                  + " @interface List { Size[] value(); }"),
          Map.entry("Min", "long value();"),
          Map.entry("Max", "long value();"),
          Map.entry("DecimalMin", "String value(); boolean inclusive() default true;"),
          Map.entry("DecimalMax", "String value(); boolean inclusive() default true;"),
          Map.entry(
              "Pattern",
              "String regexp(); Flag[] flags() default {};"
                  + " enum Flag { CASE_INSENSITIVE, MULTILINE }"),
          Map.entry("Email", "String regexp() default \".*\";"),
          Map.entry("Positive", ""),
          Map.entry("PositiveOrZero", ""),
          Map.entry("Negative", ""),
          Map.entry("NegativeOrZero", ""),
          Map.entry("Past", ""),
          Map.entry("Future", ""),
          Map.entry("Digits", "int integer(); int fraction();"));

  private static final String SAMPLE =
      """
      package sample;

      import jakarta.validation.constraints.*;

      class Sample {
        @NotNull String notNull;
        @NotBlank String notBlank;
        @NotEmpty String notEmpty;
        @Size(min = 2, max = 10) String size;
        @Size(max = 10) String sizeMaxOnly;
        @Min(1) int min;
        @Max(99) int max;
        @DecimalMin(value = "0.01", inclusive = false) String decimalMin;
        @DecimalMax("999.99") String decimalMax;
        @Pattern(regexp = "[A-Z]{3}-\\\\d+", flags = {Pattern.Flag.CASE_INSENSITIVE, Pattern.Flag.MULTILINE})
        String pattern;
        @Email String email;
        @Positive int positive;
        @PositiveOrZero int positiveOrZero;
        @Negative int negative;
        @NegativeOrZero int negativeOrZero;
        @Past java.time.Instant past;
        @Future java.time.Instant future;
        @NotNull(message = "required", groups = Object.class) String reportingOnly;
        @Digits(integer = 5, fraction = 2) String unlisted;
        @custom.SkuFormat String custom;
        @custom.NotNull String customNotNull;
        @other.NotNull @Deprecated String notConstraints;
        @Size(min = 1) @Size(max = 5) String repeated;
        @NotBlank @Size(max = 3) @Pattern(regexp = "x") String ordered;
        String unconstrained;
      }
      """;

  private static Map<String, List<Constraint>> constraintsByField;

  @BeforeAll
  static void compileSample() {
    Map<String, String> sources = new LinkedHashMap<>();
    STUBS.forEach((name, body) ->
        sources.put(
            format("jakarta.validation.constraints.%s", name),
            format(
                "package jakarta.validation.constraints; %s public @interface %s { %s %s }",
                name.equals("Size") ? "@java.lang.annotation.Repeatable(Size.List.class)" : "",
                name,
                REPORTING,
                body)));
    sources.put(
        "jakarta.validation.Constraint",
        "package jakarta.validation; public @interface Constraint {}");
    sources.put(
        "custom.SkuFormat",
        "package custom; @jakarta.validation.Constraint public @interface SkuFormat {}");
    sources.put(
        "custom.NotNull",
        "package custom; @jakarta.validation.Constraint public @interface NotNull {}");
    sources.put("other.NotNull", "package other; public @interface NotNull {}");
    sources.put("sample.Sample", SAMPLE);
    constraintsByField = compile(sources);
  }

  static Stream<Arguments> supportedConstraints() {
    return Stream.of(
        Arguments.of("notNull", new Constraint("NotNull", Map.of())),
        Arguments.of("notBlank", new Constraint("NotBlank", Map.of())),
        Arguments.of("notEmpty", new Constraint("NotEmpty", Map.of())),
        Arguments.of("size", new Constraint("Size", Map.of("min", "2", "max", "10"))),
        Arguments.of("sizeMaxOnly", new Constraint("Size", Map.of("max", "10"))),
        Arguments.of("min", new Constraint("Min", Map.of("value", "1"))),
        Arguments.of("max", new Constraint("Max", Map.of("value", "99"))),
        Arguments.of(
            "decimalMin",
            new Constraint("DecimalMin", Map.of("value", "0.01", "inclusive", "false"))),
        Arguments.of("decimalMax", new Constraint("DecimalMax", Map.of("value", "999.99"))),
        Arguments.of(
            "pattern",
            new Constraint(
                "Pattern",
                Map.of("regexp", "[A-Z]{3}-\\d+", "flags", "CASE_INSENSITIVE,MULTILINE"))),
        Arguments.of("email", new Constraint("Email", Map.of())),
        Arguments.of("positive", new Constraint("Positive", Map.of())),
        Arguments.of("positiveOrZero", new Constraint("PositiveOrZero", Map.of())),
        Arguments.of("negative", new Constraint("Negative", Map.of())),
        Arguments.of("negativeOrZero", new Constraint("NegativeOrZero", Map.of())),
        Arguments.of("past", new Constraint("Past", Map.of())),
        Arguments.of("future", new Constraint("Future", Map.of())));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("supportedConstraints")
  void readsSupportedConstraintsWithTheirParameters(String field, Constraint expected) {
    assertThat(constraintsByField.get(field)).containsExactly(expected);
  }

  @Test
  void leavesOutReportingAttributes() {
    assertThat(constraintsByField.get("reportingOnly"))
        .containsExactly(new Constraint("NotNull", Map.of()));
  }

  @Test
  void recordsUnlistedJakartaConstraintsBySimpleName() {
    assertThat(constraintsByField.get("unlisted"))
        .containsExactly(new Constraint("Digits", Map.of("integer", "5", "fraction", "2")));
  }

  @Test
  void recordsCustomConstraintsByQualifiedName() {
    assertThat(constraintsByField.get("custom")).containsExactly(Constraint.of("custom.SkuFormat"));
    assertThat(constraintsByField.get("customNotNull"))
        .containsExactly(Constraint.of("custom.NotNull"));
  }

  @Test
  void ignoresAnnotationsThatAreNotConstraints() {
    assertThat(constraintsByField.get("notConstraints")).isEmpty();
    assertThat(constraintsByField.get("unconstrained")).isEmpty();
  }

  @Test
  void expandsRepeatedConstraints() {
    assertThat(constraintsByField.get("repeated"))
        .containsExactly(
            new Constraint("Size", Map.of("min", "1")), new Constraint("Size", Map.of("max", "5")));
  }

  @Test
  void keepsDeclarationOrder() {
    assertThat(constraintsByField.get("ordered"))
        .extracting(Constraint::kind)
        .containsExactly("NotBlank", "Size", "Pattern");
  }

  @ParameterizedTest
  @MethodSource("requiredCases")
  void requiredOnlyForNotNullNotBlankAndNotEmpty(String field, boolean required) {
    assertThat(ConstraintReader.required(constraintsByField.get(field))).isEqualTo(required);
  }

  static Stream<Arguments> requiredCases() {
    return Stream.of(
        Arguments.of("notNull", true),
        Arguments.of("notBlank", true),
        Arguments.of("notEmpty", true),
        Arguments.of("ordered", true),
        Arguments.of("size", false),
        Arguments.of("email", false),
        Arguments.of("customNotNull", false),
        Arguments.of("unconstrained", false));
  }

  /** Compiles the sources and reads the constraints of every field of {@code sample.Sample}. */
  private static Map<String, List<Constraint>> compile(Map<String, String> sources) {
    Map<String, List<Constraint>> result = new LinkedHashMap<>();
    AbstractProcessor processor =
        new AbstractProcessor() {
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
            for (TypeElement type : ElementFilter.typesIn(round.getRootElements())) {
              if (type.getQualifiedName().contentEquals("sample.Sample")) {
                for (VariableElement field : ElementFilter.fieldsIn(type.getEnclosedElements())) {
                  result.put(field.getSimpleName().toString(), ConstraintReader.read(field));
                }
              }
            }
            return false;
          }
        };
    List<JavaFileObject> files =
        sources.entrySet().stream()
            .map(e ->
                (JavaFileObject)
                    new SimpleJavaFileObject(
                        URI.create(format("string:///%s.java", e.getKey().replace('.', '/'))),
                        JavaFileObject.Kind.SOURCE) {
                      @Override
                      public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                        return e.getValue();
                      }
                    })
            .toList();
    DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
    JavaCompiler.CompilationTask task =
        ToolProvider.getSystemJavaCompiler()
            .getTask(null, null, diagnostics, List.of("-proc:only"), null, files);
    task.setProcessors(List.of(processor));
    assertThat(task.call()).as("%s", diagnostics.getDiagnostics()).isTrue();
    return result;
  }
}
