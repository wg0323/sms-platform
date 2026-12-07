package com.company.sms;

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

@AnalyzeClasses(packages = "com.company.sms", importOptions = ImportOption.DoNotIncludeTests.class)
class PackageBoundaryTest {

    @ArchTest
    static final ArchRule controllers_live_in_module_controller_packages =
        classes().that().haveSimpleNameEndingWith("Controller")
            .should().resideInAPackage("com.company.sms..controller..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule controllers_must_not_depend_on_mappers_or_impls =
        noClasses().that().resideInAPackage("com.company.sms..controller..")
            .should().dependOnClassesThat().resideInAnyPackage(
                "com.company.sms..mapper..", "com.company.sms..service.impl..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule service_packages_contain_only_interfaces =
        classes().that().resideInAPackage("com.company.sms..service")
            .should(beTopLevelInterface())
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule service_impl_must_implement_same_module_interface =
        classes().that().resideInAPackage("com.company.sms..service.impl..")
            .should(implementSameModuleServiceInterface())
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule service_impl_must_not_be_depended_on_from_outside =
        noClasses().that().resideOutsideOfPackage("com.company.sms..service.impl..")
            .should().dependOnClassesThat().resideInAPackage("com.company.sms..service.impl..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule channel_adapters_only_depend_on_spi_and_common =
        classes().that().resideInAPackage("com.company.sms..channel.adapter..")
            .should(onlyDependOnChannelSpiAndCommon())
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule openapi_components_must_not_depend_on_controllers =
        noClasses().that().resideInAPackage("com.company.sms.openapi..")
            .should().dependOnClassesThat().resideInAPackage("com.company.sms..controller..")
            .allowEmptyShould(true);

    private static ArchCondition<JavaClass> beTopLevelInterface() {
        return new ArchCondition<>("be a top-level interface") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                if (item.getName().contains("$")) {
                    return;
                }
                if (!item.isInterface()) {
                    events.add(SimpleConditionEvent.violated(item,
                        item.getName() + " is not an interface"));
                }
            }
        };
    }

    private static ArchCondition<JavaClass> implementSameModuleServiceInterface() {
        return new ArchCondition<>("implement an interface in the same module's service package") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                if (item.getName().contains("$")) {
                    return;
                }
                String pkg = item.getPackageName();
                String servicePkg = pkg.endsWith(".impl")
                    ? pkg.substring(0, pkg.length() - ".impl".length())
                    : pkg;
                boolean implemented = item.getAllRawInterfaces().stream()
                    .anyMatch(type -> servicePkg.equals(type.getPackageName()));
                if (!implemented) {
                    events.add(SimpleConditionEvent.violated(item,
                        item.getName() + " does not implement an interface in " + servicePkg));
                }
            }
        };
    }

    private static ArchCondition<JavaClass> onlyDependOnChannelSpiAndCommon() {
        return new ArchCondition<>("only depend on channel SPI and common packages") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                item.getDirectDependenciesFromSelf().forEach(dep -> {
                    String pkg = dep.getTargetClass().getPackageName();
                    if (!pkg.startsWith("com.company.sms.")) {
                        return;
                    }
                    boolean allowed = pkg.startsWith("com.company.sms.common")
                        || pkg.startsWith("com.company.sms.channel.spi")
                        || pkg.startsWith("com.company.sms.channel.adapter");
                    if (!allowed) {
                        events.add(SimpleConditionEvent.violated(item,
                            item.getName() + " depends on " + dep.getTargetClass().getName()));
                    }
                });
            }
        };
    }
}
