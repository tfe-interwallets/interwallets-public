rootProject.name = "interwallets"

// Backend platform: one Gradle module per service so Nx can discover them from the root build.
include("backend")
project(":backend").projectDir = file("apps/backend")

include(
    "backend:keycloak-otp",
    "backend:common-model",
    "backend:common-security",
    "backend:common-tracing",
    "backend:eureka-server",
    "backend:api-gateway",
    "backend:consent-service",
    "backend:query-service",
    "backend:transfer-service",
    "backend:integration-service",
    "backend:audit-service",
    "backend:simulators",
    "backend:simulators:transfer-support",
    "backend:simulators:sim-a",
    "backend:simulators:sim-b",
    "backend:simulators:sim-c",
)

project(":backend:keycloak-otp").projectDir = file("apps/backend/keycloak-otp")
project(":backend:common-model").projectDir = file("apps/backend/common-model")
project(":backend:common-security").projectDir = file("apps/backend/common-security")
project(":backend:common-tracing").projectDir = file("apps/backend/common-tracing")
project(":backend:eureka-server").projectDir = file("apps/backend/eureka-server")
project(":backend:api-gateway").projectDir = file("apps/backend/api-gateway")
project(":backend:consent-service").projectDir = file("apps/backend/consent-service")
project(":backend:query-service").projectDir = file("apps/backend/query-service")
project(":backend:transfer-service").projectDir = file("apps/backend/transfer-service")
project(":backend:integration-service").projectDir = file("apps/backend/integration-service")
project(":backend:audit-service").projectDir = file("apps/backend/audit-service")
project(":backend:simulators").projectDir = file("apps/backend/simulators")
project(":backend:simulators:transfer-support").projectDir = file("apps/backend/simulators/transfer-support")
project(":backend:simulators:sim-a").projectDir = file("apps/backend/simulators/sim-a")
project(":backend:simulators:sim-b").projectDir = file("apps/backend/simulators/sim-b")
project(":backend:simulators:sim-c").projectDir = file("apps/backend/simulators/sim-c")
