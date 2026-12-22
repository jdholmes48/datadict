package io.github.jdholmes48.datadict.dialect.mongo;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses a {@code CompoundIndex} key document such as {@code {'lastName': 1, 'age': -1}}. Keys may
 * be quoted with either quote or bare; values are numbers or quoted index types such as {@code
 * 'text'}.
 */
final class IndexDefinition {

  private static final Pattern ENTRY =
      Pattern.compile(
          "\\G\\s*(?:'([^']+)'|\"([^\"]+)\"|([\\w.$]+))\\s*:\\s*(-?\\d+|'([^']*)'|\"([^\"]*)\")\\s*(,?)");

  private IndexDefinition() {}

  /**
   * The keys in index order, each with its direction or type, or empty if the text is not a literal
   * key document (for example a SpEL expression).
   */
  static Optional<Map<String, String>> parse(String definition) {
    String text = definition.strip();
    if (text.length() < 2 || text.charAt(0) != '{' || text.charAt(text.length() - 1) != '}') {
      return Optional.empty();
    }
    String inner = text.substring(1, text.length() - 1);
    Map<String, String> keys = new LinkedHashMap<>();
    Matcher m = ENTRY.matcher(inner);
    boolean expectMore = true;
    int end = 0;
    while (expectMore && m.find()) {
      String key = first(m.group(1), m.group(2), m.group(3));
      String value = first(m.group(5), m.group(6), m.group(4));
      if (keys.put(key, value) != null) {
        return Optional.empty();
      }
      expectMore = !m.group(7).isEmpty();
      end = m.end();
    }
    boolean complete = !keys.isEmpty() && !expectMore && inner.substring(end).isBlank();
    return complete ? Optional.of(keys) : Optional.empty();
  }

  /** MongoDB's default index name, such as {@code lastName_1_age_-1}. */
  static String defaultName(Map<String, String> keys) {
    StringBuilder name = new StringBuilder();
    keys.forEach((key, value) -> {
      if (!name.isEmpty()) {
        name.append('_');
      }
      name.append(key).append('_').append(value);
    });
    return name.toString();
  }

  private static String first(String... groups) {
    for (String group : groups) {
      if (group != null) {
        return group;
      }
    }
    throw new IllegalStateException("No group matched");
  }
}
