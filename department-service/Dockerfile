# Build context is the repo root (see docker-compose.yml), because the
# Gradle wrapper and settings.gradle live there.

# ---- Stage 1: build the jar ----
FROM eclipse-temurin:25-jdk AS build
WORKDIR /app
COPY gradlew settings.gradle build.gradle gradle.properties ./
COPY gradle gradle
# settings.gradle includes every subproject, so Gradle needs each one's build file
COPY user-service/build.gradle user-service/
COPY department-service/build.gradle department-service/
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew
# Download dependencies first so this layer is cached between builds
RUN ./gradlew :department-service:dependencies --no-daemon > /dev/null 2>&1 || true
COPY department-service/src department-service/src
RUN ./gradlew :department-service:bootJar --no-daemon

# ---- Stage 2: run the jar ----
FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /app/department-service/build/libs/*.jar app.jar
EXPOSE 8082
ENTRYPOINT ["java", "-jar", "app.jar"]
