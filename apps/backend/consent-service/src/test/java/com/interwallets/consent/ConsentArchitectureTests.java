package com.interwallets.consent;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Hexagonal layering of consent-service (P6 #20). This is the reference service: domain rules live in the
 * entities, the application orchestrates and talks to the outside through ports, and the API only translates.
 *
 * <p>The mock wallet controller is demo code kept behind {@code app.consent.mock-enabled}; it lives in
 * {@code api.mock} and is the only API package allowed to reach into infrastructure, so the rule excludes it.</p>
 */
@AnalyzeClasses(packages = "com.interwallets.consent", importOptions = ImportOption.DoNotIncludeTests.class)
class ConsentArchitectureTests {

    @ArchTest
    static final ArchRule domainIsIsolated = noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat()
            .resideInAnyPackage("..api..", "..application..", "..infrastructure..")
            .because("the domain must not know about web, orchestration or adapters")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule applicationDoesNotDependOnInfrastructure = noClasses()
            .that().resideInAPackage("..application..")
            .should().dependOnClassesThat().resideInAPackage("..infrastructure..")
            .because("the application talks to the outside through ports, not concrete adapters")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule apiDoesNotDependOnInfrastructure = noClasses()
            .that().resideInAPackage("..api..")
            .and().resideOutsideOfPackage("..api.mock..")
            .should().dependOnClassesThat().resideInAPackage("..infrastructure..")
            .because("controllers are translated by the application layer; only the demo mock breaks this")
            .allowEmptyShould(true);
}
