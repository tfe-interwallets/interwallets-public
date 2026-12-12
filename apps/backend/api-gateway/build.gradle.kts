plugins {
    id("org.springframework.boot")
}

description = "Spring Cloud Gateway (WebFlux) entry point"

dependencies {
    implementation(project(":backend:common-model"))
    // Resource-server security (Keycloak JWT, audience, scopes and roles) as auto-configuration.
    implementation(project(":backend:common-security"))

    implementation("org.springframework.cloud:spring-cloud-starter-gateway-server-webflux")
    implementation("org.springframework.cloud:spring-cloud-starter-netflix-eureka-client")
    implementation("org.springframework.cloud:spring-cloud-starter-loadbalancer")
    implementation("org.springframework.cloud:spring-cloud-starter-circuitbreaker-reactor-resilience4j")
    implementation("org.springframework.boot:spring-boot-starter-data-redis-reactive")
    // Needed by the TokenRelay gateway filter (no oauth2 login is configured).
    implementation("org.springframework.security:spring-security-oauth2-client")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    // Boot 4 ships tracing/OTel auto-configuration in a dedicated starter.
    implementation("org.springframework.boot:spring-boot-starter-opentelemetry")

    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
}
