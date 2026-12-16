# syntax=docker/dockerfile:1
# Imagen de los servicios Spring Boot del backend (eureka-server, api-gateway, servicios de
# negocio y simuladores). Compila todos los bootJar en una etapa compartida y cada servicio
# toma el suyo mediante el build arg SERVICE, por ejemplo SERVICE=api-gateway.
FROM eclipse-temurin:25.0.5.1_2-jdk-noble AS build
WORKDIR /workspace

COPY --chmod=0755 gradlew ./
COPY gradle/ gradle/
COPY build.gradle.kts settings.gradle.kts gradle.properties ./
COPY apps/backend/ apps/backend/

RUN --mount=type=cache,target=/root/.gradle,sharing=locked \
    ./gradlew --no-daemon \
        :backend:keycloak-otp:jar \
        :backend:eureka-server:bootJar \
        :backend:api-gateway:bootJar \
        :backend:consent-service:bootJar \
        :backend:query-service:bootJar \
        :backend:transfer-service:bootJar \
        :backend:integration-service:bootJar \
        :backend:audit-service:bootJar \
        :backend:simulators:sim-a:bootJar \
        :backend:simulators:sim-b:bootJar \
        :backend:simulators:sim-c:bootJar \
    && mkdir -p /out \
    && for module in eureka-server api-gateway consent-service query-service transfer-service \
            integration-service audit-service; do \
         cp "apps/backend/${module}/build/libs/${module}-0.1.0-SNAPSHOT.jar" "/out/${module}.jar"; \
       done \
    && for module in sim-a sim-b sim-c; do \
         cp "apps/backend/simulators/${module}/build/libs/${module}-0.1.0-SNAPSHOT.jar" "/out/${module}.jar"; \
       done

FROM quay.io/keycloak/keycloak:26.8.2 AS keycloak-otp
COPY --from=build --chmod=0444 /workspace/apps/backend/keycloak-otp/build/libs/interwallets-otp.jar /opt/keycloak/providers/interwallets-otp.jar

FROM eclipse-temurin:25.0.5.1_2-jre-noble AS runtime
ARG SERVICE
WORKDIR /app

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

COPY --from=build --chmod=0444 /out/${SERVICE}.jar ./service.jar
USER 10001:10001
ENTRYPOINT ["java", "-jar", "service.jar"]
