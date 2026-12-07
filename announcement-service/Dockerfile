# syntax=docker/dockerfile:1
# Build context is the repo root (see docker-compose.yml), because the
# Gradle wrapper and settings.gradle (which includes every service) live there.
# Topic 6 (Docker): multi-stage build = a big JDK image to build, a small JRE image to run.

# ---- Stage 1: build the jar ----
FROM eclipse-temurin:25-jdk AS build
WORKDIR /app
# Copy the whole build (.dockerignore keeps out build/, .gradle/, docs/, .env ...)
COPY . .
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew
# The cache mount keeps Gradle's downloaded dependencies between builds; "locked" = one build at a time uses it
RUN --mount=type=cache,target=/root/.gradle,sharing=locked ./gradlew :announcement-service:bootJar --no-daemon

# ---- Stage 2: run the jar ----
FROM eclipse-temurin:25-jre
# curl is only used by the Docker health check (GET /actuator/health)
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*
WORKDIR /app
# Don't run as root inside the container
RUN useradd --system --no-create-home spring
USER spring
COPY --from=build /app/announcement-service/build/libs/*.jar app.jar
EXPOSE 8085
ENTRYPOINT ["java", "-jar", "app.jar"]
