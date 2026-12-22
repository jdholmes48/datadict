package io.github.jdholmes48.datadict.dialect.mongo;

import static java.lang.String.format;

import io.github.jdholmes48.datadict.core.DialectContext;
import io.github.jdholmes48.datadict.core.model.Classification;
import io.github.jdholmes48.datadict.core.model.Constraint;
import io.github.jdholmes48.datadict.core.model.FieldDescriptor;
import io.github.jdholmes48.datadict.core.model.IndexDescriptor;
import io.github.jdholmes48.datadict.core.model.LogicalType;
import io.github.jdholmes48.datadict.core.model.Relationship;
import io.github.jdholmes48.datadict.core.model.SourceLocation;
import io.github.jdholmes48.datadict.core.validation.ConstraintReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.Element;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.ArrayType;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.ElementFilter;

/**
 * Reads one {@code @Document} class: its fields, walking superclasses first and embedded types in
 * place, then its indexes and references.
 */
final class EntityReader {

  private static final String ANNOTATION = "org.springframework.data.annotation.";
  private static final String MAPPING = "org.springframework.data.mongodb.core.mapping.";
  private static final String INDEX = "org.springframework.data.mongodb.core.index.";

  private static final String ID = ANNOTATION + "Id";
  private static final String TRANSIENT = ANNOTATION + "Transient";
  private static final String MONGO_ID = MAPPING + "MongoId";
  private static final String FIELD = MAPPING + "Field";
  private static final String DBREF = MAPPING + "DBRef";
  private static final String DOCUMENT_REFERENCE = MAPPING + "DocumentReference";
  private static final String INDEXED = INDEX + "Indexed";
  private static final String COMPOUND_INDEX = INDEX + "CompoundIndex";
  private static final String COMPOUND_INDEXES = INDEX + "CompoundIndexes";

  /** Annotations that change the stored shape or indexes in ways datadict does not read yet. */
  private static final List<String> UNSUPPORTED =
      List.of(
          MAPPING + "Unwrapped",
          INDEX + "TextIndexed",
          INDEX + "GeoSpatialIndexed",
          INDEX + "HashIndexed",
          INDEX + "WildcardIndexed");

  private final TypeElement entity;
  private final DialectContext context;
  private final List<FieldDescriptor> fields = new ArrayList<>();
  private final List<IndexDescriptor> indexes = new ArrayList<>();
  private final List<Relationship> relationships = new ArrayList<>();
  // Compound index keys name stored paths, such as items.sku; this maps them to field paths.
  private final Map<String, String> pathsByStoredPath = new HashMap<>();
  // Embedded types being expanded, to stop at a type that embeds itself.
  private final Set<TypeElement> expanding = new HashSet<>();

  EntityReader(TypeElement entity, DialectContext context) {
    this.entity = entity;
    this.context = context;
    warnUnsupported(entity);
    expanding.add(entity);
    addFields((DeclaredType) entity.asType(), "", "");
    addCompoundIndexes(entity, "");
  }

  List<FieldDescriptor> fields() {
    return fields;
  }

  List<IndexDescriptor> indexes() {
    return indexes;
  }

  List<Relationship> relationships() {
    return relationships;
  }

  private void addFields(DeclaredType owner, String path, String storedPath) {
    List<? extends TypeMirror> supertypes = context.types().directSupertypes(owner);
    if (!supertypes.isEmpty()
        && supertypes.getFirst() instanceof DeclaredType superclass
        && !MongoTypes.element(superclass).getQualifiedName().toString().startsWith("java.")) {
      addFields(superclass, path, storedPath);
    }
    TypeElement declaring = MongoTypes.element(owner);
    for (VariableElement field : ElementFilter.fieldsIn(declaring.getEnclosedElements())) {
      Set<Modifier> modifiers = field.getModifiers();
      if (modifiers.contains(Modifier.STATIC)
          || modifiers.contains(Modifier.TRANSIENT)
          || Mirrors.has(field, TRANSIENT)) {
        continue;
      }
      warnUnsupported(field);
      String name = field.getSimpleName().toString();
      // shortcut: an unannotated top-level "id" is always the identifier, even beside an @Id
      // field; check for an explicit @Id first if that case comes up.
      boolean id =
          Mirrors.has(field, ID)
              || Mirrors.has(field, MONGO_ID)
              || (path.isEmpty() && name.equals("id"));
      String storage =
          id
              ? "_id"
              : Mirrors.find(field, FIELD)
                  .flatMap(f -> Mirrors.text(f, "name", "value"))
                  .orElse(name);
      TypeMirror type = context.types().asMemberOf(owner, field);
      Value value = new Value(field, declaring, path + name, storedPath + storage, storage);
      add(value, type, id);
      addIndex(field, value);
    }
  }

  /** One field, or the element entry of a list, being described. */
  private record Value(
      VariableElement field,
      TypeElement declaring,
      String path,
      String storedPath,
      String storageName) {

    Value element() {
      return new Value(field, declaring, path + "[]", storedPath, storageName);
    }

    boolean isElement() {
      return path.endsWith("[]");
    }
  }

  private void add(Value value, TypeMirror type, boolean id) {
    VariableElement field = value.field();
    Optional<AnnotationMirror> reference =
        Mirrors.find(field, DBREF).or(() -> Mirrors.find(field, DOCUMENT_REFERENCE));
    LogicalType logicalType = MongoTypes.of(type, context);
    if (id) {
      logicalType = LogicalType.ID;
    } else if (reference.isPresent() && MongoTypes.embeds(type, context)) {
      logicalType = LogicalType.REFERENCE;
    } else if (reference.isPresent() && logicalType != LogicalType.ARRAY) {
      context.warning(
          format(
              "has @%s on type %s, which datadict cannot describe as a reference",
              simpleName(reference.get()), type),
          field);
    }

    // Constraints and Javadoc describe the field, not each element of a list.
    List<Constraint> constraints = value.isElement() ? List.of() : context.constraints(field);
    fields.add(
        new FieldDescriptor(
            value.path(),
            value.storageName(),
            logicalType,
            type.toString(),
            ConstraintReader.required(constraints),
            Classification.NONE,
            value.isElement() ? "" : context.javadoc(field),
            "",
            "",
            false,
            "",
            constraints,
            Optional.empty(),
            Optional.of(
                new SourceLocation(
                    value.declaring().getQualifiedName().toString(),
                    field.getSimpleName().toString())),
            Map.of()));
    pathsByStoredPath.putIfAbsent(value.storedPath(), value.path());

    switch (logicalType) {
      case UNKNOWN ->
          context.warning(
              format(
                  "has type %s, which datadict cannot map to a logical type; it is listed as UNKNOWN",
                  type),
              field);
      case REFERENCE -> addRelationship(value, type, reference.orElseThrow());
      case OBJECT -> {
        if (MongoTypes.embeds(type, context)) {
          expand(value, type, value.path() + ".");
        }
      }
      case ARRAY -> addElement(value, type, reference.isPresent());
      default -> {}
    }
  }

  private void addElement(Value value, TypeMirror type, boolean reference) {
    Optional<TypeMirror> elementType = elementType(type);
    if (elementType.isEmpty()) {
      context.warning(
          format(
              "has type %s, which has no single element type; its elements are not described",
              type),
          value.field());
    } else if (!reference && MongoTypes.embeds(elementType.get(), context)) {
      expand(value, elementType.get(), value.path() + "[].");
    } else {
      add(value.element(), elementType.get(), false);
    }
  }

  private static Optional<TypeMirror> elementType(TypeMirror type) {
    if (type instanceof ArrayType array) {
      return Optional.of(array.getComponentType());
    }
    List<? extends TypeMirror> arguments = ((DeclaredType) type).getTypeArguments();
    return arguments.size() == 1 ? Optional.of(arguments.getFirst()) : Optional.empty();
  }

  private void expand(Value value, TypeMirror type, String pathPrefix) {
    TypeElement embedded = MongoTypes.element(type);
    if (!expanding.add(embedded)) {
      context.warning(
          format(
              "embeds %s inside itself; the fields below this one are not listed",
              embedded.getSimpleName()),
          value.field());
      return;
    }
    addFields((DeclaredType) type, pathPrefix, value.storedPath() + ".");
    addCompoundIndexes(embedded, value.storedPath() + ".");
    expanding.remove(embedded);
  }

  private void addRelationship(Value value, TypeMirror type, AnnotationMirror reference) {
    TypeElement target = MongoTypes.element(type);
    if (!Mirrors.has(target, MongoDialect.DOCUMENT)) {
      context.warning(
          format("refers to %s, which is not a @Document", target.getSimpleName()), value.field());
    }
    Map<String, String> attributes = new TreeMap<>(Mirrors.attributes(reference, Set.of()));
    attributes.put("annotation", simpleName(reference));
    relationships.add(
        new Relationship(value.path(), target.getSimpleName().toString(), attributes));
  }

  private void addIndex(VariableElement field, Value value) {
    Mirrors.find(field, INDEXED)
        .ifPresent(indexed -> {
          boolean descending =
              Mirrors.value(indexed, "direction")
                  .map(Object::toString)
                  .filter("DESCENDING"::equals)
                  .isPresent();
          indexes.add(
              new IndexDescriptor(
                  indexName(indexed, value.storedPath(), descending),
                  List.of(value.path()),
                  Mirrors.flag(indexed, "unique"),
                  Mirrors.attributes(indexed, Set.of("name", "unique", "useGeneratedName"))));
        });
  }

  /**
   * The name Spring Data gives an {@code @Indexed} index: MongoDB's generated name only when {@code
   * useGeneratedName} is set, otherwise the stored path, or the given name, which on a nested field
   * replaces the last path segment.
   */
  private static String indexName(AnnotationMirror indexed, String storedPath, boolean descending) {
    if (Mirrors.flag(indexed, "useGeneratedName")) {
      return format("%s_%s", storedPath, descending ? "-1" : "1");
    }
    Optional<String> name = Mirrors.text(indexed, "name");
    int dot = storedPath.lastIndexOf('.');
    if (name.isEmpty()) {
      return storedPath;
    }
    if (dot < 0) {
      return name.get();
    }
    // Same as Spring's pathAwareIndexName, which removes every ".<field>" from the path.
    return format("%s.%s", storedPath.replace(storedPath.substring(dot), ""), name.get());
  }

  /**
   * Adds the compound indexes Spring Data creates for a type: on an embedded type, keys are
   * prefixed with its stored path.
   */
  private void addCompoundIndexes(TypeElement type, String storedPrefix) {
    List<AnnotationMirror> compound = new ArrayList<>();
    nearest(type, COMPOUND_INDEXES)
        .ifPresent(container -> compound.addAll(Mirrors.nested(container)));
    nearest(type, COMPOUND_INDEX).ifPresent(compound::add);
    for (AnnotationMirror index : compound) {
      Optional<Map<String, String>> parsed =
          IndexDefinition.parse(Mirrors.text(index, "def").orElse(""));
      if (parsed.isEmpty()) {
        context.warning(
            "has a @CompoundIndex whose def is not a literal key document such as"
                + " {'lastName': 1, 'age': -1}; the index is left out",
            type);
        continue;
      }
      Map<String, String> keys = new LinkedHashMap<>();
      parsed.get().forEach((key, direction) -> keys.put(storedPrefix + key, direction));
      List<String> paths = new ArrayList<>();
      for (String key : keys.keySet()) {
        String path = pathsByStoredPath.get(key);
        if (path == null) {
          context.warning(
              format("has a @CompoundIndex on %s, which is not a stored field", key), type);
          path = key;
        }
        paths.add(path);
      }
      indexes.add(
          new IndexDescriptor(
              compoundIndexName(index, storedPrefix, keys),
              paths,
              Mirrors.flag(index, "unique"),
              Mirrors.attributes(index, Set.of("name", "unique", "useGeneratedName"))));
    }
  }

  /**
   * The annotation on the type or its nearest superclass that has it, which is where Spring Data
   * looks for each of {@code @CompoundIndex} and {@code @CompoundIndexes}.
   */
  private static Optional<AnnotationMirror> nearest(TypeElement type, String annotation) {
    // shortcut: walks superclasses only, while Spring also searches interfaces; add them if an
    // entity ever takes its indexes from an interface.
    for (TypeMirror t = type.asType();
        t instanceof DeclaredType declared;
        t = MongoTypes.element(declared).getSuperclass()) {
      Optional<AnnotationMirror> found = Mirrors.find(MongoTypes.element(declared), annotation);
      if (found.isPresent()) {
        return found;
      }
    }
    return Optional.empty();
  }

  /**
   * The name Spring Data gives a compound index. On the entity itself, the given name or MongoDB's
   * generated one. On an embedded type, Spring prefixes the given name with the stored path, and
   * with no name uses the stored path alone.
   */
  private static String compoundIndexName(
      AnnotationMirror index, String storedPrefix, Map<String, String> keys) {
    Optional<String> name = Mirrors.text(index, "name");
    if (Mirrors.flag(index, "useGeneratedName") || (storedPrefix.isEmpty() && name.isEmpty())) {
      return IndexDefinition.defaultName(keys);
    }
    if (storedPrefix.isEmpty()) {
      return name.get();
    }
    String path = storedPrefix.substring(0, storedPrefix.length() - 1);
    return name.map(n -> format("%s.%s", path, n)).orElse(path);
  }

  private void warnUnsupported(Element element) {
    for (String annotation : UNSUPPORTED) {
      Mirrors.find(element, annotation)
          .ifPresent(a ->
              context.warning(
                  format(
                      "has @%s, which datadict does not support yet; it is described without it",
                      simpleName(a)),
                  element));
    }
  }

  private static String simpleName(AnnotationMirror annotation) {
    return annotation.getAnnotationType().asElement().getSimpleName().toString();
  }
}
