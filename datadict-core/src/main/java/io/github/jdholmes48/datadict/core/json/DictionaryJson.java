package io.github.jdholmes48.datadict.core.json;

import io.github.jdholmes48.datadict.core.model.Classification;
import io.github.jdholmes48.datadict.core.model.Constraint;
import io.github.jdholmes48.datadict.core.model.Deprecation;
import io.github.jdholmes48.datadict.core.model.Dictionary;
import io.github.jdholmes48.datadict.core.model.EntityDescriptor;
import io.github.jdholmes48.datadict.core.model.FieldDescriptor;
import io.github.jdholmes48.datadict.core.model.IndexDescriptor;
import io.github.jdholmes48.datadict.core.model.LogicalType;
import io.github.jdholmes48.datadict.core.model.Relationship;
import io.github.jdholmes48.datadict.core.model.SourceLocation;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * Converts a {@link Dictionary} to and from the JSON stored in {@code
 * META-INF/datadict/data-dictionary.json}.
 *
 * <p>Called by the annotation processor to write the dictionary, and by later modules (the Spring
 * Boot starter, the Maven plugin and the MCP server) to read it back. Encode the text as UTF-8.
 *
 * <p>Output is deterministic: the same dictionary always produces byte-identical JSON. Keys appear
 * in a fixed order, entities are sorted by name, lists keep the model's order and {@code
 * dialectAttributes} and constraint parameters are sorted by key.
 */
public final class DictionaryJson {

  /** The format version written to, and required in, the {@code schemaVersion} field. */
  public static final int SCHEMA_VERSION = 1;

  private DictionaryJson() {}

  /**
   * Writes a dictionary as pretty-printed JSON ending in a newline.
   *
   * @param dictionary the dictionary to write
   * @return the JSON text
   */
  public static String write(Dictionary dictionary) {
    return JsonWriter.write(
        object(
            "schemaVersion",
            SCHEMA_VERSION,
            "entities",
            dictionary.entities().stream().map(DictionaryJson::entity).toList()));
  }

  /**
   * Reads a dictionary written by {@link #write}. Unknown keys are ignored.
   *
   * @param json the JSON text
   * @return the dictionary
   * @throws IllegalArgumentException if the text is not valid JSON, has a different {@code
   *     schemaVersion}, or does not describe a valid dictionary
   */
  public static Dictionary read(String json) {
    try {
      Map<String, Object> root = asObject(JsonParser.parse(json), "dictionary");
      Object version = root.get("schemaVersion");
      if (!(version instanceof BigDecimal v)
          || v.compareTo(BigDecimal.valueOf(SCHEMA_VERSION)) != 0) {
        throw new IllegalArgumentException(
            "Unsupported schemaVersion " + version + ", expected " + SCHEMA_VERSION);
      }
      return new Dictionary(list(root, "entities", DictionaryJson::readEntity));
    } catch (NullPointerException e) {
      // The model's constructors throw this, named after the component, for missing values.
      throw new IllegalArgumentException("Invalid dictionary JSON: missing " + e.getMessage(), e);
    } catch (IllegalArgumentException e) {
      throw new IllegalArgumentException("Invalid dictionary JSON: " + e.getMessage(), e);
    }
  }

  // Writing

  private static Map<String, Object> entity(EntityDescriptor e) {
    return object(
        "name", e.name(),
        "storageName", e.storageName(),
        "description", e.description(),
        "deprecation", e.deprecation().map(DictionaryJson::deprecation).orElse(null),
        "source", e.source().map(DictionaryJson::source).orElse(null),
        "fields", e.fields().stream().map(DictionaryJson::field).toList(),
        "indexes", e.indexes().stream().map(DictionaryJson::index).toList(),
        "relationships", e.relationships().stream().map(DictionaryJson::relationship).toList(),
        "dialectAttributes", new TreeMap<>(e.dialectAttributes()));
  }

  private static Map<String, Object> field(FieldDescriptor f) {
    return object(
        "path", f.path(),
        "storageName", f.storageName(),
        "logicalType", f.logicalType().name(),
        "nativeType", f.nativeType(),
        "required", f.required(),
        "classification", f.classification().name(),
        "description", f.description(),
        "constraints", f.constraints().stream().map(DictionaryJson::constraint).toList(),
        "deprecation", f.deprecation().map(DictionaryJson::deprecation).orElse(null),
        "source", f.source().map(DictionaryJson::source).orElse(null),
        "dialectAttributes", new TreeMap<>(f.dialectAttributes()));
  }

  private static Map<String, Object> index(IndexDescriptor i) {
    return object(
        "name", i.name(),
        "fieldPaths", i.fieldPaths(),
        "unique", i.unique(),
        "dialectAttributes", new TreeMap<>(i.dialectAttributes()));
  }

  private static Map<String, Object> relationship(Relationship r) {
    return object(
        "fieldPath", r.fieldPath(),
        "targetEntity", r.targetEntity(),
        "dialectAttributes", new TreeMap<>(r.dialectAttributes()));
  }

  private static Map<String, Object> constraint(Constraint c) {
    return object("kind", c.kind(), "parameters", new TreeMap<>(c.parameters()));
  }

  private static Map<String, Object> deprecation(Deprecation d) {
    return object("reason", d.reason(), "since", d.since());
  }

  private static Map<String, Object> source(SourceLocation s) {
    return object("typeName", s.typeName(), "memberName", s.memberName());
  }

  /** An object whose keys keep the order given. */
  private static Map<String, Object> object(Object... keysAndValues) {
    Map<String, Object> map = new LinkedHashMap<>();
    for (int i = 0; i < keysAndValues.length; i += 2) {
      map.put((String) keysAndValues[i], keysAndValues[i + 1]);
    }
    return map;
  }

  // Reading. Missing keys become null, which the model's constructors default or reject.

  private static EntityDescriptor readEntity(Map<String, Object> e) {
    return new EntityDescriptor(
        string(e, "name"),
        string(e, "storageName"),
        string(e, "description"),
        list(e, "fields", DictionaryJson::readField),
        list(e, "indexes", DictionaryJson::readIndex),
        list(e, "relationships", DictionaryJson::readRelationship),
        optional(e, "deprecation", DictionaryJson::readDeprecation),
        optional(e, "source", DictionaryJson::readSource),
        stringMap(e, "dialectAttributes"));
  }

  private static FieldDescriptor readField(Map<String, Object> f) {
    return new FieldDescriptor(
        string(f, "path"),
        string(f, "storageName"),
        enumValue(f, "logicalType", LogicalType.class),
        string(f, "nativeType"),
        bool(f, "required"),
        enumValue(f, "classification", Classification.class),
        string(f, "description"),
        list(f, "constraints", DictionaryJson::readConstraint),
        optional(f, "deprecation", DictionaryJson::readDeprecation),
        optional(f, "source", DictionaryJson::readSource),
        stringMap(f, "dialectAttributes"));
  }

  private static IndexDescriptor readIndex(Map<String, Object> i) {
    return new IndexDescriptor(
        string(i, "name"),
        strings(i, "fieldPaths"),
        bool(i, "unique"),
        stringMap(i, "dialectAttributes"));
  }

  private static Relationship readRelationship(Map<String, Object> r) {
    return new Relationship(
        string(r, "fieldPath"), string(r, "targetEntity"), stringMap(r, "dialectAttributes"));
  }

  private static Constraint readConstraint(Map<String, Object> c) {
    return new Constraint(string(c, "kind"), stringMap(c, "parameters"));
  }

  private static Deprecation readDeprecation(Map<String, Object> d) {
    return new Deprecation(string(d, "reason"), string(d, "since"));
  }

  private static SourceLocation readSource(Map<String, Object> s) {
    return new SourceLocation(string(s, "typeName"), string(s, "memberName"));
  }

  private static String string(Map<String, Object> map, String key) {
    Object value = map.get(key);
    return value == null ? null : asString(value, key);
  }

  private static String asString(Object value, String name) {
    if (value instanceof String s) {
      return s;
    }
    throw new IllegalArgumentException(name + " must be a string");
  }

  private static boolean bool(Map<String, Object> map, String key) {
    return switch (map.get(key)) {
      case null -> false;
      case Boolean b -> b;
      default -> throw new IllegalArgumentException(key + " must be true or false");
    };
  }

  private static <E extends Enum<E>> E enumValue(
      Map<String, Object> map, String key, Class<E> type) {
    String name = string(map, key);
    return name == null ? null : Enum.valueOf(type, name);
  }

  private static <T> Optional<T> optional(
      Map<String, Object> map, String key, Function<Map<String, Object>, T> reader) {
    Object value = map.get(key);
    return value == null ? Optional.empty() : Optional.of(reader.apply(asObject(value, key)));
  }

  private static <T> List<T> list(
      Map<String, Object> map, String key, Function<Map<String, Object>, T> reader) {
    List<?> items = array(map, key);
    return items == null
        ? null
        : items.stream().map(item -> reader.apply(asObject(item, key + " item"))).toList();
  }

  private static List<String> strings(Map<String, Object> map, String key) {
    List<?> items = array(map, key);
    return items == null
        ? null
        : items.stream().map(item -> asString(item, key + " item")).toList();
  }

  private static List<?> array(Map<String, Object> map, String key) {
    return switch (map.get(key)) {
      case null -> null;
      case List<?> items -> items;
      default -> throw new IllegalArgumentException(key + " must be an array");
    };
  }

  private static Map<String, String> stringMap(Map<String, Object> map, String key) {
    Object raw = map.get(key);
    if (raw == null) {
      return null;
    }
    Map<String, Object> value = asObject(raw, key);
    Map<String, String> result = new LinkedHashMap<>();
    value.forEach((k, v) -> result.put(k, asString(v, key + "." + k)));
    return result;
  }

  @SuppressWarnings("unchecked") // JsonParser only builds Map<String, Object> for objects.
  private static Map<String, Object> asObject(Object value, String name) {
    if (value instanceof Map<?, ?> map) {
      return (Map<String, Object>) map;
    }
    throw new IllegalArgumentException(name + " must be an object");
  }
}
