package com.interviewprep.interview;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

/** Enforces the module rules from docs/LLD.md section 2.3. */
class ArchitectureTest {

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.interviewprep.interview");

    @Test
    void modulesHaveNoCycles() {
        slices().matching("com.interviewprep.interview.(*)..").should().beFreeOfCycles().check(CLASSES);
    }

    @Test
    void commonDependsOnNoFeatureModule() {
        noClasses().that().resideInAPackage("..interview.common..")
                .should().dependOnClassesThat().resideInAnyPackage("..interview.auth..", "..interview.problem..",
                        "..interview.session..", "..interview.submission..", "..interview.interviewer..",
                        "..interview.evaluation..", "..interview.realtime..")
                .check(CLASSES);
    }

    @Test
    void realtimeKnowsNothingAboutInterviews() {
        noClasses().that().resideInAPackage("..interview.realtime..")
                .should().dependOnClassesThat().resideInAnyPackage("..interview.session..", "..interview.submission..",
                        "..interview.interviewer..", "..interview.evaluation..", "..interview.problem..")
                .check(CLASSES);
    }

    @Test
    void upstreamModulesDontDependOnDownstreamOnes() {
        noClasses().that().resideInAnyPackage("..interview.problem..", "..interview.session..")
                .should().dependOnClassesThat().resideInAnyPackage("..interview.submission..",
                        "..interview.interviewer..", "..interview.evaluation..")
                .check(CLASSES);
        noClasses().that().resideInAPackage("..interview.submission..")
                .should().dependOnClassesThat().resideInAnyPackage("..interview.interviewer..",
                        "..interview.evaluation..")
                .check(CLASSES);
    }

    @Test
    void otherModulesUseAModuleOnlyThroughItsServiceAndDomainEnums() {
        noClasses().that().resideOutsideOfPackage("..interview.session..")
                .should().dependOnClassesThat().resideInAnyPackage("..interview.session.repository..",
                        "..interview.session.web..")
                .check(CLASSES);
        noClasses().that().resideOutsideOfPackage("..interview.submission..")
                .should().dependOnClassesThat().resideInAnyPackage("..interview.submission.repository..",
                        "..interview.submission.web..", "..interview.submission.messaging..")
                .check(CLASSES);
        noClasses().that().resideOutsideOfPackage("..interview.problem..")
                .should().dependOnClassesThat().resideInAnyPackage("..interview.problem.repository..",
                        "..interview.problem.web..")
                .check(CLASSES);
    }

    @Test
    void controllersNeverTouchRepositories() {
        noClasses().that().resideInAPackage("..web..")
                .should().dependOnClassesThat().resideInAPackage("..repository..")
                .check(CLASSES);
    }
}
