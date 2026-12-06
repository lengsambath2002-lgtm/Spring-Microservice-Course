# Spring Cloud Config Server

## Table of Contents
> 📚 **Topic 11 of 18** in [Topics (learning path)](../README.md#topics-learning-path) · ← Previous: [API Gateway](API-Gateway.md) · Next: [Circuit Breaker + Distributed Tracing](Circuit-Breaker-Tracing.md) →

1. [Understanding Spring Cloud](#1-understanding-spring-cloud)
   - [What is Spring Cloud?](#what-is-spring-cloud)
   - [Why use Spring Cloud?](#why-use-spring-cloud)
   - [What are Spring Cloud components?](#what-are-spring-cloud-components)
   - [Release trains and Spring Boot compatibility](#release-trains-and-spring-boot-compatibility)
2. [Understanding Externalized Configuration](#2-understanding-externalized-configuration)
   - [What is Spring Cloud Config?](#what-is-spring-cloud-config)
   - [What is Externalized Configuration?](#what-is-externalized-configuration)
   - [Benefits of using Externalized Configuration](#benefits-of-using-externalized-configuration)
   - [Understanding Spring Cloud Config Server](#understanding-spring-cloud-config-server)
   - [Understanding Spring Cloud Config Client](#understanding-spring-cloud-config-client)
   - [Refreshing configuration at runtime](#refreshing-configuration-at-runtime)
3. [Understanding Environment Repository](#3-understanding-environment-repository)
   - [What is an Environment Repository?](#what-is-an-environment-repository)
   - [Understanding Git Backend](#understanding-git-backend)
   - [Understanding File System Backend](#understanding-file-system-backend)
   - [Understanding Encryption and Decryption](#understanding-encryption-and-decryption)
4. [Config Server in This Project](#4-config-server-in-this-project)

> **Version (verified):** **Spring Cloud 2026.0.0** is built on **Spring Boot 4.2.0**, which matches this project. It includes Spring Cloud Config 5.1.0, Gateway 5.1.0, OpenFeign 5.1.0, Netflix (Eureka) 5.1.0 and Circuit Breaker 5.1.0.

---

## 1. Understanding Spring Cloud

### What is Spring Cloud?

**Spring Cloud** is a collection of projects, built on **Spring Boot**, that provides ready-made solutions for the **common problems of distributed systems and microservices**: configuration, service discovery, routing, load balancing, resilience, messaging and more.

- Spring Boot = build **one** service quickly
- Spring Cloud = make **many** services **work together**

```
┌────────────────────────────────────────────────────────────────┐
│                         Spring Cloud                           │
│  Config · Discovery · Gateway · LoadBalancer · OpenFeign ·     │
│  Circuit Breaker · Stream · Bus · Function · Kubernetes · ...  │
├────────────────────────────────────────────────────────────────┤
│                         Spring Boot                            │
│     auto-configuration · starters · embedded server · actuator │
├────────────────────────────────────────────────────────────────┤
│                       Spring Framework                         │
└────────────────────────────────────────────────────────────────┘
```

It mostly **integrates existing tools** (Netflix Eureka, Resilience4j, HashiCorp Consul/Vault, Kafka, RabbitMQ, Kubernetes) behind **Spring-style abstractions**, configured with annotations and properties.

### Why use Spring Cloud?

Microservices bring problems that a single application doesn't have:

| Problem | Spring Cloud solution |
|---|---|
| Configuration spread across many services and environments | **Spring Cloud Config** |
| Services must find each other (dynamic IPs, scaling) | **Spring Cloud Netflix Eureka**, Consul, Zookeeper, Kubernetes |
| Single entry point, routing, cross-cutting concerns | **Spring Cloud Gateway** |
| Spread load across instances | **Spring Cloud LoadBalancer** |
| Easy service-to-service HTTP calls | **Spring Cloud OpenFeign** |
| Failing services cause cascading failures | **Spring Cloud Circuit Breaker** (Resilience4j) |
| Event-driven communication | **Spring Cloud Stream** (Kafka, RabbitMQ) |
| Broadcast config changes / events to all instances | **Spring Cloud Bus** |
| Secrets management | **Spring Cloud Vault** |
| Running on Kubernetes | **Spring Cloud Kubernetes** |

Benefits:
- **Proven patterns** (from Netflix and others) instead of building them yourself
- **Consistent programming model**: annotations, properties, starters
- **Less boilerplate**: most features work with a dependency and a few properties
- **Pluggable**: swap Eureka for Consul, or Git for Vault, with little code change
- **Tested together**: release trains guarantee compatible versions

### What are Spring Cloud components?

| Component | Purpose | Starter |
|---|---|---|
| **Spring Cloud Config** | Centralized, externalized configuration (server + client) | `spring-cloud-config-server`, `spring-cloud-starter-config` |
| **Spring Cloud Netflix (Eureka)** | Service registry and discovery | `spring-cloud-starter-netflix-eureka-server` / `-client` |
| **Spring Cloud Gateway** | API gateway: routing, filters | `spring-cloud-starter-gateway-server-webflux` / `-webmvc` |
| **Spring Cloud LoadBalancer** | Client-side load balancing | `spring-cloud-starter-loadbalancer` |
| **Spring Cloud OpenFeign** | Declarative HTTP clients | `spring-cloud-starter-openfeign` |
| **Spring Cloud Circuit Breaker** | Circuit breaker abstraction (Resilience4j, Spring Retry) | `spring-cloud-starter-circuitbreaker-resilience4j` |
| **Spring Cloud Stream** | Event-driven microservices with message brokers | `spring-cloud-stream-binder-kafka` / `-rabbit` |
| **Spring Cloud Bus** | Broadcast events (e.g., config refresh) via a broker | `spring-cloud-starter-bus-amqp` / `-kafka` |
| **Spring Cloud Function** | Business logic as functions (serverless, streams) | `spring-cloud-function-context` |
| **Spring Cloud Consul** | Discovery + config with HashiCorp Consul | `spring-cloud-starter-consul-discovery` / `-config` |
| **Spring Cloud Vault** | Secrets from HashiCorp Vault | `spring-cloud-starter-vault-config` |
| **Spring Cloud Kubernetes** | Discovery/config via Kubernetes APIs (ConfigMaps, Secrets) | `spring-cloud-starter-kubernetes-client-*` |
| **Spring Cloud Contract** | Consumer-driven contract testing | `spring-cloud-starter-contract-verifier` |
| **Spring Cloud Task** | Short-lived microservices (batch jobs) | `spring-cloud-starter-task` |
| ~~Spring Cloud Sleuth~~ | ~~Distributed tracing~~ | Replaced by **Micrometer Tracing** (Spring Boot 3+) |
| ~~Netflix Hystrix, Ribbon, Zuul~~ | ~~Circuit breaker, LB, gateway~~ | Replaced by Resilience4j, LoadBalancer, Gateway |

How they fit together:
```
                         ┌───────────────────┐
                         │  Config Server    │ :8888  ← Git repo (config)
                         └─────────┬─────────┘
                                   │ config at startup
 Client ──► ┌────────────┐   ┌─────┴──────────────────────────┐
            │  Gateway   │──►│ user-service   order-service   │ ──Feign + LoadBalancer + CircuitBreaker──►
            │  :8080     │   └─────┬──────────────────────────┘
            └─────┬──────┘         │ register / discover
                  └────────────────┤
                         ┌─────────▼─────────┐
                         │  Eureka :8761     │
                         └───────────────────┘
```

### Release trains and Spring Boot compatibility

Spring Cloud projects are released together as a **release train**, managed by one BOM: `spring-cloud-dependencies`.

| Release train | Codename | Spring Boot |
|---|---|---|
| **2026.0.x** | – | **4.2.x** ← this project |
| 2025.1.x | Oakwood | 4.0.x |
| 2025.0.x | Northfields | 3.5.x |
| 2024.0.x | Moorgate | 3.4.x |
| 2023.0.x | Leyton | 3.2.x / 3.3.x |
| 2022.0.x | Kilburn | 3.0.x / 3.1.x |
| 2021.0.x | Jubilee | 2.6.x / 2.7.x |
| Hoxton, Greenwich… | (old letter names) | 2.x / 1.x |

Always check the compatibility table at **spring.io/projects/spring-cloud**. A mismatch fails at startup (*"Spring Boot [x] is not compatible with this Spring Cloud release train"*).

Gradle:
```gradle
ext {
    set('springCloudVersion', "2026.0.0")
}

dependencies {
    implementation 'org.springframework.cloud:spring-cloud-starter-config'   // no version: from the BOM
}

dependencyManagement {
    imports {
        mavenBom "org.springframework.cloud:spring-cloud-dependencies:${springCloudVersion}"
    }
}
```

---

## 2. Understanding Externalized Configuration

### What is Externalized Configuration?

**Externalized configuration** means keeping configuration **outside the application code and artifact** (jar/image), and supplying it at runtime.

Configuration = everything that **differs between environments** or may **change without changing code**:
- Database URLs, usernames, passwords
- URLs of other services, ports
- Feature flags (`feature.new-checkout=true`)
- Timeouts, pool sizes, log levels
- API keys, secrets

**The "Twelve-Factor App" rule (factor III, Config):** *store config in the environment, strictly separated from code.*

```
❌ Hard-coded / built into the jar:          ✅ Externalized:
   jar(dev)  ≠ jar(test) ≠ jar(prod)            same jar/image everywhere
   rebuild for every change                      config supplied at runtime
                                                 ┌── dev config
                          one image  ───────────►├── test config
                                                 └── prod config
```

**Externalized configuration in plain Spring Boot** (no Spring Cloud). Sources in order of priority (higher overrides lower):
| Priority | Source |
|---|---|
| Highest | Command-line arguments `--server.port=9090` |
| ↑ | `SPRING_APPLICATION_JSON` |
| ↑ | OS environment variables `SERVER_PORT=9090` |
| ↑ | `application-{profile}.properties/yml` **outside** the jar (`./config/`) |
| ↑ | `application.properties/yml` outside the jar |
| ↑ | `application-{profile}.properties/yml` **inside** the jar |
| Lowest | `application.properties/yml` inside the jar |

This works for one service. With **20 services × 4 environments**, it becomes hard to manage. That's where **Spring Cloud Config** comes in.

### What is Spring Cloud Config?

**Spring Cloud Config** provides **server-side and client-side support for externalized configuration in a distributed system**. It gives you **one central place** to manage configuration for **all services in all environments**.

Two parts:
| Part | Role |
|---|---|
| **Config Server** | A Spring Boot app that **serves configuration** over HTTP, reading it from an **environment repository** (Git, file system, Vault, JDBC…) |
| **Config Client** | Library in each microservice that **fetches its configuration** from the Config Server at startup and adds it to the Spring `Environment` |

```
   ┌──────────────────────────────────────┐
   │  Git repository  (config-repo)       │
   │   application.yml          ← all     │
   │   user-service.yml         ← one app │
   │   user-service-prod.yml    ← app+env │
   │   api-gateway.yml                    │
   └──────────────────┬───────────────────┘
                      │ clone / pull
                      ▼
   ┌──────────────────────────────────────┐
   │  Config Server  :8888                │  GET /user-service/prod
   │  @EnableConfigServer                 │
   └───────▲───────────────────▲──────────┘
           │ startup: fetch    │ startup: fetch
   ┌───────┴────────┐   ┌──────┴─────────┐
   │ user-service   │   │ api-gateway    │   spring.config.import=configserver:...
   │ (profile prod) │   │                │
   └────────────────┘   └────────────────┘
```

### Benefits of using Externalized Configuration

| Benefit | Explanation |
|---|---|
| **Build once, deploy anywhere** | Same jar/Docker image in dev, test and prod; only config differs |
| **Centralized management** | All services' config in one place (one Git repo), not scattered over servers |
| **Change without rebuilding** | Edit config → restart or refresh the service; no new build or image |
| **Version control and audit** | With Git: history of every change (who, when, why), code review via pull requests, easy **rollback** (`git revert`) |
| **Environment-specific settings** | Profiles (`dev`, `test`, `prod`) per service |
| **Shared configuration** | Common settings (e.g., Eureka URL, logging) defined once in `application.yml` for all services |
| **Security** | Secrets kept out of source code; stored **encrypted** (`{cipher}…`) or in Vault |
| **Runtime refresh** | With `@RefreshScope` / Spring Cloud Bus, change values (feature flags, log levels) **without restarting** |
| **Consistency** | Fewer "works in test, fails in prod" config mistakes |

Trade-offs: the Config Server becomes a **critical dependency** at startup (run several instances, use `fail-fast` + retry, or `optional:`), and it's one more service to operate and secure.

### Understanding Spring Cloud Config Server

#### 1. Create the project
New Spring Boot app `config-server` (start.spring.io → dependency **Config Server**).

`build.gradle`:
```gradle
plugins {
    id 'java'
    id 'org.springframework.boot' version '4.2.0'
    id 'io.spring.dependency-management' version '1.1.7'
}

ext {
    set('springCloudVersion', "2026.0.0")
}

dependencies {
    implementation 'org.springframework.cloud:spring-cloud-config-server'
    implementation 'org.springframework.boot:spring-boot-starter-actuator'
}

dependencyManagement {
    imports {
        mavenBom "org.springframework.cloud:spring-cloud-dependencies:${springCloudVersion}"
    }
}
```

#### 2. Enable it
```java
package com.lsb.config_server;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.config.server.EnableConfigServer;

@SpringBootApplication
@EnableConfigServer
public class ConfigServerApplication {
    public static void main(String[] args) {
        SpringApplication.run(ConfigServerApplication.class, args);
    }
}
```

#### 3. Configure the repository
`application.yml` (Git backend; details in [section 3](#understanding-git-backend)):
```yaml
server:
  port: 8888                       # conventional Config Server port

spring:
  application:
    name: config-server
  cloud:
    config:
      server:
        git:
          uri: https://github.com/<your-account>/config-repo
          default-label: main
          clone-on-start: true
```

#### 4. Config repository files
```
config-repo/
├── application.yml              # shared by ALL services, all profiles
├── application-prod.yml         # shared by all services in "prod"
├── user-service.yml             # user-service, all profiles
├── user-service-dev.yml         # user-service, profile "dev"
├── user-service-prod.yml        # user-service, profile "prod"
└── api-gateway.yml
```
File name = `{application}-{profile}.yml`, where `{application}` = the client's `spring.application.name`.

`application.yml` (shared):
```yaml
management:
  endpoints:
    web:
      exposure:
        include: health,info,refresh
eureka:
  client:
    service-url:
      defaultZone: http://discovery-server:8761/eureka/
```
`user-service.yml`:
```yaml
server:
  port: 8081
app:
  welcome-message: Hello from Config Server (default)
  max-users: 100
```
`user-service-prod.yml`:
```yaml
app:
  welcome-message: Hello from PRODUCTION
  max-users: 10000
spring:
  datasource:
    url: jdbc:mysql://prod-db:3306/userdb
    password: '{cipher}AQB7...'      # encrypted (see section 3)
```

#### 5. Config Server HTTP endpoints
| Endpoint | Returns |
|---|---|
| `/{application}/{profile}` | JSON with all matching property sources |
| `/{application}/{profile}/{label}` | Same, for a Git branch/tag/commit (`label`) |
| `/{application}-{profile}.yml` | Merged config as YAML |
| `/{application}-{profile}.properties` | Merged config as properties |
| `/{label}/{application}-{profile}.yml` | Merged YAML for a label |
| `/{application}/{profile}/{label}/{path}` | A plain text file (e.g., `nginx.conf`, `logback.xml`) |

```powershell
Invoke-RestMethod http://localhost:8888/user-service/prod
Invoke-RestMethod http://localhost:8888/user-service-prod.yml
Invoke-RestMethod http://localhost:8888/user-service/dev/main
```
Response of `/user-service/prod`:
```json
{
  "name": "user-service",
  "profiles": ["prod"],
  "label": "main",
  "version": "a1b2c3d4...",                       // Git commit ID
  "propertySources": [
    { "name": ".../user-service-prod.yml", "source": { "app.welcome-message": "Hello from PRODUCTION", "app.max-users": 10000 } },
    { "name": ".../application-prod.yml",  "source": { ... } },
    { "name": ".../user-service.yml",      "source": { "server.port": 8081, "app.max-users": 100 } },
    { "name": ".../application.yml",       "source": { "eureka.client.service-url.defaultZone": "..." } }
  ]
}
```
**Precedence** (top wins): `{app}-{profile}` > `application-{profile}` > `{app}` > `application`.

#### 6. Securing the Config Server
Config often contains secrets. Protect the server:
```gradle
implementation 'org.springframework.boot:spring-boot-starter-security'
```
```yaml
spring:
  security:
    user:
      name: config-user
      password: ${CONFIG_SERVER_PASSWORD}
```
Clients then use `spring.cloud.config.username` / `password`. Keep the server on the internal network only.

### Understanding Spring Cloud Config Client

#### 1. Dependency
Add to each microservice:
```gradle
ext {
    set('springCloudVersion', "2026.0.0")
}
dependencies {
    implementation 'org.springframework.cloud:spring-cloud-starter-config'
    implementation 'org.springframework.boot:spring-boot-starter-actuator'      // for /actuator/refresh
}
dependencyManagement {
    imports {
        mavenBom "org.springframework.cloud:spring-cloud-dependencies:${springCloudVersion}"
    }
}
```

#### 2. Configure: `spring.config.import`
The service keeps only a **minimal local config**: its name and where the Config Server is.

`application.yml` (in the service):
```yaml
spring:
  application:
    name: user-service                                     # → fetches user-service*.yml
  profiles:
    active: ${SPRING_PROFILES_ACTIVE:dev}                  # → also user-service-dev.yml
  config:
    import: "optional:configserver:${CONFIG_SERVER_URL:http://localhost:8888}"
```
| Value | Behavior if Config Server is unreachable |
|---|---|
| `configserver:http://...` | **Startup fails** |
| `optional:configserver:http://...` | Starts with local config only (warning) |

> Older tutorials use **`bootstrap.yml`** with `spring.cloud.config.uri`. That legacy mechanism is disabled by default since Spring Cloud 2020.0. Use **`spring.config.import`** (re-enable bootstrap only with `spring-cloud-starter-bootstrap`).

#### 3. Client properties
| Property | Purpose |
|---|---|
| `spring.config.import` | Location of the Config Server |
| `spring.application.name` | `{application}` part of the file name |
| `spring.profiles.active` | `{profile}` part |
| `spring.cloud.config.label` | Git branch/tag (e.g., `main`, `v1.2`) |
| `spring.cloud.config.name` | Override the app name used for lookup (comma-separated for several) |
| `spring.cloud.config.username` / `password` | Basic auth for a secured server |
| `spring.cloud.config.fail-fast` | Fail startup if server unreachable (default false) |
| `spring.cloud.config.retry.*` | Retry connecting (needs `spring-retry`): `max-attempts`, `initial-interval`, `multiplier` |
| `spring.cloud.config.request-read-timeout` | Read timeout |
| `spring.cloud.config.discovery.enabled` | Find the Config Server via **Eureka** (`service-id: config-server`) instead of a URL |

Retry while the Config Server is starting (common in Docker Compose):
```yaml
spring:
  config:
    import: "configserver:http://config-server:8888"
  cloud:
    config:
      fail-fast: true
      retry:
        max-attempts: 10
        initial-interval: 2000
        multiplier: 1.5
```
```gradle
implementation 'org.springframework.retry:spring-retry'
```

#### 4. Use the values
Exactly like local properties:
```java
@RestController
public class ConfigDemoController {

    @Value("${app.welcome-message:default message}")
    private String welcomeMessage;

    @GetMapping("/config")
    public Map<String, Object> config() {
        return Map.of("welcomeMessage", welcomeMessage);
    }
}
```
Type-safe binding (recommended):
```java
@ConfigurationProperties(prefix = "app")
public record AppProperties(String welcomeMessage, int maxUsers) {}

@SpringBootApplication
@ConfigurationPropertiesScan
public class UserServiceApplication { ... }
```

Startup log confirms where config came from:
```
Fetching config from server at : http://localhost:8888
Located environment: name=user-service, profiles=[prod], label=null, version=a1b2c3d4, state=null
```

**Precedence between remote and local:** by default, properties from the Config Server **override** the service's own `application.yml`. (Command-line args and env vars can still override if the server allows it: `spring.cloud.config.override-none` / `allow-override` set in the repo.)

### Refreshing configuration at runtime

Config is loaded **at startup**. To pick up changes **without restarting**:

**1. `@RefreshScope` + `/actuator/refresh` (one instance)**
```java
@RestController
@RefreshScope                         // bean is re-created after a refresh
public class ConfigDemoController {
    @Value("${app.welcome-message}")
    private String welcomeMessage;
    ...
}
```
```yaml
management:
  endpoints:
    web:
      exposure:
        include: refresh
```
```powershell
# 1. change user-service.yml in Git, commit, push
# 2. tell the service to reload:
Invoke-RestMethod -Method Post http://localhost:8081/actuator/refresh
# → ["app.welcome-message"]   (changed keys)
```
- `@ConfigurationProperties` beans are **rebound automatically** on refresh (no `@RefreshScope` needed)
- Some settings (e.g., `server.port`, datasource URL) still need a restart

**2. Spring Cloud Bus (all instances at once)**
With 10 instances, calling `/actuator/refresh` on each isn't practical. **Spring Cloud Bus** connects services through a message broker (RabbitMQ/Kafka): one call refreshes **all**:
```gradle
implementation 'org.springframework.cloud:spring-cloud-starter-bus-amqp'   // or -bus-kafka
```
```powershell
Invoke-RestMethod -Method Post http://localhost:8081/actuator/busrefresh
```
```
POST /actuator/busrefresh ──► RabbitMQ ──► user-service #1, #2, #3, api-gateway ... (all refresh)
```

**3. Fully automatic: Git webhook**
Add `spring-cloud-config-monitor` to the Config Server → it exposes `/monitor`. Configure a GitHub/GitLab **webhook** to call it on push → the server publishes a refresh event on the Bus → services refresh automatically.
```
git push ──► GitHub webhook ──► Config Server /monitor ──► Bus ──► all services refresh
```

---

## 3. Understanding Environment Repository

### What is an Environment Repository?

The **environment repository** is the **storage backend** where the Config Server reads configuration from. The server implements `EnvironmentRepository`, which turns a request `(application, profile, label)` into an `Environment` (a list of property sources).

```
Request: application=user-service, profile=prod, label=main
                │
                ▼
   ┌───────────────────────────┐
   │  EnvironmentRepository    │ ──► Git / File system / Vault / JDBC / ...
   └───────────────────────────┘
                │
                ▼
   Environment { propertySources: [user-service-prod.yml, application-prod.yml, ...] }
```

| Concept | Maps to | Example |
|---|---|---|
| `{application}` | Client's `spring.application.name` | `user-service` |
| `{profile}` | Client's active profile(s) | `prod` |
| `{label}` | Version: Git **branch, tag or commit** | `main`, `v1.0`, `a1b2c3d` |

**Available backends:**
| Backend | Activation | Notes |
|---|---|---|
| **Git** (default) | `spring.cloud.config.server.git.uri` | Versioning, audit, rollback; the most popular |
| **File system** ("native") | profile `native` | Local folders; simple, good for dev/testing and Docker volumes |
| **Vault** | profile `vault` | HashiCorp Vault: secrets with access control |
| **JDBC** | profile `jdbc` | Properties stored in a database table |
| **Redis** | profile `redis` | Properties in Redis |
| **AWS S3 / Parameter Store / Secrets Manager** | profiles `awss3`, `awsparamstore`, `awssecretsmanager` | AWS-native |
| **SVN** | profile `subversion` | Subversion |
| **Composite** | profile `composite` | Combine several (e.g., Git for config + Vault for secrets) |

### Understanding Git Backend

The default backend. The Config Server **clones the Git repository** to a local directory and reads files from it; `label` = branch/tag/commit.

**Why Git:**
- Every change is **versioned** (who, when, what, why)
- **Code review** of config changes via pull requests
- **Rollback** with `git revert`
- **Branches/tags** per release (`label=v1.2`)
- Distributed and familiar to developers

#### Basic configuration
```yaml
spring:
  cloud:
    config:
      server:
        git:
          uri: https://github.com/<your-account>/config-repo
          default-label: main          # branch used when the client gives no label
          clone-on-start: true         # clone at startup (fail fast if repo is wrong)
          force-pull: true             # discard local changes in the clone
          timeout: 10                  # seconds for Git HTTP operations
          refresh-rate: 30             # don't fetch from remote more than once every 30 s
          basedir: /tmp/config-repo    # where to clone (default: temp dir)
```
> GitHub's default branch is `main`. If the server looks for `master`, you get "No such label: master". Set `default-label: main`.

#### Private repositories
HTTPS with a **personal access token**:
```yaml
spring:
  cloud:
    config:
      server:
        git:
          uri: https://github.com/<your-account>/config-repo-private
          username: <your-account>
          password: ${GIT_TOKEN}          # personal access token, from env var, never in Git
```
SSH key:
```yaml
spring:
  cloud:
    config:
      server:
        git:
          uri: git@github.com:<your-account>/config-repo-private.git
          ignore-local-ssh-settings: true
          private-key: ${GIT_SSH_KEY}
          host-key-algorithm: ssh-ed25519
          strict-host-key-checking: false
```

#### Repository layout options
**Folders per application** with `search-paths`:
```
config-repo/
├── application.yml
├── user-service/
│   ├── user-service.yml
│   └── user-service-prod.yml
└── api-gateway/
    └── api-gateway.yml
```
```yaml
git:
  uri: https://github.com/<your-account>/config-repo
  search-paths: '{application}'        # look in a folder named after the app
```

**One repository per application** (URI placeholders):
```yaml
git:
  uri: https://github.com/<your-account>/{application}-config
```

**Multiple repositories by pattern:**
```yaml
git:
  uri: https://github.com/<your-account>/config-repo           # default
  repos:
    payments:
      pattern: payment-*                                       # payment-service, payment-worker...
      uri: https://github.com/<your-account>/payments-config
```

#### Local Git repository (learning without GitHub)
```powershell
mkdir D:\config-repo; cd D:\config-repo
git init -b main
# create user-service.yml etc.
git add . ; git commit -m "initial config"
```
```yaml
git:
  uri: file:///D:/config-repo        # local Git repo (changes must be committed!)
  default-label: main
```

#### How the Git backend works at request time
```
GET /user-service/prod/main
  1. git fetch (if refresh-rate allows) + checkout "main" in the local clone
  2. find files: user-service-prod.yml, application-prod.yml, user-service.yml, application.yml
  3. return them as property sources (+ commit ID as "version")
```

### Understanding File System Backend

The **native** profile reads config **directly from folders** on the server's file system (or the classpath). **No Git** involved: no versioning, changes are picked up immediately.

```yaml
server:
  port: 8888
spring:
  profiles:
    active: native                                   # ← activates the file system backend
  cloud:
    config:
      server:
        native:
          search-locations: file:./config-repo, classpath:/config
```
| Location | Example |
|---|---|
| Folder on disk | `file:./config-repo`, `file:/opt/config`, `file:///D:/config-repo` (Windows) |
| Inside the server's jar | `classpath:/config` (put files in `src/main/resources/config/`) |
| Per-application subfolders | `file:./config-repo/{application}` |
| Per-profile subfolders | `file:./config-repo/{profile}` |

**With Docker**: mount the folder as a volume:
```yaml
services:
  config-server:
    build: ./config-server
    image: lsb23/config-server:0.0.1
    ports:
      - "8888:8888"
    environment:
      SPRING_PROFILES_ACTIVE: native
      SPRING_CLOUD_CONFIG_SERVER_NATIVE_SEARCH_LOCATIONS: file:/config-repo
    volumes:
      - ./config-repo:/config-repo:ro       # bind mount, read-only
    networks: [backend]
```

**Git vs. file system:**
| | Git | File system (native) |
|---|---|---|
| Versioning / audit / rollback | ✅ | ❌ (unless the folder is itself managed by Git) |
| Labels (branch/tag) | ✅ | ❌ (label ignored, or used as a subfolder) |
| Setup | Needs a Git repo + credentials | Just a folder |
| Change visibility | After commit (+ push for remote) | Immediately on save |
| Best for | **Production**, teams | **Local development**, demos, tests, containers with mounted config |

### Understanding Encryption and Decryption

Config often contains **secrets** (DB passwords, API keys). Storing them in **plain text in Git** is dangerous: anyone with repo access sees them, and they stay in Git history forever.

Spring Cloud Config can store values **encrypted** with the prefix **`{cipher}`**. The Config Server **decrypts** them before sending them to clients (over a protected internal connection).

```
config-repo (Git):                         Config Server                    Client receives
password: '{cipher}AQB7f3...'  ──read──►   decrypts with key  ──HTTP──►   password: secret123
```

#### Symmetric encryption (one shared key)
**1. Set the key** on the Config Server, **never in Git**:
```powershell
# environment variable (recommended)
$env:ENCRYPT_KEY = "my-very-long-random-secret-key-at-least-32-chars"
```
or in the server's `application.yml` (only for local learning):
```yaml
encrypt:
  key: ${ENCRYPT_KEY}
```

**2. Encrypt a value** with the server's `/encrypt` endpoint:
```powershell
Invoke-RestMethod -Method Post -Uri http://localhost:8888/encrypt -Body 'secret123' -ContentType 'text/plain'
# → 682bc583f4641835fa2db009355293665d2647dade3375c0ee201de2a49f7bda
```

**3. Store it in the config repo** with the `{cipher}` prefix:
```yaml
# user-service-prod.yml
spring:
  datasource:
    username: userapp
    password: '{cipher}682bc583f4641835fa2db009355293665d2647dade3375c0ee201de2a49f7bda'
```
```properties
# .properties: no quotes
spring.datasource.password={cipher}682bc583f4641835fa2db009355293665d2647dade3375c0ee201de2a49f7bda
```
> ⚠️ In **YAML the value must be quoted** (`'{cipher}...'`), otherwise `{` starts a YAML map.

**4. Check decryption:**
```powershell
Invoke-RestMethod -Method Post -Uri http://localhost:8888/decrypt -Body '682bc583f46...' -ContentType 'text/plain'
# → secret123
Invoke-RestMethod http://localhost:8888/user-service/prod     # shows the decrypted value
```
If decryption fails (wrong key), the value is returned as `invalid.<property>` with `<n/a>`.

#### Asymmetric encryption (public/private key pair)
More secure: the **public key encrypts**, only the **private key** (on the server) decrypts. Anyone can encrypt, but only the server can decrypt.

**1. Create a keystore** with the JDK's `keytool`:
```powershell
keytool -genkeypair -alias configkey -keyalg RSA -keysize 2048 `
  -dname "CN=Config Server,OU=Dev,O=LSB,C=KH" `
  -keypass changeit -keystore config-server.jks -storepass changeit -validity 3650
```

**2. Configure the server:**
```yaml
encrypt:
  key-store:
    location: classpath:/config-server.jks     # or file:/secrets/config-server.jks
    password: ${KEYSTORE_PASSWORD}
    alias: configkey
    secret: ${KEY_PASSWORD}
```
Then use `/encrypt` and `{cipher}` exactly as before.

| | Symmetric | Asymmetric (RSA) |
|---|---|---|
| Keys | One shared secret | Public (encrypt) + private (decrypt) |
| Setup | Easy: `ENCRYPT_KEY` | Keystore file |
| Security | Key leak = encrypt and decrypt | Public key can be shared safely |
| Performance | Faster | Slower (rarely matters for config) |

#### Server-side vs. client-side decryption
| Mode | Setting | Effect |
|---|---|---|
| **Server-side** (default) | – | Server decrypts; client receives plain values (protect the server with HTTPS + auth) |
| **Client-side** | Server: `spring.cloud.config.server.encrypt.enabled=false` | Server sends `{cipher}...` as-is; **each client** needs the key and decrypts |

#### Security tips
- 🔑 Keep `ENCRYPT_KEY` / keystore passwords in **env vars or a secrets manager**, never in Git
- 🔒 Protect the Config Server (`/encrypt`, `/decrypt`, and the config endpoints) with **Spring Security** and keep it **internal**
- 🌐 Use **HTTPS** between clients and the server (decrypted values travel over the network)
- 🗝️ For serious secret management, use **Spring Cloud Vault** (composite: Git for config + Vault for secrets)
- 🚫 Remember: once a plain-text secret is committed to Git, it's in the history. **Rotate it**.

---

## 4. Config Server in This Project

Today, config lives in each service's `application.properties` and in `docker-compose.yml` environment variables (`SERVER_PORT`, `USER_SERVICE_URL`).

Target:
```
D:\spring microservice\
├── config-server\                ← new Spring Boot app (@EnableConfigServer, :8888)
├── config-repo\                  ← config files (native backend via Docker volume, or a Git repo)
│   ├── application.yml           ← shared (actuator, logging, zipkin, eureka...)
│   ├── user-service.yml
│   ├── user-service-docker.yml
│   ├── spring-microservice.yml
│   └── spring-microservice-docker.yml
├── user service\                 ← spring-cloud-starter-config + spring.config.import
└── (root) spring-microservice    ← spring-cloud-starter-config + spring.config.import
```

| Step | Change |
|---|---|
| 1 | Create `config-server` (Spring Boot 4.2 + Spring Cloud **2026.0.0**, `spring-cloud-config-server`, port 8888) + Dockerfile |
| 2 | Create `config-repo/` with shared and per-service YAML files (move `server.port`, `USER_SERVICE_URL`, app properties there) |
| 3 | Both services: add the Spring Cloud BOM, `spring-cloud-starter-config`, `spring-boot-starter-actuator`; set `spring.application.name` + `spring.config.import=optional:configserver:${CONFIG_SERVER_URL:http://localhost:8888}` |
| 4 | `docker-compose.yml`: add `config-server` (native profile, volume `./config-repo`), set `CONFIG_SERVER_URL=http://config-server:8888` and `SPRING_PROFILES_ACTIVE=docker` for services; `depends_on` with healthcheck |
| 5 | Add a `/config` endpoint with `@RefreshScope`; change a value in `config-repo`; `POST /actuator/refresh` → new value without restart |
| 6 | Encrypt a demo secret with `/encrypt`, store as `'{cipher}…'`, verify the service receives the decrypted value |

See also: [Microservices.md](Microservices.md) (Externalized Configuration) · [Service-Discovery.md](Service-Discovery.md) · [API-Gateway.md](API-Gateway.md) · [Keycloak.md](Keycloak.md)
