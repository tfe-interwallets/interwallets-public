plugins {
    `java-library`
}

description = "Shared resource-server security (Keycloak JWT) as Spring Boot auto-configuration"

dependencies {
    // Every consumer is a resource server: exposing the starter keeps it out of each service's build file.
    api("org.springframework.boot:spring-boot-starter-security")
    api("org.springframework.boot:spring-boot-starter-oauth2-resource-server")

    // Servlet and reactive stacks are both supported; each service brings the one it runs on.
    compileOnly("jakarta.servlet:jakarta.servlet-api")
    compileOnly("org.springframework:spring-webmvc")
    compileOnly("org.springframework:spring-webflux")

    // Both stacks at test time, so the auto-configuration tests can start a servlet and a reactive context.
    testImplementation("jakarta.servlet:jakarta.servlet-api")
    testImplementation("org.springframework:spring-webmvc")
    testImplementation("org.springframework:spring-webflux")
}
