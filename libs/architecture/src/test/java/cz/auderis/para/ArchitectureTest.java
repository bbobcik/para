package cz.auderis.para;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.MonthDay;
import java.time.OffsetDateTime;
import java.time.Year;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Calendar;
import java.util.Date;
import java.util.Optional;

import static com.tngtech.archunit.base.DescribedPredicate.anyElementThat;
import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.equivalentTo;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noCodeUnits;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noFields;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/**
 * House conventions checked on the compiled main and test classes; each rule's reason says what to write instead.
 */
@AnalyzeClasses(packages = "cz.auderis.para")
class ArchitectureTest {

    /** Main-source output of Gradle or IntelliJ, or a jar that is not a test or test-fixtures jar. */
    private static final DescribedPredicate<JavaClass> PRODUCTION_CLASSES = DescribedPredicate.describe(
            "production classes",
            javaClass -> javaClass.getSource()
                    .map(source -> isProductionLocation(source.getUri().toString()))
                    .orElse(true));

    @ArchTest
    static final ArchRule testMethodsNameTheOutcome = methods()
            .that().areAnnotatedWith(Test.class)
            .or().areAnnotatedWith(ParameterizedTest.class)
            .should().haveNameStartingWith("should")
            .because("test names state the expected outcome: should<Outcome> or should<Outcome>When<Condition>")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule timeComesFromAnInjectedClock = noClasses()
            .that().areNotAnnotatedWith("org.springframework.context.annotation.Configuration")
            .and().areNotAssignableTo("com.google.inject.Module")
            .should().callMethod(Instant.class, "now")
            .orShould().callMethod(LocalDate.class, "now")
            .orShould().callMethod(LocalDateTime.class, "now")
            .orShould().callMethod(LocalTime.class, "now")
            .orShould().callMethod(OffsetDateTime.class, "now")
            .orShould().callMethod(ZonedDateTime.class, "now")
            .orShould().callMethod(Year.class, "now")
            .orShould().callMethod(YearMonth.class, "now")
            .orShould().callMethod(MonthDay.class, "now")
            .orShould().callMethod(Clock.class, "systemUTC")
            .orShould().callMethod(Clock.class, "systemDefaultZone")
            .orShould().callMethod(Clock.class, "system", ZoneId.class)
            .orShould().callConstructor(Date.class)
            .orShould().callMethod(Calendar.class, "getInstance")
            .orShould().callMethod(System.class, "currentTimeMillis")
            .because("time comes from an injected Clock: take a Clock constructor parameter and call Instant.now(clock); "
                    + "only a @Configuration class or Guice module creates the system clock, and tests use Clock.fixed");

    @ArchTest
    static final ArchRule optionalIsNotAField = noFields()
            .should().haveRawType(Optional.class)
            .because("Optional is a return type for absent results; keep a @Nullable field and return Optional from its accessor")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule optionalIsNotAParameter = noCodeUnits()
            .that().doNotHaveModifier(JavaModifier.SYNTHETIC)
            .should().haveRawParameterTypes(anyElementThat(equivalentTo(Optional.class)))
            .because("Optional is a return type for absent results; add an overload, or a parameter object with explicit defaults")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule dependenciesArriveThroughConstructors = noFields()
            .that().areDeclaredInClassesThat(PRODUCTION_CLASSES)
            .should().beAnnotatedWith("org.springframework.beans.factory.annotation.Autowired")
            .orShould().beAnnotatedWith("com.google.inject.Inject")
            .orShould().beAnnotatedWith("jakarta.inject.Inject")
            .because("dependencies arrive through the constructor")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule packagesAreFreeOfCycles = slices()
            .matching("cz.auderis.para.(**)")
            .should().beFreeOfCycles()
            .ignoreDependency(not(PRODUCTION_CLASSES), DescribedPredicate.alwaysTrue())
            .because("a package cycle hides the dependency direction; move the shared type into the package both depend on")
            .allowEmptyShould(true);

    private static boolean isProductionLocation(String location) {
        if (location.startsWith("jar:")) {
            return !location.contains("-test-fixtures") && !location.contains("-tests.jar");
        }
        return location.contains("/classes/java/main/") || location.contains("/out/production/");
    }

}
