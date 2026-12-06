# ---- Stage 1: build the jar ----
FROM eclipse-temurin:25-jdk AS build
WORKDIR /app
COPY gradlew settings.gradle build.gradle gradle.properties ./
COPY gradle gradle
# settings.gradle includes every subproject, so Gradle needs each one's build file
COPY user-service/build.gradle user-service/
COPY department-service/build.gradle department-service/
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew
RUN ./gradlew :dependencies --no-daemon > /dev/null 2>&1 || true
COPY src src
RUN ./gradlew :bootJar --no-daemon

# ---- Stage 2: run the jar ----
FROM eclipse-temurin:25-jre
LABEL authors="lsb23"
WORKDIR /app
COPY --from=build /app/build/libs/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
