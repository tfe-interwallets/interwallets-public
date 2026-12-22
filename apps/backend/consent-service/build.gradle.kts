import java.security.SecureRandom
import java.util.HexFormat

plugins {
    id("org.springframework.boot")
}

description = "Consent, provider links and linked accounts"

dependencies {
    implementation(project(":backend:common-model"))
    // Resource-server security (Keycloak JWT, audience, scopes and roles) as auto-configuration.
    implementation(project(":backend:common-security"))

    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    // M-01 DAST: OpenAPI spec for OWASP ZAP (zap-api-scan). Off unless SPRINGDOC_ENABLED=true (deploy/scripts/compose-tests/compose.dast.yml).
    // 3.0.x is the springdoc line built on Spring Boot 4.0.x; only -api, no swagger-ui.
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-api:3.0.3")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    runtimeOnly("org.flywaydb:flyway-database-postgresql")
    runtimeOnly("org.postgresql:postgresql")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.cloud:spring-cloud-starter-netflix-eureka-client")
    implementation("org.springframework.cloud:spring-cloud-starter-stream-kafka")
    // Boot 4 ships tracing/OTel auto-configuration in a dedicated starter.
    implementation(project(":backend:common-tracing"))

    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    // Architecture rules (P6 #20): protects the hexagonal layering of this reference service.
    testImplementation("com.tngtech.archunit:archunit-junit5:1.5.1")
}

// Each test process uses disposable databases and an independent key.
tasks.test {
    doFirst {
        environment("CONSENT_REFERENCE_KEY", HexFormat.of().formatHex(SecureRandom().generateSeed(32)))
    }
}
