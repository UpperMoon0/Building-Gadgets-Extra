package com.nstut.buildinggadgetsextra.common;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ReleaseDocumentationContractTest {
    @Test
    void gplV3OnlyIsDeclaredAndPackagedOnEveryLoader() throws IOException {
        Path root = repositoryRoot();
        contains(read(root.resolve("LICENSE")), "Version 3, 29 June 2007");
        contains(read(root.resolve("gradle.properties")), "mod_license=GPL-3.0-only");
        for (String target : new String[]{"forge-1.16.5", "forge-1.20.1", "neoforge-1.21.1", "neoforge-26.1.2"}) {
            Path module = root.resolve(target);
            String metadata = target.startsWith("neo")
                    ? "src/main/templates/META-INF/neoforge.mods.toml" : "src/main/resources/META-INF/mods.toml";
            contains(read(module.resolve(metadata)), "license=\"${mod_license}\"");
            String build = read(module.resolve("build.gradle"));
            assertTrue(build.contains("from(rootProject.file('LICENSE'))") || build.contains("from(file('../LICENSE'))"),
                    target + " must include the root license in its JAR");
        }
    }

    @Test
    void jenkinsVerifiesPackagesWithoutRepositoryPublishCredentials() throws IOException {
        Path root = repositoryRoot();
        String pipeline = read(root.resolve("Jenkinsfile"));
        contains(pipeline, "nstutBuildingGadgetsExtra()");
        String verify = read(root.resolve("scripts/jenkins_verify.sh"));
        contains(verify, "scripts/verify_copy_gui_mixin.py");
        contains(verify, "runGameTestServer");
        contains(verify, "scripts/jenkins_client.sh");
        contains(verify, "scripts/release_bundle.py");
        Path workflows = root.resolve(".github/workflows");
        if (Files.isDirectory(workflows)) {
            try (java.util.stream.Stream<Path> entries = Files.list(workflows)) {
                assertTrue(entries.noneMatch(p -> p.toString().matches("(?i).*\\.ya?ml$")),
                        "CI must not depend on repository GitHub Actions");
            }
        }
    }

    @Test
    void userFacingDocsMatchImportAndReleaseBoundaries() throws Exception {
        Path root = repositoryRoot();
        String readme = read(root.resolve("README.md"));
        String curseforge = read(root.resolve("CURSEFORGE.md"));
        java.util.Properties properties = new java.util.Properties();
        try (java.io.Reader reader = Files.newBufferedReader(root.resolve("gradle.properties"), StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        String changelog = read(root.resolve("changelog/" + properties.getProperty("mod_version") + ".md"));

        for (String document : new String[]{readme, curseforge, changelog}) {
            contains(document, "100,000-position bounding volume");
            contains(document, "Paste mode");
        }
        String version = properties.getProperty("mod_version");
        assertTrue(changelog.contains("## " + version)
                        || changelog.contains("# Building Gadgets Extra " + version),
                "Missing changelog release heading for " + version);
        contains(readme, "mod_version");
        contains(readme, "release-output/manifest.json");
        contains(readme, "scripts/jenkins_verify.sh");
        contains(curseforge, "64 MiB decoded-NBT budget");
        contains(readme, "central publisher");
        contains(readme, "CurseForge project 1614988");
    }

    private static Path repositoryRoot() {
        Path current = Paths.get("").toAbsolutePath().normalize();
        for (int i = 0; i < 5 && current != null; i++, current = current.getParent()) {
            if (Files.isRegularFile(current.resolve("Jenkinsfile")) && Files.isDirectory(current.resolve("common"))) return current;
        }
        throw new IllegalStateException("Could not locate repository root");
    }

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    private static void contains(String source, String expected) {
        assertTrue(source.contains(expected), "Missing documented/release contract: " + expected);
    }
}
