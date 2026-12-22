package io.github.jdholmes48.datadict.processor;

import static java.lang.String.format;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import io.github.jdholmes48.datadict.core.json.DictionaryJson;
import io.github.jdholmes48.datadict.core.model.Classification;
import io.github.jdholmes48.datadict.core.model.Dictionary;
import io.github.jdholmes48.datadict.core.model.FieldDescriptor;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.StandardLocation;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DataDictProcessorTest {

  @TempDir Path output;

  @Test
  void writesTheExpectedDictionary() throws Exception {
    Compilation compilation =
        compile(
            List.of("-Adatadict.service=shop", "-Adatadict.version=1.4.0"),
            goldenSources(),
            Map.of());

    assertThat(compilation.errors()).isEmpty();
    assertThat(compilation.warnings()).isEmpty();
    // Kept for review: copy it over the golden file when a change to the output is intended.
    Files.writeString(Path.of("target", "data-dictionary.actual.json"), compilation.dictionary());
    assertThat(compilation.dictionary()).isEqualTo(resource("golden/data-dictionary.json"));
  }

  @Test
  void warnsWhenTheServiceIsNotSet() throws Exception {
    Compilation compilation = compile(List.of(), goldenSources(), Map.of());

    assertThat(compilation.warnings())
        .containsExactly(
            "datadict: no service name set; pass" + " -Adatadict.service=<name> to the compiler");
    assertThat(compilation.dictionary()).contains("\"service\": \"\"");
  }

  @Test
  void writesNothingWithoutEntities() {
    Compilation compilation =
        compile(List.of(), List.of(), Map.of("shop.Plain", "package shop; class Plain {}"));

    assertThat(compilation.errors()).isEmpty();
    assertThat(compilation.warnings()).isEmpty();
    assertThat(output.resolve(DataDictProcessor.RESOURCE)).doesNotExist();
  }

  @Test
  void reportsDuplicateEntityNames() {
    Compilation compilation =
        compile(
            List.of("-Adatadict.service=shop"),
            List.of(),
            Map.of(
                "a.Order",
                "package a; @org.springframework.data.mongodb.core.mapping.Document class Order {}",
                "b.Order",
                "package b; @org.springframework.data.mongodb.core.mapping.Document class Order {}"));

    assertThat(compilation.errors())
        .singleElement()
        .asString()
        .contains("is also named Order; entity names must be unique");
    assertThat(output.resolve(DataDictProcessor.RESOURCE)).doesNotExist();
  }

  @Test
  void reportsDialectFailuresWithoutAStackTrace() {
    Compilation compilation =
        compile(
            List.of("-Adatadict.service=shop"),
            List.of(),
            Map.of("shop.Broken", "package shop; class Broken {}"));

    assertThat(compilation.errors())
        .singleElement()
        .asString()
        .contains("the broken dialect failed on this type")
        .contains("bug in the dialect")
        .doesNotContain("\tat ");
  }

  @Test
  void reportsDialectFailuresInSupportsWithoutAStackTrace() {
    Compilation compilation =
        compile(
            List.of("-Adatadict.service=shop"),
            List.of(),
            Map.of("shop.Fragile", "package shop; class Fragile {}"));

    assertThat(compilation.errors())
        .singleElement()
        .asString()
        .contains("the broken dialect failed on this type")
        .contains("bug in supports")
        .doesNotContain("\tat ");
  }

  private static final String CARD_TEST_NUMBER = "4111 1111 1111 1111";

  private static Map<String, String> customerWithExample(String example) {
    return Map.of(
        "shop.Customer",
        format(
            """
            package shop;
            import io.github.jdholmes48.datadict.annotations.DataField;
            @org.springframework.data.mongodb.core.mapping.Document
            class Customer {
              String id;
              @DataField(example = "%s") String card;
              Address home;
              Address work;
            }
            """,
            example),
        "shop.Address",
        """
        package shop;
        import io.github.jdholmes48.datadict.annotations.DataField;
        class Address {
          @DataField(example = "someone@shop-sample.io") String email;
        }
        """);
  }

  @Test
  void failsOnRealLookingExamplesWithoutPrintingThem() {
    Compilation compilation =
        compile(
            List.of("-Adatadict.service=shop"), List.of(), customerWithExample(CARD_TEST_NUMBER));

    assertThat(compilation.errors())
        .containsExactlyInAnyOrder(
            "datadict: the example looks like a card number, because it passes the Luhn check;"
                + " change a digit so the check fails, or use the same digit throughout, or pass"
                + " -Adatadict.lint.examples=warn to report this as a warning",
            "datadict: the example looks like a real email address; use an address at"
                + " example.com, example.org or example.net, or at a .test domain, or pass"
                + " -Adatadict.lint.examples=warn to report this as a warning");
    assertThat(compilation.errors())
        .noneMatch(m -> m.contains(CARD_TEST_NUMBER) || m.contains("shop-sample"));
    assertThat(output.resolve(DataDictProcessor.RESOURCE)).doesNotExist();
  }

  @Test
  void attachesExampleErrorsToTheField() {
    Compilation compilation =
        compile(
            List.of("-Adatadict.service=shop"), List.of(), customerWithExample(CARD_TEST_NUMBER));

    assertThat(compilation.errorSources()).contains("card", "email");
  }

  @Test
  void downgradesExampleErrorsToWarnings() {
    Compilation compilation =
        compile(
            List.of("-Adatadict.service=shop", "-Adatadict.lint.examples=warn"),
            List.of(),
            customerWithExample(CARD_TEST_NUMBER));

    assertThat(compilation.errors()).isEmpty();
    assertThat(compilation.warnings())
        .hasSize(2)
        .allMatch(m -> m.startsWith("datadict: the example looks like"))
        .noneMatch(m -> m.contains("-Adatadict.lint.examples=warn"));
    assertThat(output.resolve(DataDictProcessor.RESOURCE)).exists();
  }

  @Test
  void warnsAboutAnUnknownLintLevel() {
    Compilation compilation =
        compile(
            List.of("-Adatadict.service=shop", "-Adatadict.lint.examples=off"),
            List.of(),
            customerWithExample("0000 0000 0000 0000"));

    assertThat(compilation.warnings())
        .contains(
            "datadict: -Adatadict.lint.examples=off is not error or warn, so examples are"
                + " checked as errors");
    assertThat(compilation.errors()).singleElement().asString().contains("email address");
  }

  @Test
  void reportsTypesThatSeveralDialectsSupport() {
    Compilation compilation =
        compile(
            List.of("-Adatadict.service=shop"),
            List.of(),
            Map.of(
                "shop.Broken",
                "package shop; @org.springframework.data.mongodb.core.mapping.Document"
                    + " class Broken {}"));

    assertThat(compilation.errors())
        .singleElement()
        .asString()
        .contains("the broken, mongo dialects all support this type");
  }

  @Test
  void passesClassificationAndVisibilityDownToNestedFields() throws Exception {
    compile(
        List.of("-Adatadict.service=shop"),
        List.of(),
        Map.of(
            "shop.Payment",
            """
            package shop;
            import io.github.jdholmes48.datadict.annotations.DataField;
            @org.springframework.data.mongodb.core.mapping.Document
            class Payment {
              String id;
              @DataField(sensitive = true, internal = true) Card card;
            }
            """,
            "shop.Card",
            """
            package shop;
            import io.github.jdholmes48.datadict.annotations.DataField;
            class Card {
              @DataField(pii = true) String holder;
              String brand;
            }
            """));

    Dictionary dictionary =
        DictionaryJson.read(
            Files.readString(output.resolve(DataDictProcessor.RESOURCE), StandardCharsets.UTF_8));
    assertThat(dictionary.entities().getFirst().fields())
        .extracting(
            FieldDescriptor::path, FieldDescriptor::classification, FieldDescriptor::internal)
        .containsExactly(
            tuple("id", Classification.NONE, false),
            tuple("card", Classification.SENSITIVE, true),
            tuple("card.holder", Classification.PII, true),
            tuple("card.brand", Classification.SENSITIVE, true));
  }

  @Test
  void reportsDialectMessagesOnTheElement() {
    Compilation compilation =
        compile(
            List.of("-Adatadict.service=shop"),
            List.of(),
            Map.of(
                "shop.Loop",
                "package shop; @org.springframework.data.mongodb.core.mapping.Document"
                    + " class Loop { Node root; }",
                "shop.Node",
                "package shop; class Node { Node next; }"));

    assertThat(compilation.warnings())
        .singleElement()
        .asString()
        .startsWith("datadict: embeds Node inside itself");
  }

  private record Compilation(
      List<String> errors, List<String> warnings, List<String> errorSources, Path output) {

    String dictionary() {
      try {
        return Files.readString(output.resolve(DataDictProcessor.RESOURCE), StandardCharsets.UTF_8);
      } catch (IOException e) {
        throw new UncheckedIOException(e);
      }
    }
  }

  private Compilation compile(
      List<String> options, List<Path> sourceFiles, Map<String, String> inlineSources) {
    JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
    DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
    try (StandardJavaFileManager files =
        compiler.getStandardFileManager(diagnostics, Locale.ROOT, StandardCharsets.UTF_8)) {
      files.setLocationFromPaths(StandardLocation.CLASS_OUTPUT, List.of(output));
      List<JavaFileObject> sources = new ArrayList<>();
      files.getJavaFileObjectsFromPaths(sourceFiles).forEach(sources::add);
      inlineSources.forEach((name, text) -> sources.add(inline(name, text)));

      List<String> arguments = new ArrayList<>(options);
      arguments.addAll(List.of("-proc:only", "-classpath", System.getProperty("java.class.path")));
      JavaCompiler.CompilationTask task =
          compiler.getTask(null, files, diagnostics, arguments, null, sources);
      task.setProcessors(List.of(new DataDictProcessor()));
      task.call();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return new Compilation(
        messages(diagnostics, Diagnostic.Kind.ERROR),
        messages(diagnostics, Diagnostic.Kind.WARNING),
        sources(diagnostics, Diagnostic.Kind.ERROR),
        output);
  }

  private static List<String> messages(
      DiagnosticCollector<JavaFileObject> diagnostics, Diagnostic.Kind kind) {
    return diagnostics.getDiagnostics().stream()
        .filter(d -> d.getKind() == kind)
        .map(d -> d.getMessage(Locale.ROOT))
        .toList();
  }

  /** The source text each diagnostic points at, from its position to the end of that word. */
  private static List<String> sources(
      DiagnosticCollector<JavaFileObject> diagnostics, Diagnostic.Kind kind) {
    return diagnostics.getDiagnostics().stream()
        .filter(d -> d.getKind() == kind && d.getSource() != null && d.getPosition() >= 0)
        .map(d -> {
          try {
            String text = d.getSource().getCharContent(true).toString();
            int start = (int) d.getPosition();
            int end = start;
            while (end < text.length() && Character.isJavaIdentifierPart(text.charAt(end))) {
              end++;
            }
            return text.substring(start, end);
          } catch (IOException e) {
            throw new UncheckedIOException(e);
          }
        })
        .toList();
  }

  private static JavaFileObject inline(String qualifiedName, String text) {
    URI uri = URI.create(format("string:///%s.java", qualifiedName.replace('.', '/')));
    return new SimpleJavaFileObject(uri, JavaFileObject.Kind.SOURCE) {
      @Override
      public CharSequence getCharContent(boolean ignoreEncodingErrors) {
        return text;
      }
    };
  }

  private static List<Path> goldenSources() throws IOException, URISyntaxException {
    Path directory = Path.of(DataDictProcessorTest.class.getResource("/golden/shop").toURI());
    try (Stream<Path> paths = Files.list(directory)) {
      return paths.sorted().toList();
    }
  }

  private static String resource(String name) throws IOException {
    try (InputStream in = DataDictProcessorTest.class.getResourceAsStream("/" + name)) {
      assertThat(in).as(name).isNotNull();
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
  }
}
