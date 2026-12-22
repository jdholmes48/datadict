package io.github.jdholmes48.datadict.core.json;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.jdholmes48.datadict.core.model.Dictionary;
import io.github.jdholmes48.datadict.core.model.EntityDescriptor;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DictionaryJsonTest {

  private static String golden() throws IOException {
    try (InputStream in =
        DictionaryJsonTest.class.getResourceAsStream("/json/sample-dictionary.json")) {
      assert in != null;
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  private static Dictionary withDescription(String description) {
    return new Dictionary(
        "",
        "",
        List.of(
            new EntityDescriptor(
                "Order",
                "orders",
                description,
                null,
                null,
                null,
                null,
                Optional.empty(),
                Optional.empty(),
                null)));
  }

  private static String json(String singleQuoted) {
    return singleQuoted.replace('\'', '"');
  }

  @Test
  void writesTheGoldenFile() throws IOException {
    assertThat(DictionaryJson.write(SampleDictionary.create())).isEqualTo(golden());
  }

  @Test
  void readsTheGoldenFile() throws IOException {
    assertThat(DictionaryJson.read(golden())).isEqualTo(SampleDictionary.create());
  }

  @Test
  void roundTrips() {
    Dictionary dictionary = SampleDictionary.create();

    assertThat(DictionaryJson.read(DictionaryJson.write(dictionary))).isEqualTo(dictionary);
  }

  @Test
  void outputDoesNotDependOnEntityOrMapOrder() {
    Map<String, String> ab = new LinkedHashMap<>();
    ab.put("a", "1");
    ab.put("b", "2");
    Map<String, String> ba = new LinkedHashMap<>();
    ba.put("b", "2");
    ba.put("a", "1");

    String first =
        DictionaryJson.write(
            new Dictionary(
                "",
                "",
                List.of(SampleDictionary.order(), SampleDictionary.customer(), product(ab))));
    String second =
        DictionaryJson.write(
            new Dictionary(
                "",
                "",
                List.of(product(ba), SampleDictionary.customer(), SampleDictionary.order())));

    assertThat(first).isEqualTo(second);
  }

  private static EntityDescriptor product(Map<String, String> dialectAttributes) {
    return new EntityDescriptor(
        "Product",
        "products",
        "",
        "",
        List.of(),
        List.of(),
        List.of(),
        Optional.empty(),
        Optional.empty(),
        dialectAttributes);
  }

  @Test
  void escapesControlCharactersAndKeepsUnicode() {
    String description = "a\u0001b\u001fc\bd\fe\rf\ng\"h\\i/j é 😀";

    String json = DictionaryJson.write(withDescription(description));

    assertThat(json).contains("a\\u0001b\\u001fc\\bd\\fe\\rf\\ng\\\"h\\\\i/j é 😀");
    assertThat(DictionaryJson.read(json)).isEqualTo(withDescription(description));
  }

  @Test
  void readsEscapesWriteDoesNotProduce() {
    String json =
        """
        {"schemaVersion": 1, "entities": [
          {"name": "Order", "storageName": "orders", "description": "\\u00e9\\/\\tx"}]}
        """;

    assertThat(DictionaryJson.read(json)).isEqualTo(withDescription("é/\tx"));
  }

  @Test
  void defaultsMissingOptionalKeysAndIgnoresUnknownOnes() {
    String json =
        """
        {"schemaVersion": 1, "future": [1.5e3, -2, true, null], "entities": [
          {"name": "Order", "storageName": "orders", "fields": [
            {"path": "id", "storageName": "_id", "logicalType": "ID"}]}]}
        """;

    EntityDescriptor order = DictionaryJson.read(json).entities().getFirst();

    assertThat(order.description()).isEmpty();
    assertThat(order.fields().getFirst().required()).isFalse();
    assertThat(order.fields().getFirst().deprecation()).isEmpty();
    assertThat(order.indexes()).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"{'entities': []}", "{'schemaVersion': 2}", "{'schemaVersion': '1'}"})
  void rejectsOtherSchemaVersions(String input) {
    assertThatThrownBy(() -> DictionaryJson.read(json(input)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Unsupported schemaVersion");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "",
        "{",
        "[]",
        "{} x",
        "{'schemaVersion': 1, 'schemaVersion': 1}",
        "{'schemaVersion': 1,}",
        "{schemaVersion: 1}",
        "{'schemaVersion' 1}",
        "{'schemaVersion': 01}",
        "{'schemaVersion': tru}",
        "{'schemaVersion': 1, 'entities': [1]}",
        "{'schemaVersion': 1, 'entities': {}}",
        "{'schemaVersion': 1, 'entities': [{'storageName': 'o'}]}",
        "{'schemaVersion': 1, 'entities': [{'name': 5, 'storageName': 'o'}]}",
        "{'schemaVersion': 1, 'entities': [{'name': 'O', 'storageName': 'o',"
            + " 'dialectAttributes': {'a': 1}}]}",
        "{'schemaVersion': 1, 'entities': [{'name': 'O', 'storageName': 'o', 'source': 'x'}]}",
        "{'schemaVersion': 1, 'entities': [{'name': 'O', 'storageName': 'o',"
            + " 'fields': [{'path': 'a', 'storageName': 'a', 'logicalType': 'BLOB'}]}]}",
        "{'schemaVersion': 1, 'entities': [{'name': 'O', 'storageName': 'o',"
            + " 'fields': [{'path': 'a', 'storageName': 'a', 'logicalType': 'ID',"
            + " 'required': 'yes'}]}]}",
        "{'schemaVersion': 1, 'entities': [{'name': 'O', 'storageName': 'o',"
            + " 'indexes': [{'name': 'i', 'fieldPaths': [null]}]}]}",
        "{'schemaVersion': 1, 'entities': [{'name': 'O', 'storageName': 'o',"
            + " 'indexes': [{'name': 'i', 'fieldPaths': 'a'}]}]}",
        "{'a': 'unterminated",
        "{'a': 'bad \\x escape'}",
        "{'a': 'bad \\u12g4 escape'}",
        "{'a': 'raw \n newline'}",
        "{'a': 'ends in backslash\\",
      })
  void rejectsInvalidInput(String input) {
    assertThatThrownBy(() -> DictionaryJson.read(json(input)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageStartingWith("Invalid dictionary JSON: ");
  }

  @Test
  void rejectsDeepNesting() {
    String json = "[".repeat(JsonParser.MAX_DEPTH + 2) + "]".repeat(JsonParser.MAX_DEPTH + 2);

    assertThatThrownBy(() -> DictionaryJson.read(json))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Nesting deeper than");
  }
}
