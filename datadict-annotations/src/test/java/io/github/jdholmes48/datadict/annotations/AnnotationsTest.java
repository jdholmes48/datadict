package io.github.jdholmes48.datadict.annotations;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.Method;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AnnotationsTest {

  @ParameterizedTest
  @ValueSource(classes = {DataEntity.class, DataField.class})
  void areSourceRetainedSoNothingShipsInUserBytecode(Class<?> annotation) {
    assertThat(annotation.getAnnotation(Retention.class).value()).isEqualTo(RetentionPolicy.SOURCE);
  }

  @ParameterizedTest
  @ValueSource(classes = {DataEntity.class, DataField.class})
  void everyAttributeIsOptional(Class<?> annotation) {
    for (Method attribute : annotation.getDeclaredMethods()) {
      assertThat(attribute.getDefaultValue()).as(attribute.getName()).isNotNull();
    }
  }

  @ParameterizedTest
  @ValueSource(classes = {DataEntity.class, DataField.class})
  void defaultsAddNoMetadata(Class<?> annotation) {
    for (Method attribute : annotation.getDeclaredMethods()) {
      assertThat(attribute.getDefaultValue()).as(attribute.getName()).isIn("", false);
    }
  }

  @Test
  void dataEntityTargetsTypes() {
    assertThat(DataEntity.class.getAnnotation(Target.class).value())
        .containsExactly(ElementType.TYPE);
  }

  @Test
  void dataFieldTargetsFieldsAndRecordComponents() {
    assertThat(DataField.class.getAnnotation(Target.class).value())
        .containsExactly(ElementType.FIELD, ElementType.RECORD_COMPONENT);
  }
}
