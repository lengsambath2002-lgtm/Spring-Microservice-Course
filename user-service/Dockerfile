# Build context is the repo root (see docker-compose.yml), because the
# Gradle wrapper and settings.gradle live there.

# ---- Stage 1: build the jar ----
FROM eclipse-temurin:17-jdk AS build
WORKDIR /app
COPY gradlew settings.gradle build.gradle gradle.properties ./
COPY gradle gradle
COPY user-service/build.gradle user-service/
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew
# Download dependencies first so this layer is cached between builds
RUN ./gradlew :user-service:dependencies --no-daemon > /dev/null 2>&1 || true
COPY user-service/src user-service/src
RUN ./gradlew :user-service:bootJar --no-daemon

# ---- Stage 2: run the jar ----
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/user-service/build/libs/*.jar app.jar
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]
