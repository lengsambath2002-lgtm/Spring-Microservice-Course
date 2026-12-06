# Gradle

## Table of Contents
> 📚 **Topic 2 of 18** in [Topics (learning path)](../README.md#topics-learning-path) · ← Previous: [Introduction to Microservices](Microservices.md) · Next: [JPA / Hibernate](JPA-Hibernate.md) →

- [Understanding Gradle](#understanding-gradle)
  - [What is Gradle?](#what-is-gradle)
  - [Gradle vs. Maven](#gradle-vs-maven)
- [Gradle Basics](#gradle-basics)
  - [Gradle Installation](#gradle-installation)
  - [Build Script File](#build-script-file)
  - [Build Management](#build-management)
    - [Project Properties](#project-properties)
    - [Applying Plugins](#applying-plugins)
    - [Configuring Tasks](#configuring-tasks)
  - [Dependency Management](#dependency-management)
    - [Declaring Repositories](#declaring-repositories)
    - [Gradle Dependency Configurations](#gradle-dependency-configurations)
      - [implementation](#implementation)
      - [annotationProcessor](#annotationprocessor)
      - [compileOnly](#compileonly)
      - [runtimeOnly](#runtimeonly)
- [Spring Boot](#spring-boot)
  - [Spring Boot Gradle Plugin](#spring-boot-gradle-plugin)
  - [Spring Dependency Management Plugin](#spring-dependency-management-plugin)

---

## Understanding Gradle

### What is Gradle?

Gradle is a **build automation tool**. It turns your source code into a runnable program. It:
- **Compiles** Java code
- **Downloads dependencies** (libraries such as Spring Boot)
- **Runs tests**
- **Packages** the app (a `.jar` or `.war`)
- Runs custom **tasks** (deploy, generate code, and so on)

Build scripts are written as code in **Groovy** (`build.gradle`) or **Kotlin** (`build.gradle.kts`), not XML. Gradle is fast because it:
- **Builds incrementally**: it only rebuilds what changed
- Has a **build cache**: it reuses outputs from earlier builds
- Uses a **daemon**: a background process that keeps Gradle warm between builds

### Gradle vs. Maven

| | **Gradle** | **Maven** |
|---|---|---|
| Build file | `build.gradle` (Groovy/Kotlin code) | `pom.xml` (XML) |
| Style | Flexible, programmable | Strict conventions, declarative |
| Length | Short | Verbose |
| Speed | Faster (incremental builds, cache, daemon) | Slower |
| Learning curve | Steeper for advanced use | Easier, very standardized |
| Custom logic | Easy: write code in the script | Harder: usually needs a plugin |
| Used by | Android (default), Spring Boot, many modern projects | Many enterprise and legacy projects |

The same dependency in each:

```gradle
// Gradle
implementation 'org.springframework.boot:spring-boot-starter-web'
```
```xml
<!-- Maven -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-web</artifactId>
</dependency>
```

| Gradle | Maven equivalent |
|---|---|
| `.\gradlew build` | `mvn package` |
| `.\gradlew clean` | `mvn clean` |
| `.\gradlew test` | `mvn test` |
| `.\gradlew bootRun` | `mvn spring-boot:run` |
| `build/libs/` | `target/` |

---

## Gradle Basics

### Gradle Installation

**Option 1: the Gradle Wrapper (recommended).** This project already has it:
```
gradlew                                    ← Linux/macOS script
gradlew.bat                                ← Windows script
gradle/wrapper/gradle-wrapper.jar
gradle/wrapper/gradle-wrapper.properties   ← which Gradle version to use
```
The wrapper downloads the correct Gradle version automatically, so **you don't need to install Gradle**. Everyone on the team, and the Docker build, uses the same version.
```powershell
.\gradlew --version
.\gradlew build
```

**Option 2: install Gradle globally.**
- Windows: `choco install gradle` or `scoop install gradle`, or download it from gradle.org and add `bin` to your `PATH`
- macOS: `brew install gradle`
- Linux: `sdk install gradle` (SDKMAN)

```powershell
gradle --version
```
Gradle needs a **JDK** (Java 17+ for modern versions).

### Build Script File

| File | Purpose |
|---|---|
| `settings.gradle` | Project name, and which subprojects are part of the build |
| `build.gradle` | How to build: plugins, dependencies, tasks |
| `gradle.properties` | Settings and variables (for example `org.gradle.jvmargs=-Xmx2g`) |
| `gradle/wrapper/gradle-wrapper.properties` | Wrapper's Gradle version |

`settings.gradle`:
```gradle
rootProject.name = 'spring_microservice'
```

### Build Management

`user service/build.gradle`, section by section:

```gradle
plugins {                                                   // ① Applying plugins
    id 'java'
    id 'org.springframework.boot' version '4.2.0'
    id 'io.spring.dependency-management' version '1.1.7'
}

group = 'com.lsb'                                           // ② Project properties
version = '0.0.1-SNAPSHOT'
description = 'user service'

java {
    toolchain { languageVersion = JavaLanguageVersion.of(17) }
}

repositories { mavenCentral() }                             // ③ Repositories

dependencies {                                              // ④ Dependencies
    implementation 'org.springframework.boot:spring-boot-starter'
    implementation 'org.springframework.boot:spring-boot-starter-web'
    testImplementation 'org.springframework.boot:spring-boot-starter-test'
    testRuntimeOnly 'org.junit.platform:junit-platform-launcher'
}

tasks.named('test') {                                       // ⑤ Configuring tasks
    useJUnitPlatform()
}
```

#### Project Properties

Information about the project:
```gradle
group = 'com.lsb'                 // organization / package (like Maven groupId)
version = '0.0.1-SNAPSHOT'        // goes into the jar name: user_servicce-0.0.1-SNAPSHOT.jar
description = 'user service'
```

Custom properties:
```gradle
ext {
    lombokVersion = '1.18.36'
}
```
Or put them in `gradle.properties`:
```properties
appEnv=dev
```
and read them with `project.property('appEnv')`.

Show all properties with:
```powershell
.\gradlew properties
```

#### Applying Plugins

Plugins add **tasks and conventions** to a project:
```gradle
plugins {
    id 'java'                                          // core plugin: compileJava, test, jar...
    id 'org.springframework.boot' version '4.2.0'      // community plugin: needs a version
}
```

| Plugin | Adds |
|---|---|
| `java` | `compileJava`, `test`, `jar`, `build`, and the `src/main/java` layout |
| `java-library` | The `api` configuration for libraries |
| `application` | `run` task for plain Java apps |
| `org.springframework.boot` | `bootJar`, `bootRun`, `bootBuildImage` |
| `io.spring.dependency-management` | Dependency versions managed for you (BOM) |

#### Configuring Tasks

A **task** is one unit of work. Common tasks:

| Command | What it does |
|---|---|
| `.\gradlew tasks` | List available tasks |
| `.\gradlew clean` | Delete the `build/` folder |
| `.\gradlew compileJava` | Compile the code |
| `.\gradlew test` | Run tests |
| `.\gradlew build` | Compile, test and package |
| `.\gradlew bootJar` | Build an executable Spring Boot jar (the Dockerfile uses this) |
| `.\gradlew bootRun` | Run the app |
| `.\gradlew build -x test` | Build but skip tests |

Configuring an existing task:
```gradle
tasks.named('test') {
    useJUnitPlatform()            // use JUnit 5
}

tasks.named('bootJar') {
    archiveFileName = 'app.jar'   // fixed jar name
}
```

Creating a custom task:
```gradle
tasks.register('hello') {
    group = 'custom'
    description = 'Prints a greeting'
    doLast {
        println "Hello from ${project.name} v${version}"
    }
}
```
```powershell
.\gradlew hello
```

Task dependencies:
```gradle
tasks.register('deploy') {
    dependsOn 'bootJar'           // runs bootJar first
    doLast { println 'Deploying...' }
}
```

### Dependency Management

#### Declaring Repositories

Repositories tell Gradle **where to download libraries from**:
```gradle
repositories {
    mavenCentral()                                       // most common
    google()                                             // Android libraries
    mavenLocal()                                         // ~/.m2/repository
    maven { url 'https://repo.spring.io/milestone' }     // custom / milestone repo
}
```
Downloaded libraries are cached in `~/.gradle/caches`.

Every dependency is written as `group:name:version`:
```gradle
implementation 'com.google.guava:guava:33.0.0-jre'
```

#### Gradle Dependency Configurations

A **configuration** decides **when** a dependency is available (compile time, runtime or tests) and whether it goes into the final jar.

| Configuration | Compile time | Runtime / in jar | Typical use |
|---|---|---|---|
| `implementation` | ✅ | ✅ | Most libraries |
| `compileOnly` | ✅ | ❌ | Lombok, provided APIs |
| `runtimeOnly` | ❌ | ✅ | JDBC drivers |
| `annotationProcessor` | Runs during compile | ❌ | Lombok, MapStruct |
| `testImplementation` | ✅ (tests) | ✅ (tests) | JUnit, Mockito |
| `testRuntimeOnly` | ❌ | ✅ (tests) | JUnit platform launcher |

##### implementation

Needed to **compile and to run**. It's packaged in the jar.
```gradle
implementation 'org.springframework.boot:spring-boot-starter-web'
implementation 'org.springframework.boot:spring-boot-starter-data-jpa'
```
Other modules that depend on this one **can't see** its `implementation` dependencies. This keeps the API clean and builds faster. (`api`, from the `java-library` plugin, does expose them.)

##### annotationProcessor

Tools that **generate code during compilation** from annotations:
```gradle
compileOnly 'org.projectlombok:lombok'
annotationProcessor 'org.projectlombok:lombok'   // generates getters/setters from @Data

annotationProcessor 'org.mapstruct:mapstruct-processor:1.6.3'
annotationProcessor 'org.springframework.boot:spring-boot-configuration-processor'
```
Lombok needs **both** lines: `compileOnly` so your code can use its annotations, and `annotationProcessor` so it can generate the code.

##### compileOnly

Needed **only while compiling**. It's not in the jar.
```gradle
compileOnly 'org.projectlombok:lombok'
```
Use it when something only matters at compile time, or when the runtime environment already provides it (for example `jakarta.servlet-api` on an external Tomcat).

##### runtimeOnly

**Not needed to compile**, only to run:
```gradle
runtimeOnly 'com.mysql:mysql-connector-j'
runtimeOnly 'org.postgresql:postgresql'
runtimeOnly 'com.h2database:h2'
```
Your code talks to JPA/JDBC interfaces and never imports MySQL classes directly. It only needs the driver when it runs.

##### A realistic example
```gradle
dependencies {
    implementation 'org.springframework.boot:spring-boot-starter-web'
    implementation 'org.springframework.boot:spring-boot-starter-data-jpa'

    compileOnly 'org.projectlombok:lombok'
    annotationProcessor 'org.projectlombok:lombok'

    runtimeOnly 'com.mysql:mysql-connector-j'

    testImplementation 'org.springframework.boot:spring-boot-starter-test'
    testRuntimeOnly 'org.junit.platform:junit-platform-launcher'
}
```

Show the dependency tree with:
```powershell
.\gradlew dependencies --configuration runtimeClasspath
```

---

## Spring Boot

### Spring Boot Gradle Plugin

```gradle
id 'org.springframework.boot' version '4.2.0'
```

It adds:

| Feature | Description |
|---|---|
| `bootJar` task | Builds an **executable "fat" jar** containing your code, all dependencies and an embedded Tomcat. You run it with `java -jar app.jar`. |
| `bootRun` task | Runs the app directly: `.\gradlew bootRun` |
| `bootBuildImage` task | Builds a Docker image **without a Dockerfile** (Cloud Native Buildpacks) |
| Main class detection | Finds your `@SpringBootApplication` class automatically |
| Works with other plugins | When `io.spring.dependency-management` is applied, it uses the Boot version's BOM |

```powershell
.\gradlew bootJar         # → build\libs\user_servicce-0.0.1-SNAPSHOT.jar
.\gradlew bootRun
.\gradlew bootBuildImage --imageName=lsb23/user-service:0.0.1
```

`jar` vs `bootJar`:
- `jar` produces a **plain jar** with only your classes. It can't run on its own.
- `bootJar` produces an **executable jar** that includes everything.

### Spring Dependency Management Plugin

```gradle
id 'io.spring.dependency-management' version '1.1.7'
```

This plugin is why dependencies have **no version numbers**:
```gradle
implementation 'org.springframework.boot:spring-boot-starter-web'   // no version!
```

It imports Spring Boot's **BOM (Bill of Materials)**, a curated list of library versions tested together. Spring Boot 4.2.0 gets matching versions of Spring Framework, Jackson, Tomcat, Hibernate, MySQL driver and so on.

Benefits:
- **No version conflicts**: all libraries are compatible with each other
- **Easy upgrades**: change only the Boot plugin version
- **Shorter build file**

Overriding a managed version:
```gradle
ext['jackson.version'] = '2.18.2'
```

Importing another BOM, for example **Spring Cloud** (needed for an API Gateway):
```gradle
ext {
    set('springCloudVersion', "2026.0.0")   // matches Spring Boot 4.2
}

dependencyManagement {
    imports {
        mavenBom "org.springframework.cloud:spring-cloud-dependencies:${springCloudVersion}"
    }
}

dependencies {
    implementation 'org.springframework.cloud:spring-cloud-starter-gateway-server-webmvc'  // no version
}
```

**Alternative without the plugin:** Gradle's built-in `platform()` does the same job:
```gradle
dependencies {
    implementation platform('org.springframework.boot:spring-boot-dependencies:4.2.0')
    implementation 'org.springframework.boot:spring-boot-starter-web'
}
```

---

## How Gradle connects to Docker in this project

```
build.gradle ──► ./gradlew bootJar ──► build/libs/*.jar ──► Dockerfile ──► image ──► docker compose up
```

That's why each Dockerfile copies `gradlew`, `gradle/`, `build.gradle` and `settings.gradle`, and then runs `./gradlew bootJar`.
