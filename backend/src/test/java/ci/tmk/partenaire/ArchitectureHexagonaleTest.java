package ci.tmk.partenaire;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RestController;

/**
 * Règles de l'architecture hexagonale (ADR 0010) : le cœur {@code application} ne dépend d'aucun adaptateur ;
 * les adaptateurs entrants ({@code interfaces}) et sortants ({@code infrastructure}) ne se connaissent pas.
 */
@AnalyzeClasses(packages = "ci.tmk.partenaire", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureHexagonaleTest {

    @ArchTest
    static final ArchRule couches = layeredArchitecture().consideringOnlyDependenciesInLayers()
            .layer("Domaine").definedBy("..application.domain..", "..application.exception..")
            .layer("Ports").definedBy("..application.ports..")
            .layer("Application").definedBy("..application.usecases..", "..application.services..")
            .layer("Interfaces").definedBy("..interfaces..")
            .layer("Infrastructure").definedBy("..infrastructure..")
            .whereLayer("Interfaces").mayNotBeAccessedByAnyLayer()
            .whereLayer("Infrastructure").mayNotBeAccessedByAnyLayer()
            .whereLayer("Application").mayOnlyBeAccessedByLayers("Interfaces", "Infrastructure")
            .whereLayer("Ports").mayOnlyBeAccessedByLayers("Application", "Interfaces", "Infrastructure");

    @ArchTest
    static final ArchRule domaineSansFramework = noClasses().that().resideInAnyPackage("..application.domain..",
                    "..application.exception..", "..application.ports..")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework..", "jakarta.persistence..",
                    "org.springframework.jdbc..")
            .because("le domaine et les ports sont du Java pur");

    @ArchTest
    static final ArchRule applicationSansAdaptateur = noClasses().that().resideInAPackage("..application..")
            .should().dependOnClassesThat().resideInAnyPackage("..infrastructure..", "..interfaces..",
                    "org.springframework.jdbc..", "org.springframework.web..", "org.springframework.security..");

    @ArchTest
    static final ArchRule casDUsageSansStereotypeSpring = noClasses().that()
            .resideInAnyPackage("..application.usecases..", "..application.services..")
            .should().beAnnotatedWith(Component.class).orShould().beAnnotatedWith(Service.class)
            .because("les cas d'usage sont câblés dans UseCaseBeanConfiguration");

    @ArchTest
    static final ArchRule casDUsageNommes = classes().that().resideInAPackage("..application.usecases..")
            .and().arePublic()
            .should().haveSimpleNameEndingWith("UseCase");

    @ArchTest
    static final ArchRule portsInterfaces = classes().that().resideInAPackage("..application.ports..")
            .should().beInterfaces();

    @ArchTest
    static final ArchRule controleursDansInterfaces = classes().that().areAnnotatedWith(RestController.class)
            .should().resideInAPackage("..interfaces.rest..")
            .andShould().haveSimpleNameEndingWith("Controller");

    @ArchTest
    static final ArchRule adaptateursDePersistance = classes().that()
            .resideInAPackage("..infrastructure.persistence.postgresql.adapter..").and().haveSimpleNameEndingWith("Adapter")
            .should().implement(com.tngtech.archunit.base.DescribedPredicate.describe("un port de persistance",
                    (com.tngtech.archunit.core.domain.JavaClass c) ->
                            c.getPackageName().endsWith("application.ports.persistence")));
}
