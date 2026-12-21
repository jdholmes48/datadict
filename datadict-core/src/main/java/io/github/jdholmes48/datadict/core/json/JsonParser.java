package io.github.jdholmes48.datadict.core.json;

import static java.lang.String.format;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses JSON text into maps, lists, strings, booleans, {@link BigDecimal} numbers and nulls.
 * Strict: rejects trailing content, duplicate keys and nesting deeper than {@value #MAX_DEPTH}.
 */
final class JsonParser {

  static final int MAX_DEPTH = 64;

  private static final Pattern NUMBER =
      Pattern.compile("-?(0|[1-9][0-9]*)(\\.[0-9]+)?([eE][+-]?[0-9]+)?");

  private final String text;
  private int pos;

  private JsonParser(String text) {
    this.text = text;
  }

  /**
   * Parses one JSON value.
   *
   * @throws IllegalArgumentException if the text is not valid JSON
   */
  static Object parse(String text) {
    JsonParser parser = new JsonParser(text);
    Object value = parser.value(0);
    parser.skipWhitespace();
    if (parser.pos != text.length()) {
      throw parser.error("Unexpected content after JSON value");
    }
    return value;
  }

  private Object value(int depth) {
    if (depth > MAX_DEPTH) {
      throw error(format("Nesting deeper than %d", MAX_DEPTH));
    }
    skipWhitespace();
    if (pos >= text.length()) {
      throw error("Unexpected end of input");
    }
    return switch (text.charAt(pos)) {
      case '{' -> object(depth);
      case '[' -> array(depth);
      case '"' -> string();
      case 't' -> literal("true", true);
      case 'f' -> literal("false", false);
      case 'n' -> literal("null", null);
      default -> number();
    };
  }

  private Map<String, Object> object(int depth) {
    pos++;
    Map<String, Object> map = new LinkedHashMap<>();
    skipWhitespace();
    if (consume('}')) {
      return map;
    }
    do {
      skipWhitespace();
      if (pos >= text.length() || text.charAt(pos) != '"') {
        throw error("Expected a string key");
      }
      String key = string();
      if (map.containsKey(key)) {
        throw error(format("Duplicate key \"%s\"", key));
      }
      skipWhitespace();
      expect(':');
      map.put(key, value(depth + 1));
      skipWhitespace();
    } while (consume(','));
    expect('}');
    return map;
  }

  private List<Object> array(int depth) {
    pos++;
    List<Object> list = new ArrayList<>();
    skipWhitespace();
    if (consume(']')) {
      return list;
    }
    do {
      list.add(value(depth + 1));
      skipWhitespace();
    } while (consume(','));
    expect(']');
    return list;
  }

  private String string() {
    pos++;
    StringBuilder out = new StringBuilder();
    while (true) {
      if (pos >= text.length()) {
        throw error("Unterminated string");
      }
      char c = text.charAt(pos++);
      if (c == '"') {
        return out.toString();
      }
      if (c < 0x20) {
        throw error("Unescaped control character in string");
      }
      if (c != '\\') {
        out.append(c);
        continue;
      }
      if (pos >= text.length()) {
        throw error("Unterminated string");
      }
      char escape = text.charAt(pos++);
      switch (escape) {
        case '"', '\\', '/' -> out.append(escape);
        case 'b' -> out.append('\b');
        case 'f' -> out.append('\f');
        case 'n' -> out.append('\n');
        case 'r' -> out.append('\r');
        case 't' -> out.append('\t');
        case 'u' -> out.append(unicodeEscape());
        default -> throw error(format("Invalid escape \\%s", escape));
      }
    }
  }

  private char unicodeEscape() {
    int code = 0;
    for (int i = 0; i < 4; i++) {
      int digit = pos < text.length() ? Character.digit(text.charAt(pos++), 16) : -1;
      if (digit < 0) {
        throw error("Invalid \\u escape");
      }
      code = code * 16 + digit;
    }
    return (char) code;
  }

  private Object literal(String word, Object value) {
    if (!text.startsWith(word, pos)) {
      throw error("Unexpected character");
    }
    pos += word.length();
    return value;
  }

  private BigDecimal number() {
    Matcher matcher = NUMBER.matcher(text).region(pos, text.length());
    if (!matcher.lookingAt()) {
      throw error("Unexpected character");
    }
    pos = matcher.end();
    return new BigDecimal(matcher.group());
  }

  private void skipWhitespace() {
    while (pos < text.length() && " \t\n\r".indexOf(text.charAt(pos)) >= 0) {
      pos++;
    }
  }

  private boolean consume(char c) {
    if (pos < text.length() && text.charAt(pos) == c) {
      pos++;
      return true;
    }
    return false;
  }

  private void expect(char c) {
    if (!consume(c)) {
      throw error(format("Expected '%s'", c));
    }
  }

  private IllegalArgumentException error(String message) {
    return new IllegalArgumentException(format("%s at position %d", message, pos));
  }
}
