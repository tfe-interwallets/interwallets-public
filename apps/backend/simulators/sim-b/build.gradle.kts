plugins {
    id("org.springframework.boot")
}

description = "Synthetic provider B (cursor pagination, ledger balance, epoch millis)"

dependencies {
    implementation(project(":backend:simulators:transfer-support"))
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-jdbc")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    runtimeOnly("org.flywaydb:flyway-database-postgresql")
    runtimeOnly("org.postgresql:postgresql")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    // Boot 4 ships tracing/OTel auto-configuration in a dedicated starter.
    implementation("org.springframework.boot:spring-boot-starter-opentelemetry")

    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.testcontainers:testcontainers-postgresql")
}
