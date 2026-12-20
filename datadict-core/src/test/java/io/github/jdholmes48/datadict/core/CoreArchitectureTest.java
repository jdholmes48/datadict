package io.github.jdholmes48.datadict.core;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;

/** Keeps the core free of framework and database dependencies, so every adapter stays optional. */
class CoreArchitectureTest {

  private static final String CORE_PACKAGE = "io.github.jdholmes48.datadict.core";

  private static final JavaClasses CORE_CLASSES =
      new ClassFileImporter()
          .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
          .importPackages(CORE_PACKAGE);

  @Test
  void coreDoesNotDependOnFrameworksOrDatabases() {
    ArchRule rule =
        noClasses()
            .that()
            .resideInAPackage(CORE_PACKAGE + "..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                "org.springframework..",
                "com.mongodb..",
                "org.bson..",
                "jakarta.persistence..",
                "javax.persistence..",
                "org.hibernate..");

    rule.check(CORE_CLASSES);
  }

  @Test
  void coreDependsOnlyOnTheJdk() {
    // javax.lang.model is allowed because dialects run inside the compiler.
    classes()
        .that()
        .resideInAPackage(CORE_PACKAGE + "..")
        .should()
        .onlyDependOnClassesThat()
        .resideInAnyPackage("java..", "javax.lang.model..", CORE_PACKAGE + "..")
        .check(CORE_CLASSES);
  }
}
