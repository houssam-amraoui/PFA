package com.recruitai.architecture;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import static org.assertj.core.api.Assertions.assertThat;

class ModuleBoundariesTest {
    private static final Map<String, Set<String>> ALLOWED = Map.ofEntries(
            Map.entry("common", Set.of()), Map.entry("user", Set.of()), Map.entry("ai", Set.of()),
            Map.entry("candidate", Set.of("user")), Map.entry("company", Set.of("user")),
            Map.entry("auth", Set.of("user", "candidate", "company")),
            Map.entry("job", Set.of("company", "candidate")), Map.entry("cv", Set.of("candidate", "ai")),
            Map.entry("matching", Set.of("candidate", "job", "cv", "ai", "company", "application")),
            Map.entry("application", Set.of("candidate", "job", "cv", "company")),
            Map.entry("interview", Set.of("application", "company")),
            Map.entry("notification", Set.of("application", "interview", "company", "user")),
            Map.entry("access", Set.of("cv", "candidate", "application", "matching", "company")),
            Map.entry("dashboard", Set.of("candidate", "company", "job", "cv", "matching", "application", "interview", "notification")),
            Map.entry("admin", Set.of("user", "company", "job", "application")));

    @Test
    void enforceDocumentedDependenciesAndPublicContracts() {
        var classes = new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.recruitai");
        assertThat(classes.stream().filter(type -> type.isAnnotatedWith(SpringBootApplication.class))).hasSize(1);
        for (var type : classes) {
            String source = module(type.getPackageName());
            if (source == null) continue; // Single application bootstrap is at the root.
            assertThat(ALLOWED).containsKey(source);
            for (var dependency : type.getDirectDependenciesFromSelf()) {
                String target = module(dependency.getTargetClass().getPackageName());
                if (target == null || target.equals(source) || target.equals("common")) continue;
                assertThat(ALLOWED.get(source)).as(dependency.getDescription()).contains(target);
                assertThat(dependency.getTargetClass().getPackageName())
                        .as("Cross-module access must use exported api contracts")
                        .matches("com\\.recruitai\\." + target + "\\.api(?:\\..*)?");
            }
        }
    }

    private static String module(String packageName) {
        String prefix = "com.recruitai.";
        return packageName.startsWith(prefix) ? packageName.substring(prefix.length()).split("\\.")[0] : null;
    }
}
