plugins {
    id("org.springframework.boot")
}

description = "Stateless query aggregation service"

dependencies {
    implementation(project(":backend:common-model"))

    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-oauth2-resource-server")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.cloud:spring-cloud-starter-netflix-eureka-client")
    implementation("org.springframework.cloud:spring-cloud-starter-loadbalancer")
    // Boot 4 ships tracing/OTel auto-configuration in a dedicated starter.
    implementation("org.springframework.boot:spring-boot-starter-opentelemetry")

    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
}
