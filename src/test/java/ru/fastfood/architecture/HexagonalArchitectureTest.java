package ru.fastfood.architecture;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Проверка заявленной архитектуры «порты и адаптеры» (гексагональной) и границ контекстов.
 * Тест падает, если код нарушит направление зависимостей.
 */
@AnalyzeClasses(packages = "ru.fastfood", importOptions = ImportOption.DoNotIncludeTests.class)
class HexagonalArchitectureTest {

    static final String[] CONTEXTS = {"orders", "inventory", "purchasing", "analytics", "menu"};

    /** Доменная модель не знает ни о Spring, ни о базе, ни о вебе — только Java и общее ядро. */
    @ArchTest
    static final ArchRule domainIsFrameworkFree = classes()
            .that().resideInAPackage("ru.fastfood..domain..")
            .should().onlyDependOnClassesThat()
            .resideInAnyPackage("java..", "ru.fastfood.shared.domain..", "ru.fastfood.*.domain..", "ru.fastfood.*.api..")
            .because("бизнес-правила изолированы от технических деталей");

    /** Опубликованные события контекста — простые записи без зависимостей от реализации. */
    @ArchTest
    static final ArchRule publishedLanguageIsPlain = classes()
            .that().resideInAPackage("ru.fastfood.*.api..")
            .should().onlyDependOnClassesThat()
            .resideInAnyPackage("java..", "ru.fastfood.shared.domain..", "ru.fastfood.*.api..");

    /** Прикладной слой зависит от портов, а не от адаптеров. */
    @ArchTest
    static final ArchRule applicationDoesNotDependOnAdapters = noClasses()
            .that().resideInAPackage("ru.fastfood..application..")
            .should().dependOnClassesThat()
            .resideInAnyPackage("ru.fastfood..adapter..", "ru.fastfood..infrastructure..",
                    "org.springframework.jdbc..", "java.sql..", "com.clickhouse..",
                    "org.springframework.web..", "org.springframework.ui..");

    /** Домен и прикладной слой не обращаются к хранилищам напрямую — только через порты. */
    @ArchTest
    static final ArchRule onlyAdaptersTouchDatabases = noClasses()
            .that().resideInAnyPackage("ru.fastfood..domain..", "ru.fastfood..application..")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework.jdbc..", "java.sql..");

    /** Выходные порты — интерфейсы (кроме вспомогательных вложенных типов). */
    @ArchTest
    static final ArchRule portsAreInterfaces = classes()
            .that().resideInAPackage("ru.fastfood..application.port..")
            .and().areTopLevelClasses()
            .should().beInterfaces();

    /** ClickHouse используется только адаптером модели чтения. */
    @ArchTest
    static final ArchRule clickHouseOnlyInItsAdapter = noClasses()
            .that().resideOutsideOfPackage("ru.fastfood.analytics.adapter.clickhouse..")
            .should().dependOnClassesThat().resideInAPackage("com.clickhouse..");

    /**
     * Границы контекстов: код одного контекста обращается к другому только через его
     * опубликованный язык (пакет api) — события и контракты, а не модель и не сервисы.
     */
    @ArchTest
    static final ArchRule contextsTalkOnlyThroughApi = classes()
            .that().resideInAnyPackage(contextPackages())
            .should(accessOtherContextsOnlyThroughApi());

    private static String[] contextPackages() {
        String[] result = new String[CONTEXTS.length];
        for (int i = 0; i < CONTEXTS.length; i++) {
            result[i] = "ru.fastfood." + CONTEXTS[i] + "..";
        }
        return result;
    }

    private static ArchCondition<JavaClass> accessOtherContextsOnlyThroughApi() {
        return new ArchCondition<>("обращаться к другим контекстам только через их пакет api") {
            @Override
            public void check(JavaClass origin, ConditionEvents events) {
                String own = contextOf(origin.getPackageName());
                origin.getDirectDependenciesFromSelf().forEach(dependency -> {
                    JavaClass target = dependency.getTargetClass();
                    String other = contextOf(target.getPackageName());
                    if (other != null && !other.equals(own)
                            && !target.getPackageName().startsWith("ru.fastfood." + other + ".api")) {
                        events.add(SimpleConditionEvent.violated(dependency, dependency.getDescription()));
                    }
                });
            }
        };
    }

    private static String contextOf(String packageName) {
        for (String context : CONTEXTS) {
            if (packageName.equals("ru.fastfood." + context) || packageName.startsWith("ru.fastfood." + context + ".")) {
                return context;
            }
        }
        return null;
    }
}
