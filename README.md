# Spring Microservice

A Spring Boot microservice learning project, built with **Gradle** and run with **Docker Compose**.

## Topics (learning path)

Read the notes in this order: each step builds on the previous ones.

### Part 1 · Foundations
| # | Topic | Notes | You learn |
|---|---|---|---|
| 1 | 🧩 Introduction to Microservices | [docs/Microservices.md](docs/Microservices.md) | Monolith vs. microservices, the main building blocks |
| 2 | 🐘 Gradle | [docs/Gradle.md](docs/Gradle.md) | Build the project, manage dependencies |
| 3 | 🗄️ JPA / Hibernate | [docs/JPA-Hibernate.md](docs/JPA-Hibernate.md) | Map Java objects to database tables |
| 4 | 🍃 Spring Data JPA | [docs/Spring-Data-JPA.md](docs/Spring-Data-JPA.md) | Repositories and custom queries |
| 5 | 🧪 Spring Boot Testing | [docs/Spring-Boot-Testing.md](docs/Spring-Boot-Testing.md) | JUnit 5, Mockito, MockMvc |

### Part 2 · Containers
| # | Topic | Notes | You learn |
|---|---|---|---|
| 6 | 🐋 Docker Deployment | [docs/Docker.md](docs/Docker.md) | Images, containers, Dockerfile |
| 7 | 🐳 Docker Compose | [docs/Docker-Compose.md](docs/Docker-Compose.md) | Run several services together |

### Part 3 · Service-to-Service Communication (Spring Cloud)
| # | Topic | Notes | You learn |
|---|---|---|---|
| 8 | 📞 FeignClient | [docs/FeignClient.md](docs/FeignClient.md) | Call other services over REST in a declarative way |
| 9 | 🧭 Service Discovery | [docs/Service-Discovery.md](docs/Service-Discovery.md) | Find services by name (Eureka) |
| 10 | 🚪 API Gateway | [docs/API-Gateway.md](docs/API-Gateway.md) | One entry point, routing, filters |
| 11 | ⚙️ Spring Cloud Config Server | [docs/Spring-Cloud-Config.md](docs/Spring-Cloud-Config.md) | Keep all services' settings in one place |
| 12 | 🔌 Circuit Breaker + Distributed Tracing | [docs/Circuit-Breaker-Tracing.md](docs/Circuit-Breaker-Tracing.md) | Handle failures (Resilience4j), trace requests (Zipkin) |

### Part 4 · Asynchronous Messaging
| # | Topic | Notes | You learn |
|---|---|---|---|
| 13 | 📬 Message Broker | [docs/Message-Broker.md](docs/Message-Broker.md) | Sync vs. async, messaging patterns, choosing a broker |
| 14 | 🐇 RabbitMQ | [docs/RabbitMQ.md](docs/RabbitMQ.md) | AMQP, exchanges, publisher/subscriber |
| 15 | 📨 Apache Kafka | [docs/Kafka.md](docs/Kafka.md) | Topics, partitions, consumer groups, event streaming |

### Part 5 · Security
| # | Topic | Notes | You learn |
|---|---|---|---|
| 16 | 🎫 OAuth2 & OpenID Connect | [docs/OAuth2.md](docs/OAuth2.md) | Tokens, grant types, the protocol flow |
| 17 | 🔐 Keycloak | [docs/Keycloak.md](docs/Keycloak.md) | Run an identity server and secure your services |

### Part 6 · Mini Project
| # | Topic | Notes | You practice |
|---|---|---|---|
| 18 | 🏢 Company Portal | [docs/Mini-Project-Company-Portal.md](docs/Mini-Project-Company-Portal.md) | Every topic above in one system: employees, departments, leave requests, notifications, announcements |

## Company Portal (mini project, topic 18)

The whole learning path in one running system. Design: [docs/Mini-Project-Company-Portal.md](docs/Mini-Project-Company-Portal.md) · Walkthrough by slide + interview Q&A: [docs/Company-Portal-Walkthrough.md](docs/Company-Portal-Walkthrough.md).

```
                                   ┌────────────────────┐
                    login (OIDC)   │     Keycloak       │  realm "company"
   Browser / Postman ─────────────►│  :8180             │  alice · bob · hana
         │                         └─────────┬──────────┘
         │ Bearer JWT                        │ JWKS (verify tokens)
         ▼                                   ▼
 ┌───────────────────┐   lb://…   ┌────────────────────┐        ┌──────────────────────┐
 │   api-gateway     │──────────► │ employee-service   │◄─Feign─│   leave-service      │
 │   :8080           │            │ :8081  employee_db │        │   :8083  leave_db    │
 │ routes, JWT check │──────────► ├────────────────────┤        │ circuit breaker      │
 └───────┬───────────┘            │ department-service │        └─────────┬────────────┘
         │                        │ :8082  department_db│                 │ LeaveRequested / LeaveDecided
         │                        └────────────────────┘                  ▼
         │                        ┌────────────────────┐         ┌──────────────────┐
         └──────────────────────► │ announcement-svc   │         │    RabbitMQ      │ portal.exchange → notification.approvals (+ DLQ)
                                  │ :8085              │         └────────┬─────────┘
                                  └─────────┬──────────┘                  ▼
                                            │ AnnouncementPublished ┌──────────────────────┐
                                            ▼                       │ notification-service │
                                     Kafka "company.announcements" ─►│ :8084                │
                                                                    └──────────────────────┘
 Platform: config-server :8888 (config-repo/) · discovery-server (Eureka) :8761 · zipkin :9411 · postgres :5432 · mailpit :8025
```

### Where each topic lives in the code

| # | Topic | Where to look |
|---|---|---|
| 1 | Microservices | One folder per service, one database per service (`docker/postgres/init.sh`) |
| 2 | Gradle | `settings.gradle` (multi-project), `*/build.gradle`, `gradle.properties` (versions) |
| 3, 4 | JPA / Spring Data JPA | `*/entity/`, `*/repository/` (derived queries, `@Query` overlap check, `Specification` filters, paging) |
| 5 | Testing | `*/src/test/` — `@DataJpaTest`, `@WebMvcTest` + `jwt()`, Mockito, `EmployeeLookupTest` (real circuit breaker) |
| 6, 7 | Docker / Compose | `*/Dockerfile` (multi-stage), `docker-compose.yml` (health checks, startup order) |
| 8 | Feign | `leave-service/.../client/EmployeeClient.java`, `config/FeignConfig.java` (token relay) |
| 9 | Service discovery | `discovery-server/`, `lb://` routes, Feign `name = "employee-service"` |
| 10 | API Gateway | `api-gateway/`, routes in `config-repo/api-gateway.yml` |
| 11 | Config server | `config-server/`, `config-repo/*.yml`, each service's `application.yml` (`configserver:` import) |
| 12 | Circuit breaker + tracing | `leave-service/.../service/EmployeeLookup.java`, `config-repo/leave-service.yml`, Zipkin settings in `config-repo/application.yml` |
| 13, 14 | Messaging + RabbitMQ | `leave-service/.../messaging/LeaveEventPublisher.java`, `notification-service/.../config/RabbitConfig.java` (queue, binding `approval.*`, DLQ) |
| 15 | Kafka | `announcement-service/.../messaging/AnnouncementPublisher.java`, `notification-service/.../messaging/AnnouncementListener.java` |
| 16, 17 | OAuth2 + Keycloak | `docker/keycloak/company-realm.json`, `*/config/SecurityConfig.java`, `KeycloakRoleConverter.java`, `@PreAuthorize` |

### Run it

1. `cp .env.example .env` and set the passwords.
2. Give Docker Desktop **6–8 GB of memory** if you can (Settings → Resources). The stack also runs in 4 GB: every JVM is capped in `docker-compose.yml`.
3. Start everything (the first build takes a few minutes):

```bash
docker compose up -d --build
docker compose ps          # wait until all 13 containers are "healthy"
```

| UI | URL | Login |
|---|---|---|
| API (gateway) | http://localhost:8080/api/... | Bearer token |
| Eureka | http://localhost:8761 | |
| Config server | http://localhost:8888/leave-service/default | |
| RabbitMQ | http://localhost:15672 | `RABBIT_USER` / `RABBIT_PASSWORD` (default portal / portal) |
| Zipkin | http://localhost:9411 | |
| Keycloak | http://localhost:8180 | admin / `KEYCLOAK_ADMIN_PASSWORD` (default admin) |

Test users (password = user name): **alice** (EMPLOYEE, reports to Bob) · **bob** (EMPLOYEE + MANAGER) · **hana** (EMPLOYEE + HR_ADMIN).

### Test the whole flow

Use [requests.http](requests.http) (VS Code REST Client / IntelliJ HTTP client), or curl:

```bash
token() { curl -s http://localhost:8180/realms/company/protocol/openid-connect/token \
  -d grant_type=password -d client_id=portal-dev -d username=$1 -d password=$1 | jq -r .access_token; }
ALICE=$(token alice); BOB=$(token bob); HANA=$(token hana)

curl -s localhost:8080/api/employees/me -H "Authorization: Bearer $ALICE"                  # Alice
curl -s -X POST localhost:8080/api/leaves -H "Authorization: Bearer $ALICE" -H 'Content-Type: application/json' \
  -d '{"type":"VACATION","startDate":"2027-01-10","endDate":"2027-01-14","reason":"Family trip"}'   # 201
curl -s localhost:8080/api/leaves/team -H "Authorization: Bearer $BOB"                     # Bob sees it
curl -s -X PUT localhost:8080/api/leaves/1/approve -H "Authorization: Bearer $BOB"          # 200 (Alice → 403)
curl -s -X POST localhost:8080/api/announcements -H "Authorization: Bearer $HANA" -H 'Content-Type: application/json' \
  -d '{"title":"Office closed","body":"Closed on Friday","audience":"ALL"}'                 # 202
curl -s localhost:8080/api/notifications/me -H "Authorization: Bearer $BOB"           # Bob's inbox
# every e-mail the portal sends lands in Mailpit: http://localhost:8025
```

**Failure drills**

| Drill | Expected |
|---|---|
| No token | `401` from the gateway |
| Alice calls `/approve`, Alice creates a department | `403` |
| Same dates twice / `endDate` before `startDate` | `409` / `400` (ProblemDetail JSON) |
| `docker compose stop employee-service`, then request leave a few times | still `201` (fallback, saved as PENDING); `docker exec leave-service curl -s localhost:8083/actuator/health` shows the circuit **OPEN**. After `docker compose start employee-service`, Alice opening `/api/leaves/me` fills in the manager, and Bob sees the requests |
| `docker compose stop notification-service`, approve a leave, start it again | the message waited in RabbitMQ and is processed |
| Publish a non-JSON message to `portal.exchange` with key `approval.leave` (RabbitMQ UI) | retried 3×, then in `notification.approvals.dlq` |
| Zipkin → service `api-gateway` → a `/api/leaves` request | one trace: gateway → leave-service → employee-service → notification-service |

### Run one service from the IDE

Start the infrastructure in Docker and stop the container of the service you want to run yourself:

```bash
docker compose up -d
docker compose stop leave-service
./gradlew :leave-service:bootRun       # reads .env, config from localhost:8888, registers in Eureka
```

### Build and test without Docker

```bash
./gradlew build                        # compiles and tests every service (H2 + mocks, nothing else needed)
./gradlew :leave-service:test          # one service
```

## Project Structure

```
spring-microservice/
├── README.md
├── docs/                          ← course notes 1–18
├── docker-compose.yml             ← all 13 containers
├── .env.example                   ← copy to .env
├── requests.http                  ← sample requests with tokens
├── docker/
│   ├── postgres/init.sh           ← app user + employee_db, department_db, leave_db
│   └── keycloak/company-realm.json← realm, roles, clients, alice/bob/hana
├── config-repo/                   ← served by config-server
├── settings.gradle                ← includes every service
├── config-server/        :8888
├── discovery-server/     :8761
├── api-gateway/          :8080
├── employee-service/     :8081
├── department-service/   :8082
├── leave-service/        :8083
├── notification-service/ :8084  ← in-app inbox, e-mail, browser web push; HR edits types and templates
├── announcement-service/ :8085
├── attendance-service/   :8086  ← check-in/out, schedules, offices, devices (bizweb port)
├── overtime-service/     :8087  ← overtime requests, monthly limits (bizweb port)
├── approval-service/     :8088  ← approval lines per request type + approve/reject workflow (leave, overtime...)
├── payroll-service/      :8089  ← overtime pay from monthly salaries (not stored), month working days (bizweb port)
├── user-service/                  ← course warm-up (became employee-service)
└── src/                           ← course warm-up app (spring-microservice)
```

## Tech Stack
- Java 25 · Spring Boot 4.2.0 · Spring Cloud 2026.0.0 · Gradle wrapper (multi-project)
- PostgreSQL 17 · RabbitMQ 4.3 · Kafka 4.4 (KRaft) · Keycloak 26.8 · Zipkin
- Resilience4j 2.4 · OpenFeign · springdoc-openapi · Lombok
- Docker / Docker Compose

## Warm-up apps (before the mini project)

`spring-microservice` (root `src/`) and `user-service` are the first course exercises. They are no longer in
`docker-compose.yml` (the gateway now owns port 8080). Run them with Gradle:

```bash
./gradlew :user-service:bootRun        # port 8081 (stop employee-service first)
./gradlew bootRun                      # port 8080 (stop api-gateway first)
```
