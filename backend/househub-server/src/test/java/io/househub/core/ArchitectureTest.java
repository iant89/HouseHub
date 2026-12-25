package io.househub.core;

import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Module boundary checks (MODULES.md, Dependency rules; PROJECT_STRUCTURE.md section 3).
 * Only the modules that exist are checked here; the list grows with each phase.
 */
@AnalyzeClasses(packages = "io.househub", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule modulesAreFreeOfCycles =
            slices().matching("io.househub.(*)..").should().beFreeOfCycles();

    /** Household may depend on core and on itself only (MODULES.md dependency rules). */
    @ArchTest
    static final ArchRule householdDependsOnCoreOnly =
            com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes()
                    .that().resideInAPackage("io.househub.household..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage("io.househub.household..", "io.househub.core..",
                            "java..", "javax..", "jakarta..", "org..", "com..");

    @ArchTest
    static final ArchRule coreDependsOnNoOtherModule =
            com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses()
                    .that().resideInAPackage("io.househub.core..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage("io.househub.household..", "io.househub.auth..",
                            "io.househub.devices..", "io.househub.calendar..", "io.househub.tasks..",
                            "io.househub.planning..", "io.househub.media..", "io.househub.importer..",
                            "io.househub.notifications..", "io.househub.home..", "io.househub.admin..");
}
