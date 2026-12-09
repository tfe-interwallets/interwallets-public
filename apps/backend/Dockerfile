# syntax=docker/dockerfile:1
FROM eclipse-temurin:25.0.5.1_2-jdk-noble AS build
WORKDIR /workspace

COPY --chmod=0755 gradlew ./
COPY gradle/ gradle/
COPY build.gradle.kts settings.gradle.kts gradle.properties ./
COPY apps/backend/ apps/backend/
COPY apps/ms-queries/ apps/ms-queries/
RUN --mount=type=cache,target=/root/.gradle,sharing=locked \
    ./gradlew :backend:eureka-server:bootJar --no-daemon \
    && cp apps/backend/eureka-server/build/libs/eureka-server-0.1.0-SNAPSHOT.jar /workspace/service.jar

FROM eclipse-temurin:25.0.5.1_2-jre-noble
WORKDIR /app

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

COPY --from=build --chmod=0444 /workspace/service.jar ./
USER 10001:10001
EXPOSE 8761
HEALTHCHECK --interval=10s --timeout=5s --start-period=30s --retries=20 \
    CMD ["bash", "-c", "exec 3<>/dev/tcp/127.0.0.1/8761"]
ENTRYPOINT ["java", "-jar", "service.jar"]
