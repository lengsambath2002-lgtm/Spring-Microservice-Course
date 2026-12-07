# Company Portal — Walkthrough by Slide + Interview Q&A

How the Company Portal project uses each of the 18 course slide decks, what we implemented, how it works
at runtime, and a list of interview questions (developer with ~2 years of experience) answered with
this project as the example.

> Slide decks: Google Drive folder "Spring Microservice" (01 Introduction to Microservices … 18 Kafka).
> Design notes: [Mini-Project-Company-Portal.md](Mini-Project-Company-Portal.md) · Run guide: [../README.md](../README.md)

## Contents
1. [The project in one picture](#1-the-project-in-one-picture)
2. [One request from start to end](#2-one-request-from-start-to-end)
3. [Slide by slide: what we implemented](#3-slide-by-slide-what-we-implemented)
4. [Slides vs. our project (what changed in Spring Boot 4)](#4-slides-vs-our-project-what-changed-in-spring-boot-4)
5. [Problems we hit while building it (good interview stories)](#5-problems-we-hit-while-building-it-good-interview-stories)
6. [Interview Q&A (2 years experience)](#6-interview-qa-2-years-experience)

---

## 1. The project in one picture

**Story:** "LSB Company" needs an internal portal. Employees browse the directory and request leave,
managers approve or reject, HR manages data and publishes announcements, and everyone gets notified.

```
                                   ┌────────────────────┐
                    login (OIDC)   │     Keycloak       │  realm "company"
   Browser / Postman ─────────────►│  :8180             │  alice (EMPLOYEE) · bob (MANAGER) · hana (HR_ADMIN)
         │                         └─────────┬──────────┘
         │ Bearer JWT                        │ public keys (JWKS)
         ▼                                   ▼
 ┌───────────────────┐   lb://…   ┌────────────────────┐        ┌──────────────────────┐
 │   api-gateway     │──────────► │ employee-service   │◄─Feign─│   leave-service      │
 │   :8080           │            │ :8081  employee_db │        │   :8083  leave_db    │
 │ routes, JWT check │──────────► ├────────────────────┤        │ circuit breaker      │
 └───────┬───────────┘            │ department-service │        └─────────┬────────────┘
         │                        │ :8082 department_db│                  │ LeaveRequested / LeaveDecided
         │                        └────────────────────┘                  ▼
         │                        ┌────────────────────┐         ┌──────────────────┐
         └──────────────────────► │ announcement-svc   │         │    RabbitMQ      │
                                  │ :8085              │         └────────┬─────────┘
                                  └─────────┬──────────┘                  ▼
                                            │ Kafka            ┌──────────────────────┐
                                            └─────────────────►│ notification-service │
                                                               │ :8084 (listens only) │
                                                               └──────────────────────┘
 Platform: config-server :8888 · discovery-server (Eureka) :8761 · Zipkin :9411 · PostgreSQL :5432
```

| Service | Port | Job | Main slides |
|---|---|---|---|
| config-server | 8888 | Serves `config-repo/*.yml` to all services | 12 |
| discovery-server | 8761 | Eureka registry: "where is employee-service?" | 13 |
| api-gateway | 8080 | Single entry point, routing, first JWT check | 14, 08, 09 |
| employee-service | 8081 | Employee directory, `/me`, manager lookup | 04–07 |
| department-service | 8082 | Departments CRUD | 04–07 |
| leave-service | 8083 | Leave requests, business rules, Feign + circuit breaker, publishes events | 11, 15, 17 |
| notification-service | 8084 | Listens to RabbitMQ + Kafka and "notifies" (logs) | 16, 17, 18 |
| announcement-service | 8085 | Publishes announcements to Kafka | 18 |

**Communication styles**

| From → To | Style | Why |
|---|---|---|
| Client → gateway → services | Sync REST | The user waits for an answer |
| leave-service → employee-service | Sync Feign + circuit breaker | Must know who the employee and their manager are |
| leave-service → notification-service | Async RabbitMQ | Notification can happen later; leave-service must not wait |
| announcement-service → notification-service (and future consumers) | Async Kafka | Many consumers, messages are kept and can be replayed |

---

## 2. One request from start to end

**"Alice requests 5 days of vacation, Bob approves it."** This one flow touches almost every slide.

```
 1. Alice ──(username/password)──► Keycloak                       → access token (JWT, signed RS256)
 2. Alice ──POST /api/leaves + Bearer JWT──► api-gateway :8080
 3. gateway: JWT valid? (signature via JWKS, expiry, issuer)       → no: 401 stops here
 4. gateway: route Path=/api/leaves/** → lb://leave-service        → asks Eureka for an instance
 5. leave-service: JWT valid? + @PreAuthorize("hasRole('EMPLOYEE')") → no: 403
 6. leave-service: @Valid body, endDate ≥ startDate, not in past   → 400
 7. leave-service: overlap query in leave_db                       → 409
 8. leave-service ──Feign GET /api/employees/me (same JWT)──► employee-service
       └─ wrapped in Retry + CircuitBreaker; if employee-service is down → fallback EmployeeDto.unknown()
 9. leave-service ──Feign GET /api/employees/3/manager──► employee-service   → Bob
10. save LeaveRequest(status = PENDING)                            → 201 Created
11. AFTER the DB commit: publish LeaveRequestedEvent to RabbitMQ exchange "portal.exchange",
    routing key "leave.requested"
12. RabbitMQ routes it (binding "leave.*") to queue "notification.leave"
13. notification-service @RabbitListener → log "🔔 To bob@lsb.com: Alice Smith requested VACATION leave …"
14. Bob: GET /api/leaves/team → PUT /api/leaves/1/approve
15. leave-service checks Bob is THIS employee's manager (else 403), status PENDING (else 409)
16. publish LeaveDecidedEvent ("leave.decided") → notification "Your leave request #1 was APPROVED"
17. Every hop carried the same traceId → Zipkin shows gateway → leave → employee → notification
```

---

## 3. Slide by slide: what we implemented

Each slide below has four parts: **slide idea** · **what we built** (files) · **how it works** · **where to see it**.

### 01. Introduction to Microservices
- **Slide idea:** split a big monolith into small services that are deployed and scaled independently; each owns its data; services talk over APIs or events.
- **What we built:** 8 Spring Boot services, each in its own folder with its own `build.gradle`, `Dockerfile`, port and (for 3 of them) its own database: `employee_db`, `department_db`, `leave_db` (created by `docker/postgres/init.sh`).
- **How it works:**
  - **Database per service:** employee-service stores only `departmentId` (a number), never a foreign key into department_db. leave-service stores `employeeId`/`managerId` plus a *copy* of the name and email, so it still works when employee-service is down.
  - **No shared library:** event records (`LeaveRequestedEvent`, `AnnouncementPublishedEvent`) are copied into each service that uses them, so each service can be changed and deployed alone.
  - **Package layout per service:** `controller` / `service` / `repository` / `entity` / `dto` / `client` / `messaging` / `config` / `exception`.
- **See it:** `docker compose ps` → 13 containers; Eureka dashboard http://localhost:8761.

### 02. Docker Deployment (includes Docker Compose)
- **Slide idea:** package an app and its runtime into an image; run it as a container; Compose starts many containers together.
- **What we built:**
  - One **multi-stage Dockerfile** per service: stage 1 `eclipse-temurin:25-jdk` runs `./gradlew :leave-service:bootJar`; stage 2 `eclipse-temurin:25-jre` only copies the jar → small image, no build tools in production.
  - `RUN --mount=type=cache,target=/root/.gradle,sharing=locked` keeps downloaded dependencies between builds.
  - Runs as a **non-root user** (`useradd spring`), installs `curl` only for the health check.
  - `docker-compose.yml`: 13 containers, one `backend` network, named volumes (`pg-data`, `rabbit-data`, `kafka-data`), **health checks** and `depends_on: condition: service_healthy` to control start order (infrastructure → config-server → discovery-server → business services → gateway).
  - **YAML anchors** (`x-spring-env: &spring-env`) share env vars between services.
  - Secrets come from `.env` (git-ignored); `.env.example` is committed. `.dockerignore` keeps `.env`, `build/`, `docs/` out of the image.
  - JVM memory capped (`JAVA_TOOL_OPTIONS=-Xmx192m …`) so 13 containers fit in a 4 GB Docker Desktop.
- **How it works:** containers reach each other by **service name** (`jdbc:postgresql://postgres:5432/...`, `http://keycloak:8080`) on the Compose network; only the gateway (8080) and admin UIs are published to the host.
- **See it:** `docker compose up -d --build`, `docker compose logs -f notification-service`.

### 03. Gradle (1)
- **Slide idea:** build tool, `build.gradle`, plugins, dependencies, configurations (`implementation`, `testImplementation`, `compileOnly`, `runtimeOnly`), the wrapper.
- **What we built:**
  - `gradlew` wrapper (Gradle 9) so everybody uses the same version.
  - Each service's `build.gradle` uses the Spring Boot plugin and `io.spring.dependency-management`.
  - Configurations used: `implementation` (starters), `runtimeOnly 'org.postgresql:postgresql'` (driver only at runtime), `compileOnly` + `annotationProcessor` (Lombok), `testImplementation`, `testRuntimeOnly 'com.h2database:h2'`, `developmentOnly` (devtools).
- **See it:** `./gradlew :leave-service:dependencies`.

### 04. JPA / Hibernate (1) — entities and mapping
- **Slide idea:** JPA is a specification, Hibernate the implementation; map classes to tables with `@Entity`, `@Id`, `@GeneratedValue`, `@Column`.
- **What we built:** `Department`, `Employee`, `LeaveRequest` entities.
  - `@GeneratedValue(strategy = IDENTITY)` → Postgres generates ids.
  - `@Column(nullable = false, unique = true, length = …)` → constraints (unique `email`, unique department `code`).
  - `@Enumerated(EnumType.STRING)` for `LeaveType` / `LeaveStatus` (stores "PENDING", not 0 — safe if the enum order changes).
  - `@CreationTimestamp` for `createdAt`.
  - `ddl-auto: update` creates the tables (fine for a course; use Flyway/Liquibase in production).
- **Best practices in the code:** no Lombok `@Data` on entities (its `equals/hashCode/toString` touch every field and lazy relations); protected no-args constructor for JPA; `@Setter(AccessLevel.NONE)` on the id.

### 05. JPA / Hibernate (3) — relationships, fetching, transactions
- **Slide idea:** `@ManyToOne`, `@OneToMany`, `FetchType.LAZY` vs `EAGER`, the persistence context, dirty checking, transactions.
- **What we built:**
  - `Employee.manager` is `@ManyToOne(fetch = LAZY) @JoinColumn(name = "manager_id")` — a **self-relation** (manager is also an employee).
  - Across services there is **no relation**, only an id (`departmentId`), because the data is in another database.
  - `@Transactional(readOnly = true)` on read methods; writes rely on **dirty checking**: in `update()` we change fields and return — no `save()` call, Hibernate writes the changes at commit.
  - `open-in-view: false` so lazy loading can't happen silently in the controller.

### 06. Spring Data JPA
- **Slide idea:** repositories without implementation, derived query methods, `@Query`, paging and sorting.
- **What we built:**
  - **Derived queries:** `existsByCode`, `existsByCodeAndIdNot`, `findByKeycloakId`, `existsByManagerId`, `findByManagerIdAndStatusOrderByStartDate`.
  - **JPQL `@Query`** for the leave overlap rule: two ranges overlap when `start1 <= end2 AND end1 >= start2`, counting only PENDING/APPROVED.
  - **Specifications** (`JpaSpecificationExecutor`) for optional filters in the directory: `inDepartment(id)` and `nameContains(text)` are added only when given.
  - **Paging/sorting:** `GET /api/employees?page=0&size=5&sort=lastName` → `Pageable`; JSON shape fixed with `@EnableSpringDataWebSupport(pageSerializationMode = VIA_DTO)` → `{ content: [...], page: {...} }`.

### 07. Spring Boot Testing
- **Slide idea:** JUnit 5, Mockito, `@SpringBootTest`, slices (`@WebMvcTest`, `@DataJpaTest`), MockMvc.
- **What we built (68 tests, `./gradlew build`):**

| Test type | Example | What it proves |
|---|---|---|
| Unit (Mockito, no Spring) | `LeaveServiceTest`, `EmployeeServiceTest` | Business rules: dates, overlap → 409, only the manager approves, fallback still saves |
| `@DataJpaTest` (H2) | `LeaveRequestRepositoryTest` | The overlap query, derived queries, unique constraint |
| `@WebMvcTest` + MockMvc | `LeaveControllerTest` | Status codes 201/400/401/403, JSON shape, validation errors |
| Security in tests | `jwt().authorities(...)` | Role rules without a real Keycloak |
| Small Spring context | `EmployeeLookupTest` | The **real** `@Retry` + `@CircuitBreaker` annotations: 3 attempts, circuit OPEN, 404 not retried |

- A fixed `Clock` bean makes "today" predictable in tests. `src/test/resources/application.yml` turns off config-server/Eureka/Zipkin so tests run alone.

### 08. OAuth2 (and OpenID Connect)
- **Slide idea:** roles (resource owner, client, authorization server, resource server), access tokens, grant types (authorization code + PKCE, client credentials, password — deprecated).
- **What we built:**
  - **Authorization server:** Keycloak. **Resource servers:** every business service **and** the gateway (`spring-boot-starter-security-oauth2-resource-server`).
  - **Clients:** `portal-web` (public, Authorization Code + PKCE for a UI/Postman), `portal-dev` (password grant — dev only, so the course can get tokens with one curl).
  - **Token check:** signature with Keycloak's public keys (`jwk-set-uri`), expiry, and issuer (`issuer-uri`). Stateless: no session, CSRF disabled (no cookies).
  - **Two layers:** gateway rejects missing/invalid tokens (401); each service checks roles (403). The gateway forwards the `Authorization` header unchanged.
  - **Token relay** service-to-service: `FeignConfig.bearerTokenRelay()` copies the caller's JWT onto every Feign request.

### 09. Keycloak
- **Slide idea:** realm, clients, roles, users, run with Docker, import a realm, use roles in Spring.
- **What we built:**
  - `docker/keycloak/company-realm.json` imported at start (`start-dev --import-realm`): realm `company`, roles `EMPLOYEE`, `MANAGER`, `HR_ADMIN`, users `alice`, `bob`, `hana` with **fixed user ids**, so the JWT `sub` matches `employee.keycloak_id` → `GET /api/employees/me` works.
  - `KeycloakRoleConverter`: Keycloak puts roles in `realm_access.roles`; Spring expects authorities → we map `MANAGER` → `ROLE_MANAGER`, then `@PreAuthorize("hasRole('MANAGER')")` works.
  - **Issuer problem solved:** Postman gets tokens from `localhost:8180`, containers call `keycloak:8080`. `KC_HOSTNAME=http://localhost:8180` makes every token's `iss` the same; services download keys from the internal URL and validate the issuer against the public URL.

### 10. Gradle (2) — multi-project builds
- **Slide idea:** multi-project builds, `settings.gradle`, sharing versions, running tasks per project.
- **What we built:** one root build; `settings.gradle` `include`s all services. Shared versions in `gradle.properties` (`springCloudVersion=2026.0.0`, `resilience4jVersion=2.4.0`, `springdocVersion`). Spring Cloud **BOM** (`mavenBom "org.springframework.cloud:spring-cloud-dependencies:${springCloudVersion}"`) picks matching versions, so `spring-cloud-*` lines have no version.
- **Commands:** `./gradlew build` (all), `./gradlew :leave-service:test` (one), `./gradlew :leave-service:bootRun`.

### 11. FeignClient
- **Slide idea:** declarative HTTP client — write an interface with `@FeignClient`, Spring generates the implementation; compared with RestTemplate (blocking, more code) and WebClient (reactive).
- **What we built:** `leave-service/.../client/EmployeeClient.java`
  ```java
  @FeignClient(name = "employee-service", path = "/api/employees")   // no url!
  public interface EmployeeClient {
      @GetMapping("/me")           EmployeeDto me();
      @GetMapping("/{id}/manager") EmployeeDto getManager(@PathVariable("id") Long id);
  }
  ```
  - **Difference from the slide:** the slide uses `url = "http://localhost:8081/…"`. We give only `name`, so **Spring Cloud LoadBalancer asks Eureka** for the address (slide 13). Moving or scaling employee-service needs no code change.
  - `@EnableFeignClients` on `LeaveServiceApplication`; timeouts in `config-repo/leave-service.yml` (`connect-timeout: 2000`, `read-timeout: 3000`).
  - A `RequestInterceptor` forwards the JWT; `feign-micrometer` passes the trace id.
  - `EmployeeDto` is leave-service's **own** view of the employee JSON (unknown fields ignored).

### 12. Spring Cloud Config Server
- **Slide idea:** externalize configuration in one place; services fetch it at startup.
- **What we built:**
  - `config-server` with `@EnableConfigServer`, profile `native`, reading the folder `config-repo/` (mounted read-only in Docker).
  - `config-repo/application.yml` = settings **shared** by all (Eureka URL, Zipkin, actuator, JWT issuer, JPA defaults). `config-repo/<service>.yml` = per service (port, datasource, RabbitMQ, Kafka, routes, resilience4j).
  - Each service's own `application.yml` has only its **name** and `spring.config.import: configserver:${CONFIG_SERVER_URL:http://localhost:8888}`.
  - Values like `${DB_HOST:localhost}` mean "env var, or default for local runs" — the same file works in Docker and in the IDE.
- **See it:** http://localhost:8888/leave-service/default.

### 13. Service Discovery (Eureka)
- **Slide idea:** services register their address; clients look up by name; client-side load balancing.
- **What we built:** `discovery-server` (`@EnableEurekaServer`, does not register itself). Every service has `spring-cloud-starter-netflix-eureka-client` and registers with `prefer-ip-address: true`. Feign (`name = "employee-service"`) and the gateway (`lb://employee-service`) resolve through Eureka + Spring Cloud LoadBalancer (round robin).
- **Note:** after a restart, the caller's cached registry can be up to ~1 minute old → short 503s ("No servers available") until it refreshes.

### 14. API Gateway (Spring Cloud Gateway)
- **Slide idea:** single entry point; routes, predicates, filters; cross-cutting concerns (security, CORS, logging).
- **What we built:** `api-gateway` (reactive, WebFlux). Routes in `config-repo/api-gateway.yml`:
  ```yaml
  - id: leave-service
    uri: lb://leave-service
    predicates: [ Path=/api/leaves/** ]
  ```
  - First security check (`SecurityWebFilterChain`): every `/api/**` needs a valid JWT.
  - Only port 8080 is published → clients can't bypass the gateway.
  - Custom `ReactiveJwtDecoder` with a 10-second DNS cache so a restarted Keycloak (new container IP) is found again.
  - One Swagger UI for all services at http://localhost:8080/swagger-ui.html (dropdown per service; `/xxx-service/v3/api-docs` routes).

### 15. Circuit Breaker + Distributed Tracing
- **Slide idea:** CLOSED → OPEN → HALF_OPEN states; Resilience4j (`@CircuitBreaker` + `fallbackMethod`, Retry, RateLimiter, Bulkhead, TimeLimiter); tracing with trace/span ids and Zipkin (the slide shows Sleuth).
- **What we built:**
  - `leave-service/.../service/EmployeeLookup.java` — every call to employee-service:
    ```java
    @Retry(name = "employee-service", fallbackMethod = "meFallback")
    @CircuitBreaker(name = "employee-service")
    public EmployeeDto me() { return client.me(); }
    ```
    Order: **Retry( CircuitBreaker( Feign call ) )**. 3 attempts; after ≥50% of the last 10 calls fail (min 5), the circuit **OPENs** for 10 s, then **HALF_OPEN** lets 3 test calls through.
  - **Fallback = degrade, don't fail:** `EmployeeDto.unknown()` → the leave is still saved as PENDING with the name from the JWT; the manager is filled in later, when Alice next opens `/api/leaves/me` (feature F8).
  - **404 is not a failure:** `FeignException$NotFound` is in `ignore-exceptions` (no retry, doesn't open the circuit) and the fallback rethrows it as a 400 "not linked to an employee".
  - Circuit state visible at `/actuator/health` (`register-health-indicator: true`).
  - **Tracing:** `spring-boot-starter-zipkin` (Micrometer Tracing + Brave) in every service, `management.tracing.sampling.probability: 1.0`. The trace id travels in HTTP headers (gateway, Feign) **and** in RabbitMQ/Kafka message headers (`observation-enabled: true`). Logs show `[service,traceId,spanId]`.
- **See it:** stop employee-service, request leave → still 201; Zipkin http://localhost:9411 → one trace across 4 services.

### 16. Message Brokers
- **Slide idea:** sync vs async, point-to-point vs publish/subscribe, why a broker (decoupling, buffering, retry), RabbitMQ vs Kafka.
- **What we built — and why two brokers:**

| | RabbitMQ (leave events) | Kafka (announcements) |
|---|---|---|
| Model | Smart broker routes messages to queues; a message is removed once consumed | Append-only log; messages are **kept**; each consumer group tracks its own offset |
| Our use | Command-like notifications with routing + retry + **dead-letter queue** | Event stream many services can read, **replay** from the start |
| Producer | leave-service | announcement-service |
| Consumer | notification-service (queue `notification.leave`) | notification-service (group `notification-service`) |

- **Reliability detail:** leave-service publishes **after the DB transaction commits** (`TransactionSynchronization.afterCommit`) so we never announce a leave that was rolled back. (Full solution = Transactional Outbox, a stretch goal.)
- **Fire-and-forget:** if RabbitMQ is down the leave is still saved; the error is logged.

### 17. RabbitMQ
- **Slide idea:** AMQP, exchange types (direct, topic, fanout), queues, bindings, routing keys, acknowledgements, DLQ.
- **What we built:**
  ```
  leave-service ──► portal.exchange (topic) ──"leave.requested"──► notification.leave ──► @RabbitListener
                                            ──"leave.decided"───►   (binding "leave.*")
                    failed 3×  ──► portal.dlx (direct) ──► notification.leave.dlq
  ```
  - Producer knows only exchange + routing key (`RabbitConfig` in leave-service). Consumer owns queue, binding and DLQ (`RabbitConfig` in notification-service).
  - **JSON** with `JacksonJsonMessageConverter`; the `__TypeId__` header carries a short id (`leaveRequested`) mapped to each service's own class → no shared classes.
  - One queue, two message types: class-level `@RabbitListener` + two `@RabbitHandler` methods chosen by payload type.
  - **Retry then DLQ:** `listener.simple.retry` (3 attempts, 1 s → 2 s), `default-requeue-rejected: false` → after 3 failures the message goes to `notification.leave.dlq` (tested by publishing "this is not json").
  - Spring Boot 4.2 note: the RabbitMQ starter is now **`spring-boot-starter-rabbitmq`** (`spring-boot-starter-amqp` became the generic AMQP 1.0 client).
- **See it:** http://localhost:15672 → Exchanges / Queues.

### 18. Kafka
- **Slide idea:** topics, partitions, offsets, producers, consumer groups, retention, KRaft (no ZooKeeper).
- **What we built:**
  - Kafka 4.4 in **KRaft** mode, two listeners: `kafka:29092` for containers, `localhost:9092` for the host.
  - `KafkaTopicConfig`: topic `company.announcements`, **3 partitions**, 1 replica (one broker).
  - `AnnouncementPublisher`: `kafkaTemplate.send(topic, key = audience, event)` → same audience → same partition → **ordered**. `acks: all`. JSON via `JacksonJsonSerializer`. Returns **202 Accepted** (processing is async).
  - `AnnouncementListener`: `@KafkaListener(topics = "company.announcements", groupId = "notification-service")`; `auto-offset-reset: earliest` → a **new** group replays everything.
  - **Poison-pill protection:** `ErrorHandlingDeserializer` wraps the JSON deserializer; `DefaultErrorHandler` retries twice then skips the record and logs it.
- **See it:** `POST /api/announcements` as hana → `docker compose logs notification-service | grep 📢` shows partition and offset.

---

## 4. Slides vs. our project (what changed in Spring Boot 4)

The slides were made for Spring Boot 2/3. The ideas are the same; some names changed.

| Topic | Slide shows | Our project (Spring Boot 4.2 / Java 25) | Why |
|---|---|---|---|
| Feign | `@FeignClient(name, url = "http://localhost:8081")` | `@FeignClient(name = "employee-service")`, no url | Eureka + LoadBalancer find the address |
| Calling services | `RestTemplate` + `@CircuitBreaker` in the controller | Feign + `EmployeeLookup` service with `@Retry` + `@CircuitBreaker` | Resilience in one place, controller stays thin |
| Tracing | Spring Cloud **Sleuth** | **Micrometer Tracing** (`spring-boot-starter-zipkin`), `management.tracing.export.zipkin.endpoint` | Sleuth does not exist for Boot 3+ |
| Resilience4j | `resilience4j-spring-boot2/3` + `spring-boot-starter-aop` | `resilience4j-spring-boot4` + `spring-boot-starter-aspectj` | Renamed for Boot 4 |
| RabbitMQ | `spring-boot-starter-amqp`, `Jackson2JsonMessageConverter` | `spring-boot-starter-rabbitmq`, `JacksonJsonMessageConverter` (Jackson 3) | Boot 4.2 split AMQP 1.0 and RabbitMQ |
| Kafka JSON | `JsonSerializer` / `JsonDeserializer` | `JacksonJsonSerializer` / `JacksonJsonDeserializer` | Jackson 3 |
| Resource server | `spring-boot-starter-oauth2-resource-server` | `spring-boot-starter-security-oauth2-resource-server` | Renamed in Boot 4 |
| Gateway | `spring-cloud-starter-gateway`, `spring.cloud.gateway.routes` | `spring-cloud-starter-gateway-server-webflux`, `spring.cloud.gateway.server.webflux.routes` | Gateway 5 split webflux/webmvc |
| Tests | `@WebMvcTest` from `org.springframework.boot.test.autoconfigure…`, `@MockBean` | `org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest`, `@MockitoBean`, `spring-boot-starter-security-test` | Boot 4 modules; `@MockBean` removed |
| Kafka | ZooKeeper | KRaft | ZooKeeper removed in Kafka 4 |

---

## 5. Problems we hit while building it (good interview stories)

Interviewers love "tell me about a bug you fixed". These really happened in this project:

1. **RabbitTemplate not found after upgrading** → Boot 4.2's `spring-boot-starter-amqp` is now the AMQP 1.0 client (Qpid ProtonJ2). Fix: `spring-boot-starter-rabbitmq`. *Lesson: read release notes; check the dependency tree (`./gradlew dependencies`).*
2. **Keycloak killed with exit code 137** → Docker Desktop had 4 GB for 13 JVMs; the kernel OOM-killed the biggest. Fix: cap heaps (`-Xmx192m`, SerialGC), `JAVA_OPTS_KC_HEAP`, `KAFKA_HEAP_OPTS`, `restart: unless-stopped`. *Lesson: containers share the host's memory; set limits.*
3. **Kafka "unhealthy" and everything slow** → its health check started a JVM (`kafka-broker-api-versions.sh`) every 15 s; under load they piled up (240% CPU). Fix: `nc -z localhost 9092`. *Lesson: health checks must be cheap.*
4. **Gateway returned 500 after restarting Keycloak** → Netty cached the old container IP for 10 minutes (Docker DNS TTL). Fix: custom `ReactiveJwtDecoder` with a 10 s DNS cache. *Lesson: containers get new IPs on restart.*
5. **Leave requests made during an outage were invisible to the manager** → fallback saved them without `managerId`. Fix: fill them in when employee-service is back (`fillMissingEmployeeInfo`). *Lesson: a fallback must have a recovery path.*
6. **Issuer mismatch** → token `iss` = `localhost:8180` but services see `keycloak:8080`. Fix: `KC_HOSTNAME` + separate `jwk-set-uri` / `issuer-uri`.
7. **Parallel Docker builds corrupting the Gradle cache** → `sharing=locked` on the cache mount.
8. **503 "No servers available" right after restart** → Eureka/LoadBalancer cache (~30–60 s). Expected; it heals itself.

---

## 6. Interview Q&A (2 years experience)

Short answers you can say out loud, each tied to this project. Level: mid developer (~2 years) — know the
*why*, the trade-offs and a real example, not only definitions.

### A. Microservices & architecture
**1. What is a microservice, and why not a monolith?**
A small service that owns one business capability and its own data, deployed independently. Benefits: independent deploy/scale, fault isolation, team autonomy. Costs: network calls, distributed data, harder debugging and ops. For a small team a modular monolith is often better; we used microservices to practise the patterns.

**2. How did you split the services?**
By business capability: employees, departments, leave, notifications, announcements. Each has a clear owner of its data; e.g. only leave-service writes `leave_db`.

**3. What is "database per service" and how do you query across services?**
Each service has its own schema and nobody else reads its tables. Cross-service data is fetched by API (Feign `/employees/{id}/manager`) or copied from events (leave-service keeps a copy of the employee name/email). No cross-database foreign keys — only ids.

**4. Sync vs async communication — when do you use which?**
Sync (REST/Feign) when the caller needs the answer now (who is my manager?). Async (RabbitMQ/Kafka) when the work can happen later and the caller should not depend on the other service being up (notifications).

**5. How do you keep data consistent across services without a distributed transaction?**
Eventual consistency: local transaction + publish an event. We publish after commit; the robust pattern is the **Transactional Outbox** (write the event into an outbox table in the same transaction, a relay publishes it). For multi-step business flows: **Saga** (choreography with events or orchestration) with compensating actions.

**6. What happens in your system if employee-service is down?**
Retry 3×, then the circuit breaker opens and the fallback returns `unknown()`; leave is still saved as PENDING and the manager is filled in later. Approving needs the real manager, so it returns 503 instead of guessing. Directory calls fail fast through the gateway.

**7. What are the downsides you experienced?**
Memory (13 JVMs), startup order, eventual consistency, debugging across services (solved with tracing), configuration spread (solved with config-server), version upgrades across many modules.

### B. Spring Boot & REST
**8. Controller vs service vs repository — what goes where?**
Controller: HTTP only (parse, validate with `@Valid`, choose status). Service: business rules and `@Transactional`. Repository: data access. DTOs in/out; entities never leave the service layer.

**9. Why DTOs instead of returning entities?**
Control the API contract, hide internal fields, avoid lazy-loading/serialization loops, and change the DB without breaking clients. We use records (`EmployeeResponse`, `CreateLeaveRequest`) + a mapper.

**10. How do you handle errors consistently?**
`@RestControllerAdvice` extending `ResponseEntityExceptionHandler`, returning **ProblemDetail** (RFC 9457): 400 validation (with field errors), 404 not found, 409 conflict, 403 forbidden, 503 dependency down.

**11. Which HTTP status codes and why 202 for announcements?**
201 + `Location` for created resources, 204 for delete, 202 when the work is accepted but processed asynchronously (handed to Kafka), 409 for business conflicts like overlapping leave.

**12. How does validation work?**
Bean Validation annotations on the request record (`@NotNull`, `@Email`, `@Size`, `@Pattern`) + `@Valid` in the controller → `MethodArgumentNotValidException` → 400. Rules that need data (overlap, "start in the past" with a `Clock`) live in the service.

**13. Constructor injection vs field injection?**
Constructor (`@RequiredArgsConstructor` + `final` fields): immutable, required dependencies are explicit, easy to unit test with `new Service(mock…)` — we do that in `LeaveServiceTest`.

**14. What is `@Transactional(readOnly = true)` for, and where do you put `@Transactional`?**
On service methods (the boundary of a business operation). `readOnly` skips dirty checking and lets the driver optimise. Self-invocation doesn't go through the proxy, so calling a `@Transactional` method from the same class won't start a new transaction.

### C. JPA / Hibernate / Spring Data
**15. What is the N+1 problem and how do you fix it?**
Loading a list, then one extra query per row for a lazy relation. Fix with `JOIN FETCH`, `@EntityGraph`, or a DTO projection. In our `EmployeeMapper`, `getManager().getId()` doesn't trigger a query because Hibernate already knows the FK id from the proxy.

**16. LAZY vs EAGER?**
Default to LAZY (`@ManyToOne(fetch = LAZY)`), fetch what you need per query. EAGER loads data you may not need and causes N+1 surprises. `open-in-view: false` keeps lazy loading out of controllers.

**17. What is dirty checking?**
Managed entities are compared with their snapshot at flush/commit; changed fields are updated automatically. That's why `update()` changes fields without calling `save()`.

**18. Why `EnumType.STRING`?**
`ORDINAL` stores the position; adding or reordering enum values silently corrupts data.

**19. Derived query vs `@Query` vs Specification?**
Derived for simple lookups (`existsByEmail`); `@Query` (JPQL) for complex conditions (overlap); Specifications for optional/dynamic filters (directory search).

**20. Why not `ddl-auto: update` in production?**
It can't drop/rename safely and isn't reviewed or versioned. Use **Flyway/Liquibase** migrations and `ddl-auto: validate`.

**21. Why no `@Data` on entities?**
Generated `equals/hashCode` on mutable fields/ids break `Set` behaviour, and `toString` can trigger lazy loading or infinite recursion.

### D. Testing
**22. Unit vs slice vs integration test?**
Unit: one class, mocks (fast). Slice: part of Spring (`@WebMvcTest` web layer, `@DataJpaTest` JPA + DB). Integration: whole app or real dependencies (`@SpringBootTest`, Testcontainers).

**23. How do you test secured endpoints without Keycloak?**
`spring-security-test`: `.with(jwt().authorities(new SimpleGrantedAuthority("ROLE_MANAGER")))`, `@MockitoBean JwtDecoder`, `@Import(SecurityConfig.class)`. We assert 401/403/200 per role.

**24. How did you test the circuit breaker?**
A small `@SpringBootTest(classes = EmployeeLookup.class)` with only AOP + Resilience4j auto-configuration and a mocked Feign client; asserted 3 retry attempts, OPEN state, no call when open, and 404 not retried.

**25. How do you make date-based tests stable?**
Inject a `Clock` bean; tests use `Clock.fixed(...)`.

**26. What would you add next?**
Testcontainers (Postgres, RabbitMQ, Kafka, Keycloak) end-to-end tests; contract tests (Spring Cloud Contract/Pact) between leave-service and employee-service.

### E. Docker & Compose
**27. Why a multi-stage Dockerfile?**
Build with the JDK, run with the JRE only → smaller, safer image without source code or build tools.

**28. Image vs container?**
Image = read-only template (layers). Container = a running instance with its own writable layer.

**29. How do containers find each other?**
Compose creates a network with DNS; the service name is the host name (`postgres`, `keycloak`, `kafka:29092`).

**30. `depends_on` vs health checks?**
`depends_on` alone only orders the start. With `condition: service_healthy` Compose waits until the health check passes (e.g. Postgres accepts connections) before starting the dependent service.

**31. How do you handle secrets?**
`.env` (git-ignored), `.env.example` committed, `.env` in `.dockerignore` so it never ends up in an image. In production: a secret manager (Vault, K8s Secrets).

**32. What does exit code 137 mean?**
SIGKILL — usually out of memory (`docker inspect … OOMKilled=true`). We hit it with Keycloak and fixed it with heap limits.

### F. Spring Cloud (Feign, Eureka, Gateway, Config)
**33. Feign vs RestTemplate vs WebClient/RestClient?**
Feign: declarative interface, integrates with Eureka/LoadBalancer/Resilience4j — least code. RestTemplate: blocking, in maintenance mode. RestClient: modern blocking fluent API. WebClient: non-blocking/reactive (used inside the gateway).

**34. How does Feign know where employee-service is?**
`name = "employee-service"` → Spring Cloud LoadBalancer → Eureka registry → picks an instance (round robin). No hard-coded URL.

**35. How do you pass the user's token from one service to another?**
A Feign `RequestInterceptor` reads the `JwtAuthenticationToken` from the `SecurityContext` and adds `Authorization: Bearer …`. For calls without a user (batch jobs) use the **client credentials** grant.

**36. What is client-side vs server-side discovery?**
Client-side: the caller looks up the registry and load-balances (Eureka + LoadBalancer — ours). Server-side: a load balancer/DNS does it (Kubernetes Services).

**37. What does the API gateway do in your project?**
Single entry point, routing by path to `lb://` services, first JWT check (401), hides internal ports, one Swagger UI, place for CORS/rate limiting/logging.

**38. Gateway vs load balancer?**
A load balancer spreads traffic at the network level. A gateway is application-aware: routes by path/header, auth, rate limiting, request rewriting.

**39. Why a config server? How do you change config without rebuilding?**
One place, per-environment values, no rebuild. Edit `config-repo/leave-service.yml`, restart the service (or `@RefreshScope` + `/actuator/refresh` / Spring Cloud Bus for live refresh).

**40. What if config-server is down at startup?**
The service fails to start (fail fast) — better than running with wrong settings. Compose waits for config-server to be healthy; in production run several instances or use `spring.cloud.config.fail-fast` + retry.

### G. Resilience & observability
**41. Explain the circuit breaker states.**
CLOSED: calls pass, failures are counted. OPEN: failure rate ≥ threshold → calls fail fast with the fallback for a wait time. HALF_OPEN: a few trial calls; success → CLOSED, failure → OPEN.

**42. Retry + circuit breaker together — what order, and any risk?**
Resilience4j default: Retry wraps CircuitBreaker, so each attempt is recorded. Risks: retry storms and non-idempotent operations (don't blindly retry POSTs). We ignore 404/403 and `CallNotPermittedException` in retry.

**43. What is a good fallback?**
A degraded but correct answer: cached/default data, or accept-and-process-later (our PENDING leave). Never hide real errors (we rethrow 404) or invent data that leads to wrong decisions (approve returns 503).

**44. Other Resilience4j patterns?**
TimeLimiter (timeouts), Bulkhead (limit concurrent calls), RateLimiter (limit calls per period).

**45. Trace vs span?**
A trace is the whole request journey (one traceId); a span is one operation in it (gateway handling, Feign call, DB query, message consume). Context propagates in headers (W3C `traceparent`).

**46. How did you trace across RabbitMQ and Kafka?**
Micrometer observation on `RabbitTemplate`/listener and `KafkaTemplate`/listener (`observation-enabled: true`) puts the trace context in message headers; Zipkin shows gateway → leave → employee → notification in one trace.

**47. Sleuth vs Micrometer Tracing?**
Sleuth was for Spring Boot 2. Since Boot 3 it is Micrometer Tracing (Brave or OpenTelemetry bridge) + exporters like Zipkin.

### H. Messaging
**48. RabbitMQ vs Kafka?**
RabbitMQ: broker routes to queues, message deleted after ack, rich routing, per-message retry/DLQ — tasks and notifications. Kafka: durable partitioned log, retention and replay, consumer groups, very high throughput — event streaming, audit, analytics.

**49. Exchange types?**
Direct (exact routing key), topic (patterns: `leave.*`, `#`), fanout (to every bound queue), headers. We used topic for leave events and direct for the DLX.

**50. What is a dead-letter queue and how did you set it up?**
Where messages go after they can't be processed. Queue arg `x-dead-letter-exchange=portal.dlx`, listener retry 3×, then reject without requeue → message ends in `notification.leave.dlq` for inspection/replay.

**51. At-most-once / at-least-once / exactly-once?**
Ours is at-least-once (ack after processing, retries) → consumers should be **idempotent** (e.g. store processed event ids). Exactly-once needs transactions/idempotent producers (Kafka) and idempotent consumers end-to-end.

**52. Kafka partition, offset, consumer group?**
Topic split into partitions (parallelism, order per partition). Offset = position in a partition. A consumer group shares the partitions (each partition → one consumer in the group); different groups each get all messages.

**53. Why is the key important in Kafka?**
Same key → same partition → ordering for that key. We use `audience` as the key.

**54. How do you replay old announcements?**
Start a consumer with a new `group.id` and `auto-offset-reset: earliest`, or reset the group's offsets with `kafka-consumer-groups.sh`.

**55. What is a poison pill and how did you handle it?**
A record that always fails deserialization and blocks the partition. `ErrorHandlingDeserializer` + `DefaultErrorHandler` (retry, then skip/log, or send to a DLT).

**56. Why publish after commit?**
Publishing inside the transaction can announce data that then rolls back. `afterCommit` fixes that; the remaining gap (crash between commit and send) is closed by the Outbox pattern.

### I. Security
**57. Authentication vs authorization?**
Authentication: who are you (Keycloak login → JWT). Authorization: what you may do (roles → `@PreAuthorize`, plus data rules like "only this employee's manager").

**58. OAuth2 vs OpenID Connect?**
OAuth2 = delegated authorization (access token). OIDC adds an identity layer on top (ID token, `/userinfo`, standard claims like `sub`, `email`).

**59. Which grant type for which client?**
SPA/mobile/Postman: Authorization Code + **PKCE**. Service-to-service without a user: Client Credentials. Password grant: deprecated (we keep it only on `portal-dev` for local testing).

**60. How does a resource server validate a JWT without calling Keycloak every time?**
It downloads the public keys (JWKS) once, caches them, and verifies the signature locally, plus `exp`, `iss` (and optionally `aud`). Rotation: unknown `kid` → refetch JWKS.

**61. Why validate the token in both gateway and services?**
Defense in depth: a service may be reached inside the network without the gateway; each service also knows its own role rules.

**62. 401 vs 403?**
401: not authenticated (no/invalid token). 403: authenticated but not allowed (Alice approving, Alice creating a department).

**63. How do you map Keycloak roles to Spring?**
A `Converter<Jwt, Collection<GrantedAuthority>>` reading `realm_access.roles` → `ROLE_*`, set on `JwtAuthenticationConverter`.

**64. JWT drawbacks?**
Can't easily revoke before expiry (keep access tokens short, use refresh tokens), size, don't put secrets in it (it's only signed, not encrypted).

### J. Behavioural / "tell me about…"
**65. Tell me about a hard bug.** → Use a story from [section 5](#5-problems-we-hit-while-building-it-good-interview-stories): e.g. the Keycloak OOM (symptom → `docker inspect` OOMKilled → root cause 13 JVMs in 4 GB → fix heap limits + restart policy → verified with `docker stats`).

**66. How would you take this to production?**
Kubernetes (Services/ConfigMaps replace Eureka/config-server or keep them), Flyway migrations, managed Postgres/RabbitMQ/Kafka, secrets manager, CI/CD (build, test, scan, push images), Outbox, centralized logs (ELK/Loki), metrics + alerts (Prometheus/Grafana), rate limiting at the gateway, Keycloak in production mode with a real database.

**67. How would you scale leave-service?**
Run more instances — they register in Eureka and the gateway/Feign load-balance. It's stateless (JWT, no session); the DB and broker are shared. For Kafka consumers, instances ≤ partitions.
