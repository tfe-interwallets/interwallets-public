import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.api.tasks.testing.Test
import org.gradle.jvm.toolchain.JavaLanguageVersion

plugins {
    id("dev.nx.gradle.project-graph") version "0.1.27"
    // Previous: 4.0.10 (Boot 4.0 is EOL on 2026-12-31). Keep in step with springBootVersion.
    id("org.springframework.boot") version "4.2.0" apply false
    // SCA for the Java backend (dependencyCheckAggregate). The web app (pnpm) is scanned
    // by OSV-Scanner in .github/workflows/dependency-scan-web.yml. See docs/dependency-scanning.md.
    id("org.owasp.dependencycheck") version "13.1.0"
}

// OWASP Dependency-Check: one aggregated report for every Gradle subproject.
dependencyCheck {
    // Fail on high or critical vulnerabilities (CVSS >= 7), the RNF-45 threshold.
    failBuildOnCVSS = 7.0f
    formats = listOf("HTML", "JSON", "SARIF")
    outputDirectory.set(layout.buildDirectory.dir("reports/dependency-check"))
    suppressionFile = "config/dependency-check/suppressions.xml"
    // Test dependencies never reach production.
    skipTestGroups = true
    // Fixed location so CI can cache the NVD database between runs.
    data.directory = "${gradle.gradleUserHomeDir}/dependency-check-data"

    // Without an API key the NVD throttles requests and the first download takes hours.
    nvd.apiKey = System.getenv("NVD_API_KEY") ?: ""

    analyzers.apply {
        // JavaScript is covered by OSV-Scanner: turn these off so findings are not duplicated.
        nodeAudit.enabled = false
        // The pnpm and yarn audit analyzers are separate switches: nodeAudit.enabled does not
        // turn them off. Without pnpm on the runner the pnpm one fails to initialize and the
        // whole analysis fails ("Analysis failed").
        nodeAudit.pnpmEnabled = false
        nodeAudit.yarnEnabled = false
        nodePackage.enabled = false
        retirejs.enabled = false
        // Sonatype OSS Index requires credentials; the NVD is the only data source.
        ossIndex.enabled = false
        // .NET analyzers: not used by this project.
        assemblyEnabled = false
        nuspecEnabled = false
        nugetconfEnabled = false
    }
}

// Mandatory Spring dependency management for every Java module: these BOMs replace the
// <dependencyManagement> section of a parent POM. The versions must stay aligned:
// Spring Cloud 2026.0.x (Paddington) is the release train for Spring Boot 4.2.x.
// Moved off Boot 4.0.x (EOL 2026-12-31): its BOM pinned httpclient5 5.5.2, httpcore5 5.3.6,
// kafka-clients 4.1.2, Kotlin 2.2.21 and OpenTelemetry 1.55.0, all flagged by Dependency-Check.
// Previous pair, kept for reference:
// val springBootVersion = "4.0.10"
// val springCloudVersion = "2025.1.5"
val springBootVersion = "4.2.0"
val springCloudVersion = "2026.0.0"

allprojects {
    // Required so Nx discovers every Gradle subproject, not only the root build.
    apply(plugin = "dev.nx.gradle.project-graph")

    repositories {
        mavenCentral()
    }
}

subprojects {
    apply(plugin = "java")
    apply(plugin = "jacoco")

    // 0.8.14 is the first JaCoCo release that supports Java 25 class files.
    extensions.configure<JacocoPluginExtension> {
        toolVersion = "0.8.14"
    }

    // SonarQube reads coverage from the XML report (see sonar-project.properties).
    tasks.withType<JacocoReport>().configureEach {
        reports {
            xml.required.set(true)
        }
    }

    // Backend modules share the platform group and version.
    if (path.startsWith(":backend:")) {
        group = "com.interwallets"
        version = "0.1.0-SNAPSHOT"
    }

    extensions.configure<JavaPluginExtension> {
        toolchain {
            languageVersion.set(JavaLanguageVersion.of(25))
        }
    }

    tasks.withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        options.compilerArgs.add("-parameters")
    }

    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
        finalizedBy("jacocoTestReport")
        testLogging {
            events("failed", "skipped")
        }
    }

    // common-model must stay free of Spring (and Spring-managed) dependencies.
    if (name != "common-model") {
        dependencies {
            "implementation"(platform("org.springframework.boot:spring-boot-dependencies:$springBootVersion"))
            "implementation"(platform("org.springframework.cloud:spring-cloud-dependencies:$springCloudVersion"))
            "testImplementation"("org.springframework.boot:spring-boot-starter-test")
            "testRuntimeOnly"("org.junit.platform:junit-platform-launcher")

            // Transitive versions the Spring BOMs do not manage. A constraint only raises a
            // version, so these drop out on their own once Eureka declares newer ones.
            constraints {
                "implementation"("org.apache.httpcomponents:httpclient:4.5.14") {
                    because("CVE-2020-13956: eureka-client 2.0.x declares httpclient 4.5.3")
                }
                "implementation"("commons-jxpath:commons-jxpath:1.4.0") {
                    because("CVE-2022-40159/40160: netflix-infix (eureka-client) declares jxpath 1.3")
                }
            }
        }
    }
}
