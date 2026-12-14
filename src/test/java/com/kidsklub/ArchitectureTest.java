package com.kidsklub;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = "com.kidsklub", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule no_package_cycles =
            slices().matching("com.kidsklub.(*)..").should().beFreeOfCycles();

    @ArchTest
    static final ArchRule web_does_not_depend_on_repository = noClasses()
            .that()
            .resideInAPackage("..web..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("..repository..");

    @ArchTest
    static final ArchRule shared_is_independent =
            noClasses()
                    .that()
                    .resideInAPackage("com.kidsklub.shared..")
                    .and()
                    .resideOutsideOfPackage("com.kidsklub.shared.audit..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(
                            "com.kidsklub.catalog..",
                            "com.kidsklub.security..",
                            "com.kidsklub.job..",
                            "com.kidsklub.artwork..");
}