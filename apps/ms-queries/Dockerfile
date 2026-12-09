# syntax=docker/dockerfile:1
FROM eclipse-temurin:25.0.5.1_2-jdk-noble AS build
WORKDIR /app

COPY --chmod=0755 gradlew ./
COPY gradle/ gradle/
COPY build.gradle.kts settings.gradle.kts gradle.properties ./
COPY apps/ms-queries/ apps/ms-queries/
COPY apps/backend/ apps/backend/
RUN --mount=type=cache,target=/root/.gradle,sharing=locked \
    ./gradlew :ms-queries:bootJar --no-daemon \
    && cp apps/ms-queries/build/libs/*.jar /app/service.jar

FROM eclipse-temurin:25.0.5.1_2-jre-noble AS runtime
WORKDIR /app

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

COPY --from=build --chmod=0444 /app/service.jar ./
USER 10001:10001
EXPOSE 8081
HEALTHCHECK --interval=5s --timeout=3s --start-period=30s --retries=5 \
    CMD ["curl", "-fsS", "--max-time", "2", "-o", "/dev/null", "http://127.0.0.1:8081/actuator/health"]
ENTRYPOINT ["java", "-jar", "service.jar"]
