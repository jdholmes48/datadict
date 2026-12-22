package io.github.jdholmes48.datadict.dialect.mongo;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class IndexDefinitionTest {

  @Test
  void readsKeysInOrderWithAnyQuoting() {
    assertThat(IndexDefinition.parse(" { 'lastName': 1, \"address.city\" : -1, age:1 } "))
        .hasValueSatisfying(keys ->
            assertThat(keys)
                .containsExactly(
                    Map.entry("lastName", "1"),
                    Map.entry("address.city", "-1"),
                    Map.entry("age", "1")));
  }

  @Test
  void readsIndexTypesAndNamesThemLikeMongoDb() {
    Map<String, String> keys = IndexDefinition.parse("{'title': 'text', 'sku': 1}").orElseThrow();

    assertThat(keys).containsExactly(Map.entry("title", "text"), Map.entry("sku", "1"));
    assertThat(IndexDefinition.defaultName(keys)).isEqualTo("title_text_sku_1");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "",
        "{}",
        "#{@definition}",
        "{'a': 1,}",
        "{'a' 1}",
        "{'a': 1 'b': 1}",
        "{'a': 1, 'a': -1}",
        "{'a': 1} extra",
        "{'a': x}"
      })
  void rejectsAnythingButALiteralKeyDocument(String definition) {
    assertThat(IndexDefinition.parse(definition)).isEmpty();
  }
}
