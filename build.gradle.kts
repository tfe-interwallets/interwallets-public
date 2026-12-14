import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.api.tasks.testing.Test
import org.gradle.jvm.toolchain.JavaLanguageVersion

plugins {
    id("dev.nx.gradle.project-graph") version "0.1.27"
    id("org.springframework.boot") version "4.0.10" apply false
}

// Mandatory Spring dependency management for every Java module: these BOMs replace the
// <dependencyManagement> section of a parent POM. The versions must stay aligned:
// Spring Cloud 2025.1.x is the release train for Spring Boot 4.0.x.
val springBootVersion = "4.0.10"
val springCloudVersion = "2025.1.5"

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
        }
    }
}
