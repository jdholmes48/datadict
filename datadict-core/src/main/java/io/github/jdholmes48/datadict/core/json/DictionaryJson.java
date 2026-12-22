package io.github.jdholmes48.datadict.core.json;

import static java.lang.String.format;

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
            "service",
            dictionary.service(),
            "version",
            dictionary.version(),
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
            format("Unsupported schemaVersion %s, expected %d", version, SCHEMA_VERSION));
      }
      return new Dictionary(
          string(root, "service"),
          string(root, "version"),
          list(root, "entities", DictionaryJson::readEntity));
    } catch (NullPointerException e) {
      // The model's constructors throw this, named after the component, for missing values.
      throw new IllegalArgumentException(
          format("Invalid dictionary JSON: missing %s", e.getMessage()), e);
    } catch (IllegalArgumentException e) {
      throw new IllegalArgumentException(format("Invalid dictionary JSON: %s", e.getMessage()), e);
    }
  }

  // Writing

  private static Map<String, Object> entity(EntityDescriptor entity) {
    return object(
        "name", entity.name(),
        "storageName", entity.storageName(),
        "description", entity.description(),
        "owner", entity.owner(),
        "deprecation", orNull(entity.deprecation(), DictionaryJson::deprecation),
        "source", entity.source().map(DictionaryJson::source).orElse(null),
        "fields", entity.fields().stream().map(DictionaryJson::field).toList(),
        "indexes", entity.indexes().stream().map(DictionaryJson::index).toList(),
        "relationships", entity.relationships().stream().map(DictionaryJson::relationship).toList(),
        "dialectAttributes", sortedByKey(entity.dialectAttributes()));
  }

  private static Map<String, Object> field(FieldDescriptor field) {
    return object(
        "path", field.path(),
        "storageName", field.storageName(),
        "logicalType", field.logicalType().name(),
        "nativeType", field.nativeType(),
        "required", field.required(),
        "classification", field.classification().name(),
        "description", field.description(),
        "owner", field.owner(),
        "example", field.example(),
        "internal", field.internal(),
        "since", field.since(),
        "constraints", field.constraints().stream().map(DictionaryJson::constraint).toList(),
        "deprecation", orNull(field.deprecation(), DictionaryJson::deprecation),
        "source", field.source().map(DictionaryJson::source).orElse(null),
        "dialectAttributes", sortedByKey(field.dialectAttributes()));
  }

  private static Map<String, Object> index(IndexDescriptor index) {
    return object(
        "name", index.name(),
        "fieldPaths", index.fieldPaths(),
        "unique", index.unique(),
        "dialectAttributes", sortedByKey(index.dialectAttributes()));
  }

  private static Map<String, Object> relationship(Relationship relationship) {
    return object(
        "fieldPath", relationship.fieldPath(),
        "targetEntity", relationship.targetEntity(),
        "dialectAttributes", sortedByKey(relationship.dialectAttributes()));
  }

  private static Map<String, Object> constraint(Constraint constraint) {
    return object("kind", constraint.kind(), "parameters", sortedByKey(constraint.parameters()));
  }

  private static Map<String, Object> deprecation(Deprecation deprecation) {
    return object("reason", deprecation.reason(), "since", deprecation.since());
  }

  private static Map<String, Object> source(SourceLocation source) {
    return object("typeName", source.typeName(), "memberName", source.memberName());
  }

  /** An object whose keys keep the order given. */
  private static Map<String, Object> object(Object... keysAndValues) {
    if (keysAndValues.length % 2 != 0) {
      throw new IllegalArgumentException("object() takes key/value pairs");
    }
    Map<String, Object> map = new LinkedHashMap<>();
    for (int i = 0; i < keysAndValues.length; i += 2) {
      map.put((String) keysAndValues[i], keysAndValues[i + 1]);
    }
    return map;
  }

  // Reading. Missing keys become null, which the model's constructors default or reject.

  private static EntityDescriptor readEntity(Map<String, Object> entityMap) {
    return new EntityDescriptor(
        string(entityMap, "name"),
        string(entityMap, "storageName"),
        string(entityMap, "description"),
        string(entityMap, "owner"),
        list(entityMap, "fields", DictionaryJson::readField),
        list(entityMap, "indexes", DictionaryJson::readIndex),
        list(entityMap, "relationships", DictionaryJson::readRelationship),
        optional(entityMap, "deprecation", DictionaryJson::readDeprecation),
        optional(entityMap, "source", DictionaryJson::readSource),
        stringMap(entityMap, "dialectAttributes"));
  }

  private static FieldDescriptor readField(Map<String, Object> fieldMap) {
    return new FieldDescriptor(
        string(fieldMap, "path"),
        string(fieldMap, "storageName"),
        enumValue(fieldMap, "logicalType", LogicalType.class),
        string(fieldMap, "nativeType"),
        bool(fieldMap, "required"),
        enumValue(fieldMap, "classification", Classification.class),
        string(fieldMap, "description"),
        string(fieldMap, "owner"),
        string(fieldMap, "example"),
        bool(fieldMap, "internal"),
        string(fieldMap, "since"),
        list(fieldMap, "constraints", DictionaryJson::readConstraint),
        optional(fieldMap, "deprecation", DictionaryJson::readDeprecation),
        optional(fieldMap, "source", DictionaryJson::readSource),
        stringMap(fieldMap, "dialectAttributes"));
  }

  private static IndexDescriptor readIndex(Map<String, Object> indexMap) {
    return new IndexDescriptor(
        string(indexMap, "name"),
        strings(indexMap, "fieldPaths"),
        bool(indexMap, "unique"),
        stringMap(indexMap, "dialectAttributes"));
  }

  private static Relationship readRelationship(Map<String, Object> relMap) {
    return new Relationship(
        string(relMap, "fieldPath"),
        string(relMap, "targetEntity"),
        stringMap(relMap, "dialectAttributes"));
  }

  private static Constraint readConstraint(Map<String, Object> constraintMap) {
    return new Constraint(string(constraintMap, "kind"), stringMap(constraintMap, "parameters"));
  }

  private static Deprecation readDeprecation(Map<String, Object> deprecationMap) {
    return new Deprecation(string(deprecationMap, "reason"), string(deprecationMap, "since"));
  }

  private static SourceLocation readSource(Map<String, Object> sourceMap) {
    return new SourceLocation(string(sourceMap, "typeName"), string(sourceMap, "memberName"));
  }

  private static String string(Map<String, Object> map, String key) {
    Object value = map.get(key);
    return value == null ? null : asString(value, key);
  }

  private static String asString(Object value, String name) {
    if (value instanceof String s) {
      return s;
    }
    throw new IllegalArgumentException(format("%s must be a string", name));
  }

  private static boolean bool(Map<String, Object> map, String key) {
    return switch (map.get(key)) {
      case null -> false;
      case Boolean b -> b;
      default -> throw new IllegalArgumentException(format("%s must be true or false", key));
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
        : items.stream().map(item -> reader.apply(asObject(item, format("%s item", key)))).toList();
  }

  private static List<String> strings(Map<String, Object> map, String key) {
    List<?> items = array(map, key);
    return items == null
        ? null
        : items.stream().map(item -> asString(item, format("%s item", key))).toList();
  }

  private static List<?> array(Map<String, Object> map, String key) {
    return switch (map.get(key)) {
      case null -> null;
      case List<?> items -> items;
      default -> throw new IllegalArgumentException(format("%s must be an array", key));
    };
  }

  private static Map<String, String> stringMap(Map<String, Object> map, String key) {
    Object raw = map.get(key);
    if (raw == null) {
      return null;
    }
    Map<String, Object> value = asObject(raw, key);
    Map<String, String> result = new LinkedHashMap<>();
    value.forEach((k, v) -> result.put(k, asString(v, format("%s.%s", key, k))));
    return result;
  }

  private static Map<String, String> sortedByKey(Map<String, String> map) {
    return new TreeMap<>(map);
  }

  private static <T> Map<String, Object> orNull(
      Optional<T> value, Function<T, Map<String, Object>> writer) {
    return value.map(writer).orElse(null);
  }

  @SuppressWarnings("unchecked") // JsonParser only builds Map<String, Object> for objects.
  private static Map<String, Object> asObject(Object value, String name) {
    if (value instanceof Map<?, ?> map) {
      return (Map<String, Object>) map;
    }
    throw new IllegalArgumentException(format("%s must be an object", name));
  }
}
