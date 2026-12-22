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

  private record Compilation(List<String> errors, List<String> warnings, Path output) {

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
        output);
  }

  private static List<String> messages(
      DiagnosticCollector<JavaFileObject> diagnostics, Diagnostic.Kind kind) {
    return diagnostics.getDiagnostics().stream()
        .filter(d -> d.getKind() == kind)
        .map(d -> d.getMessage(Locale.ROOT))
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
