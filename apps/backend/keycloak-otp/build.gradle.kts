plugins {
    java
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(21)
}

dependencies {
    testRuntimeOnly("org.keycloak:keycloak-common:26.8.2") { isTransitive = false }
    testRuntimeOnly("jakarta.ws.rs:jakarta.ws.rs-api")
    for (artifact in listOf("keycloak-core", "keycloak-server-spi", "keycloak-server-spi-private")) {
        val coordinate = "org.keycloak:$artifact:26.8.2"
        compileOnly(coordinate) { isTransitive = false }
        testImplementation(coordinate) { isTransitive = false }
    }
}

tasks.jar {
    archiveFileName.set("interwallets-otp.jar")
}
