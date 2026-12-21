package io.github.jdholmes48.datadict.core.json;

import static java.lang.String.format;

import java.util.List;
import java.util.Map;

/**
 * Writes a tree of maps, lists, strings, booleans, integers and nulls as pretty-printed JSON. Keys
 * are written in the map's iteration order, so callers pass ordered maps.
 */
final class JsonWriter {

  private JsonWriter() {}

  static String write(Object value) {
    StringBuilder out = new StringBuilder();
    write(value, out, "");
    return out.append('\n').toString();
  }

  private static void write(Object value, StringBuilder out, String indent) {
    switch (value) {
      case null -> out.append("null");
      case String s -> string(s, out);
      case Boolean b -> out.append(b);
      case Integer i -> out.append(i);
      case Map<?, ?> map -> object(map, out, indent);
      case List<?> list -> array(list, out, indent);
      default ->
          throw new IllegalArgumentException(
              format("Unsupported JSON value: %s", value.getClass()));
    }
  }

  private static void object(Map<?, ?> map, StringBuilder out, String indent) {
    if (map.isEmpty()) {
      out.append("{}");
      return;
    }
    String inner = indent + "  ";
    out.append("{\n");
    String separator = "";
    for (Map.Entry<?, ?> entry : map.entrySet()) {
      out.append(separator).append(inner);
      string((String) entry.getKey(), out);
      out.append(": ");
      write(entry.getValue(), out, inner);
      separator = ",\n";
    }
    out.append('\n').append(indent).append('}');
  }

  private static void array(List<?> list, StringBuilder out, String indent) {
    if (list.isEmpty()) {
      out.append("[]");
      return;
    }
    String inner = indent + "  ";
    out.append("[\n");
    String separator = "";
    for (Object item : list) {
      out.append(separator).append(inner);
      write(item, out, inner);
      separator = ",\n";
    }
    out.append('\n').append(indent).append(']');
  }

  private static void string(String s, StringBuilder out) {
    out.append('"');
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      switch (c) {
        case '"' -> out.append("\\\"");
        case '\\' -> out.append("\\\\");
        case '\n' -> out.append("\\n");
        case '\r' -> out.append("\\r");
        case '\t' -> out.append("\\t");
        case '\b' -> out.append("\\b");
        case '\f' -> out.append("\\f");
        default -> {
          if (c < 0x20) {
            out.append("\\u%04x".formatted((int) c));
          } else {
            out.append(c);
          }
        }
      }
    }
    out.append('"');
  }
}
