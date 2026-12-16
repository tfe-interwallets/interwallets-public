description = "Shared transfer receipt and idempotency rules for synthetic providers"

dependencies {
    implementation("org.springframework:spring-jdbc")
    implementation("org.springframework:spring-web")
}

// The shared implementation is exercised by both providers against their own PostgreSQL schema.
tasks.named<JacocoReport>("jacocoTestReport") {
    for (provider in listOf("sim-a", "sim-b")) {
        val simulator = project(":backend:simulators:$provider")
        mustRunAfter("${simulator.path}:test")
        executionData(simulator.layout.buildDirectory.file("jacoco/test.exec"))
    }
}
