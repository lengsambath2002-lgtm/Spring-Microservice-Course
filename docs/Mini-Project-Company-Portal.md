# Mini Project: Company Portal

A hands-on project that **uses every topic in the learning path (1–17)**. You build a small **Company Portal** where employees view colleagues, request leave, and receive announcements and notifications.

## Table of Contents
1. [Goal and Features](#1-goal-and-features)
2. [Architecture](#2-architecture)
3. [Services](#3-services)
4. [Data Model](#4-data-model)
5. [REST API](#5-rest-api)
6. [Events (Messaging)](#6-events-messaging)
7. [Security (Roles)](#7-security-roles)
8. [Project Structure](#8-project-structure)
9. [Docker Compose](#9-docker-compose)
10. [Milestones (build it step by step)](#10-milestones-build-it-step-by-step)
11. [Key Code Skeletons](#11-key-code-skeletons)
12. [Testing the Whole Flow](#12-testing-the-whole-flow)
13. [Done Checklist and Stretch Goals](#13-done-checklist-and-stretch-goals)

> **Stack:**
> - Java 17 · Spring Boot **4.2.0** · Spring Cloud **2026.0.0** · Gradle wrapper
> - Data: PostgreSQL 17
> - Messaging: RabbitMQ 4.3 · Kafka 4.4 (KRaft)
> - Security: Keycloak 26.8
> - Tracing: Zipkin
> - Run with Docker Compose

---

## 1. Goal and Features

**The story:** *"LSB Company"* needs an internal portal.

| # | Feature | Who |
|---|---|---|
| F1 | Log in with a company account (single sign-on) | Everyone |
| F2 | Browse **departments** and the **employee directory** | Everyone |
| F3 | Add, edit and remove employees and departments | HR admin |
| F4 | **Request leave** (vacation, sick days) | Employee |
| F5 | **Approve or reject** leave requests from the team | Manager |
| F6 | Get a **notification** when a leave request is created or decided | Employee, manager |
| F7 | Publish **company announcements** that every service can react to | HR admin |
| F8 | The portal keeps working (degraded) when one service is down | System |
| F9 | Trace a request through every service | Developer |

---

## 2. Architecture

```
                                   ┌────────────────────┐
                    login (OIDC)   │     Keycloak       │  realm "company"
   Browser / Postman ─────────────►│  :8180  (AS/OP)    │  roles: EMPLOYEE, MANAGER, HR_ADMIN
         │                         └─────────┬──────────┘
         │ Bearer JWT                        │ JWKS (verify tokens)
         ▼                                   ▼
 ┌───────────────────┐   lb://…   ┌────────────────────┐        ┌──────────────────────┐
 │   api-gateway     │──────────► │ employee-service   │◄─Feign─│   leave-service      │
 │   :8080           │            │ :8081  employee_db │        │   :8083  leave_db    │
 │ routes, JWT check │──────────► ├────────────────────┤        │ circuit breaker      │
 └───────┬───────────┘            │ department-service │        └─────────┬────────────┘
         │                        │ :8082  dept_db     │                  │ LeaveRequested / LeaveDecided
         │                        └────────────────────┘                  ▼
         │                        ┌────────────────────┐         ┌──────────────────┐
         └──────────────────────► │ announcement-svc   │         │    RabbitMQ      │ portal.exchange (topic)
                                  │ :8085              │         └────────┬─────────┘
                                  └─────────┬──────────┘                  │
                                            │ AnnouncementPublished       ▼
                                            ▼                    ┌──────────────────────┐
                                     ┌─────────────┐  consume    │ notification-service │
                                     │ Kafka topic │ ──────────► │ :8084                │
                                     │ announcements│            └──────────────────────┘
                                     └─────────────┘
 Infrastructure:  config-server :8888 · discovery-server (Eureka) :8761 · postgres :5432 · zipkin :9411
```

**Communication styles used:**
| From → To | Style | Why |
|---|---|---|
| Client → gateway → services | **Sync REST** | User needs an immediate answer |
| leave-service → employee-service | **Sync Feign** + circuit breaker | Must check the employee and find their manager |
| leave-service → notification-service | **Async RabbitMQ** (fire and forget) | Notifications can be sent later |
| announcement-service → many | **Async Kafka** (pub/sub, replay) | Many consumers; new ones can replay past announcements |

---

## 3. Services

| Service | Port | Type | Topics practiced | Main dependencies |
|---|---|---|---|---|
| **config-server** | 8888 | Infrastructure | 11 | `spring-cloud-config-server` |
| **discovery-server** | 8761 | Infrastructure | 9 | `spring-cloud-starter-netflix-eureka-server` |
| **api-gateway** | 8080 | Edge | 10, 16, 17 | `spring-cloud-starter-gateway-server-webflux`, eureka-client, `spring-boot-starter-security-oauth2-resource-server` |
| **employee-service** | 8081 | Business | 3, 4, 5 | web, data-jpa, postgresql, validation, eureka-client, config, resource-server |
| **department-service** | 8082 | Business | 3, 4, 5 | same as employee-service |
| **leave-service** | 8083 | Business | 8, 12, 14 | web, data-jpa, `spring-cloud-starter-openfeign`, `resilience4j-spring-boot4` + `spring-boot-starter-aspectj`, `spring-boot-starter-amqp` |
| **notification-service** | 8084 | Business | 13, 14, 15 | `spring-boot-starter-amqp`, `spring-boot-starter-kafka` |
| **announcement-service** | 8085 | Business | 15 | web, `spring-boot-starter-kafka` |
| postgres | 5432 | Infra | 3, 4 | `postgres:17` |
| rabbitmq | 5672 / 15672 | Infra | 14 | `rabbitmq:4.3-management` |
| kafka | 9092 | Infra | 15 | `apache/kafka:4.4.0` |
| keycloak | 8180 | Infra | 16, 17 | `quay.io/keycloak/keycloak:26.8` |
| zipkin | 9411 | Infra | 12 | `openzipkin/zipkin` |

Every business service also uses `spring-boot-starter-actuator`, `spring-boot-starter-zipkin` (topic 12), `spring-cloud-starter-config` and `spring-cloud-starter-netflix-eureka-client`. Each one is its own Gradle project with its own `Dockerfile` (topics 2, 6).

> **Database per service:** each service owns its own database (`employee_db`, `department_db`, `leave_db`) in one Postgres container. No service reads another service's tables; they talk over APIs or events (see [Microservices.md](Microservices.md)).

---

## 4. Data Model

```
department_db                       employee_db                            leave_db
┌───────────────────┐               ┌──────────────────────────┐          ┌──────────────────────────────┐
│ department        │               │ employee                 │          │ leave_request                │
├───────────────────┤               ├──────────────────────────┤          ├──────────────────────────────┤
│ id          PK    │◄ ─ ─ ─ ─ ─ ─ ─│ department_id (ID only)  │◄ ─ ─ ─ ─ │ employee_id   (ID only)      │
│ code   (unique)   │  no FK across │ id            PK         │          │ id            PK             │
│ name              │  databases    │ keycloak_id   (unique)   │          │ type   VACATION|SICK|OTHER   │
│ description       │               │ first_name, last_name    │          │ start_date, end_date         │
└───────────────────┘               │ email         (unique)   │          │ reason                       │
                                    │ job_title                │          │ status PENDING|APPROVED|     │
                                    │ manager_id  → employee   │          │        REJECTED|CANCELLED    │
                                    │ hire_date                │          │ approver_id, decided_at      │
                                    └──────────────────────────┘          │ created_at                   │
                                                                          └──────────────────────────────┘
```

```java
// employee-service
@Entity
@Table(name = "employee")
public class Employee {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(unique = true) private String keycloakId;           // links the JWT "sub" to the employee
    @NotBlank private String firstName;
    @NotBlank private String lastName;
    @Email @Column(unique = true) private String email;
    private String jobTitle;
    private Long departmentId;                                    // ID only: department lives in another service
    @ManyToOne(fetch = FetchType.LAZY) private Employee manager;  // same database, so a real relation is fine
    private LocalDate hireDate;
}

// leave-service
@Entity
public class LeaveRequest {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private Long employeeId;
    @Enumerated(EnumType.STRING) private LeaveType type;
    private LocalDate startDate;
    private LocalDate endDate;
    private String reason;
    @Enumerated(EnumType.STRING) private LeaveStatus status = LeaveStatus.PENDING;
    private Long approverId;
    private Instant decidedAt;
    @CreationTimestamp private Instant createdAt;
}
```

---

## 5. REST API

All requests go **through the gateway** (`http://localhost:8080`) with `Authorization: Bearer <token>`.

**department-service** (`/api/departments`)
| Method | Path | Role | Description |
|---|---|---|---|
| GET | `/api/departments` | any | List departments |
| GET | `/api/departments/{id}` | any | One department |
| POST | `/api/departments` | HR_ADMIN | Create |
| PUT | `/api/departments/{id}` | HR_ADMIN | Update |
| DELETE | `/api/departments/{id}` | HR_ADMIN | Delete |

**employee-service** (`/api/employees`)
| Method | Path | Role | Description |
|---|---|---|---|
| GET | `/api/employees?departmentId=&name=&page=&size=` | any | Directory with filters and paging (Spring Data `Pageable`) |
| GET | `/api/employees/{id}` | any | One employee |
| GET | `/api/employees/me` | any | The logged-in employee (found by JWT `sub`) |
| GET | `/api/employees/{id}/manager` | any | Manager of the employee (used by leave-service) |
| POST / PUT / DELETE | `/api/employees[/{id}]` | HR_ADMIN | Manage employees |

**leave-service** (`/api/leaves`)
| Method | Path | Role | Description |
|---|---|---|---|
| POST | `/api/leaves` | EMPLOYEE | Request leave → `201`, publishes `LeaveRequested` |
| GET | `/api/leaves/me` | EMPLOYEE | My requests |
| GET | `/api/leaves/team` | MANAGER | Pending requests from my team |
| PUT | `/api/leaves/{id}/approve` | MANAGER | Approve → publishes `LeaveDecided` |
| PUT | `/api/leaves/{id}/reject` | MANAGER | Reject → publishes `LeaveDecided` |
| PUT | `/api/leaves/{id}/cancel` | EMPLOYEE (owner) | Cancel while still PENDING |

**announcement-service** (`/api/announcements`)
| Method | Path | Role | Description |
|---|---|---|---|
| POST | `/api/announcements` | HR_ADMIN | Publish to Kafka → `202 Accepted` |
| GET | `/api/announcements` | any | Recent announcements |

**Business rules (validate them and test them):**
- `endDate` ≥ `startDate`; a request can't start in the past.
- An employee can't have overlapping PENDING or APPROVED requests.
- Only the employee's **manager** can approve or reject.
- Errors use one JSON format (`@RestControllerAdvice` + `ProblemDetail`): `400` validation, `404` not found, `409` conflict (overlap).

---

## 6. Events (Messaging)

### RabbitMQ: leave notifications (topic 14)
```
leave-service ──► portal.exchange (topic) ──"leave.requested"──► notification.leave ──► notification-service
                                          ──"leave.decided"────►      (binding "leave.*")
                  dead letters ──► portal.dlx ──► notification.leave.dlq
```
```java
public record LeaveRequestedEvent(Long leaveId, Long employeeId, String employeeName,
                                  Long managerId, String managerEmail,
                                  LocalDate startDate, LocalDate endDate, String type) {}

public record LeaveDecidedEvent(Long leaveId, Long employeeId, String employeeEmail,
                                String status, Long approverId, Instant decidedAt) {}
```
notification-service logs (or emails) *"Alice requested leave 2027-01-10 → 2027-01-14"* to the manager, and *"Your leave was APPROVED"* to the employee.

### Kafka: company announcements (topic 15)
```
announcement-service ──► topic "company.announcements" (3 partitions, key = department code or "ALL")
                              ├─► consumer group "notification-service"  → notify employees
                              └─► consumer group "audit" (stretch goal)  → store history (replay from the beginning)
```
```java
public record AnnouncementPublishedEvent(String id, String title, String body,
                                         String audience, String author, Instant publishedAt) {}
```

**Why both brokers?** This project is for practice. A real company would usually pick one. Here RabbitMQ practices **commands and notifications with routing and a DLQ**, and Kafka practices **event streaming with replay** (see [Message-Broker.md](Message-Broker.md#comparison-and-decision-guide)).

---

## 7. Security (Roles)

**Keycloak realm `company`** (topic 17):
| Item | Value |
|---|---|
| Realm roles | `EMPLOYEE`, `MANAGER`, `HR_ADMIN` |
| Client `portal-web` | Public client, Authorization Code + PKCE (for a future UI or Postman) |
| Client `portal-gateway` | Confidential (optional BFF login) |
| Test users | `alice` (EMPLOYEE), `bob` (EMPLOYEE + MANAGER, Alice's manager), `hana` (HR_ADMIN) |

**Where tokens are checked** (topic 16):
```
Postman ──(Auth Code + PKCE or password for dev only)──► Keycloak ──JWT──► Postman
Postman ──Bearer JWT──► api-gateway  (1st check: valid token?)
                         └─TokenRelay / forwards Authorization header──► services (2nd check: role per endpoint)
leave-service ──Feign + same Bearer JWT──► employee-service
```
- Each service is a **resource server** (`issuer-uri: http://keycloak:8080/realms/company`).
- Map `realm_access.roles` to `ROLE_*` authorities with a `JwtAuthenticationConverter` (see [Keycloak.md](Keycloak.md)).
- Rules: `@PreAuthorize("hasRole('MANAGER')")` and similar on the controllers.
- Feign forwards the caller's token with a `RequestInterceptor` (see §11).

> ⚠️ **Issuer must match.** Containers reach Keycloak at `http://keycloak:8080`, but Postman gets tokens from `http://localhost:8180`, so the `iss` claims differ. Fix it by setting `KC_HOSTNAME: http://localhost:8180` in Keycloak and configuring the services with `jwk-set-uri: http://keycloak:8080/realms/company/protocol/openid-connect/certs` and `issuer-uri`/validation for `http://localhost:8180/realms/company`. Alternatively, add `127.0.0.1 keycloak` to your hosts file.

---

## 8. Project Structure

```
company-portal/
├── docker-compose.yml
├── .env                                  ← passwords (git-ignored)
├── docker/
│   ├── postgres/init.sql                 ← creates employee_db, department_db, leave_db
│   └── keycloak/company-realm.json       ← realm, roles, clients, test users (imported at startup)
├── config-repo/                          ← files served by config-server (topic 11)
│   ├── application.yml                   ← shared: eureka, zipkin, actuator, security issuer
│   ├── employee-service.yml
│   ├── department-service.yml
│   ├── leave-service.yml                 ← feign + resilience4j + rabbit
│   ├── notification-service.yml
│   ├── announcement-service.yml
│   └── api-gateway.yml                   ← routes
├── config-server/
├── discovery-server/
├── api-gateway/
├── employee-service/
├── department-service/
├── leave-service/
├── notification-service/
└── announcement-service/
     each: build.gradle · settings.gradle · gradlew · Dockerfile · src/main · src/test
```

Package convention: `com.lsb.portal.<service>` with sub-packages `controller`, `service`, `repository`, `entity`, `dto`, `client` (Feign), `messaging`, `config`, `exception`.

---

## 9. Docker Compose

Startup order: **infrastructure → config-server → discovery-server → business services → gateway**.

```yaml
name: company-portal

x-service-env: &service-env              # shared settings (YAML anchor)
  SPRING_CONFIG_IMPORT: "configserver:http://config-server:8888"
  EUREKA_CLIENT_SERVICEURL_DEFAULTZONE: http://discovery-server:8761/eureka
  MANAGEMENT_TRACING_EXPORT_ZIPKIN_ENDPOINT: http://zipkin:9411/api/v2/spans

services:
  # ---------- infrastructure ----------
  postgres:
    image: postgres:17
    environment:
      POSTGRES_USER: portal
      POSTGRES_PASSWORD: ${POSTGRES_PASSWORD}
    volumes:
      - pg-data:/var/lib/postgresql/data
      - ./docker/postgres/init.sql:/docker-entrypoint-initdb.d/init.sql:ro
    healthcheck: { test: ["CMD-SHELL", "pg_isready -U portal"], interval: 10s, retries: 5 }
    networks: [backend]

  rabbitmq:
    image: rabbitmq:4.3-management
    hostname: rabbitmq
    ports: ["15672:15672"]
    healthcheck: { test: ["CMD", "rabbitmq-diagnostics", "-q", "ping"], interval: 10s, retries: 5 }
    networks: [backend]

  kafka:
    image: apache/kafka:4.4.0               # KRaft, single node (see Kafka.md for the full env list)
    environment:
      KAFKA_NODE_ID: 1
      KAFKA_PROCESS_ROLES: broker,controller
      KAFKA_LISTENERS: PLAINTEXT://:9092,CONTROLLER://:9093
      KAFKA_ADVERTISED_LISTENERS: PLAINTEXT://kafka:9092
      KAFKA_CONTROLLER_LISTENER_NAMES: CONTROLLER
      KAFKA_LISTENER_SECURITY_PROTOCOL_MAP: CONTROLLER:PLAINTEXT,PLAINTEXT:PLAINTEXT
      KAFKA_CONTROLLER_QUORUM_VOTERS: 1@kafka:9093
      KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 1
    networks: [backend]

  keycloak:
    image: quay.io/keycloak/keycloak:26.8
    command: start-dev --import-realm
    environment:
      KC_BOOTSTRAP_ADMIN_USERNAME: admin
      KC_BOOTSTRAP_ADMIN_PASSWORD: ${KEYCLOAK_ADMIN_PASSWORD}
      KC_HOSTNAME: http://localhost:8180
    ports: ["8180:8080"]
    volumes:
      - ./docker/keycloak:/opt/keycloak/data/import:ro
    networks: [backend]

  zipkin:
    image: openzipkin/zipkin
    ports: ["9411:9411"]
    networks: [backend]

  # ---------- platform ----------
  config-server:
    build: ./config-server
    volumes: ["./config-repo:/config-repo:ro"]
    environment:
      SPRING_PROFILES_ACTIVE: native
      SPRING_CLOUD_CONFIG_SERVER_NATIVE_SEARCH_LOCATIONS: file:/config-repo
    healthcheck: { test: ["CMD-SHELL", "curl -fs localhost:8888/actuator/health || exit 1"], interval: 10s, retries: 10 }
    networks: [backend]

  discovery-server:
    build: ./discovery-server
    ports: ["8761:8761"]
    depends_on: { config-server: { condition: service_healthy } }
    environment: *service-env
    networks: [backend]

  # ---------- business ----------
  employee-service:
    build: ./employee-service
    environment:
      <<: *service-env
      SPRING_DATASOURCE_URL: jdbc:postgresql://postgres:5432/employee_db
    depends_on:
      postgres: { condition: service_healthy }
      config-server: { condition: service_healthy }
    networks: [backend]

  # department-service: same as employee-service with department_db
  # leave-service: + depends_on rabbitmq (healthy), SPRING_DATASOURCE_URL .../leave_db
  # notification-service: + depends_on rabbitmq, kafka
  # announcement-service: + depends_on kafka

  # ---------- edge ----------
  api-gateway:
    build: ./api-gateway
    ports: ["8080:8080"]                   # the ONLY business port published to the host
    environment: *service-env
    depends_on: [discovery-server, keycloak]
    networks: [backend]

volumes:
  pg-data:

networks:
  backend:
    driver: bridge
```
```sql
-- docker/postgres/init.sql
CREATE DATABASE employee_db;
CREATE DATABASE department_db;
CREATE DATABASE leave_db;
```
> The JRE image used in our Dockerfiles may not include `curl`. Either install it in the Dockerfile, or use `wget`, or check the health with a small Java/actuator approach. Adjust the health checks to match.

---

## 10. Milestones (build it step by step)

Each milestone follows the learning path. **Finish it, run it, commit, then go to the next.**

| # | Milestone | Topics | Done when |
|---|---|---|---|
| **M1** | **department-service + employee-service** with JPA, H2 for now, CRUD, validation, error handling, paging | 1, 2, 3, 4 | `GET /api/employees?page=0&size=5` works locally |
| **M2** | **Tests**: `@DataJpaTest` repositories, `@WebMvcTest` controllers (MockMvc + `@MockitoBean`), unit tests for business rules | 5 | `./gradlew test` is green in both services |
| **M3** | **Dockerize**: Dockerfile per service, switch to **Postgres**, `docker-compose.yml` with postgres + both services | 6, 7 | `docker compose up -d --build`, data survives restarts |
| **M4** | **leave-service** calling employee-service with **Feign** (`/employees/{id}`, `/manager`) | 8 | Creating a leave checks that the employee exists |
| **M5** | **discovery-server (Eureka)**: services register; Feign uses `name = "employee-service"` (no URLs) | 9 | All services show in http://localhost:8761 |
| **M6** | **api-gateway**: routes `/api/employees/**` → `lb://employee-service`, etc.; only port 8080 exposed | 10 | Everything works through `localhost:8080` |
| **M7** | **config-server**: move every `application.yml` into `config-repo/` | 11 | Change a value in config-repo, restart a service, and it uses the new value |
| **M8** | **Resilience4j** on the Feign call (fallback: "employee info unavailable", leave saved as PENDING) + **Zipkin** in every service | 12 | Stop employee-service: leave-service still answers. One trace in Zipkin shows gateway → leave → employee |
| **M9** | **RabbitMQ**: leave-service publishes `LeaveRequested`/`LeaveDecided`; notification-service listens; DLQ set up | 13, 14 | Approving a leave logs a notification; a failing message lands in the DLQ |
| **M10** | **Kafka**: announcement-service publishes; notification-service consumes (consumer group) | 15 | `POST /api/announcements` shows up in the notification logs; replay works with a new group |
| **M11** | **Security**: Keycloak realm import, every service as a resource server, gateway checks JWT, roles on endpoints, Feign forwards the token | 16, 17 | No token → 401; Alice approving → 403; Bob approving → 200 |
| **M12** | **Polish**: README with run steps, Postman collection, health checks, `.env`, a few Testcontainers integration tests | all | A teammate can clone and run it with one command |

```
M1 ─► M2 ─► M3 ─► M4 ─► M5 ─► M6 ─► M7 ─► M8 ─► M9 ─► M10 ─► M11 ─► M12
└ Part 1 ┘  └P2┘  └──────────── Part 3 ────────────┘  └─ Part 4 ─┘  └ P5 ┘
```

---

## 11. Key Code Skeletons

### Feign client with circuit breaker (leave-service, M4/M5/M8)
```java
@FeignClient(name = "employee-service", path = "/api/employees")
public interface EmployeeClient {
    @GetMapping("/{id}")         EmployeeDto getEmployee(@PathVariable Long id);
    @GetMapping("/{id}/manager") EmployeeDto getManager(@PathVariable Long id);
}

@Service
public class EmployeeLookup {
    private final EmployeeClient client;
    public EmployeeLookup(EmployeeClient client) { this.client = client; }

    @CircuitBreaker(name = "employee-service", fallbackMethod = "managerFallback")
    @Retry(name = "employee-service")
    public EmployeeDto managerOf(Long employeeId) {
        return client.getManager(employeeId);
    }

    private EmployeeDto managerFallback(Long employeeId, Throwable ex) {
        return EmployeeDto.unknown();          // leave is saved; manager is resolved later
    }
}
```

### Forward the JWT on Feign calls (M11)
```java
@Bean
RequestInterceptor bearerTokenRelay() {
    return template -> {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwt) {
            template.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt.getToken().getTokenValue());
        }
    };
}
```

### Leave service: rules + event (M4/M9)
```java
@Service
@Transactional
public class LeaveService {
    private final LeaveRequestRepository repo;
    private final EmployeeLookup employees;
    private final RabbitTemplate rabbit;
    // constructor omitted

    public LeaveRequest request(Long employeeId, CreateLeaveRequest dto) {
        if (dto.endDate().isBefore(dto.startDate()))
            throw new BadRequestException("endDate must be on or after startDate");
        if (repo.existsOverlap(employeeId, dto.startDate(), dto.endDate()))
            throw new ConflictException("Overlapping leave request");

        LeaveRequest saved = repo.save(LeaveRequest.pending(employeeId, dto));
        EmployeeDto manager = employees.managerOf(employeeId);

        rabbit.convertAndSend("portal.exchange", "leave.requested",
                new LeaveRequestedEvent(saved.getId(), employeeId, dto.employeeName(),
                        manager.id(), manager.email(), dto.startDate(), dto.endDate(), dto.type().name()));
        return saved;
    }
}

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long> {
    @Query("""
           select count(l) > 0 from LeaveRequest l
           where l.employeeId = :emp and l.status in ('PENDING','APPROVED')
             and l.startDate <= :end and l.endDate >= :start
           """)
    boolean existsOverlap(Long emp, LocalDate start, LocalDate end);
}
```
> Publishing inside a DB transaction can send an event for a row that then rolls back. For the mini project this is fine. As a stretch goal, use the **Transactional Outbox** pattern or `@TransactionalEventListener(phase = AFTER_COMMIT)`.

### Gateway routes (M6, `config-repo/api-gateway.yml`)
```yaml
spring:
  cloud:
    gateway:
      server:
        webflux:
          routes:
            - id: employee-service
              uri: lb://employee-service
              predicates: [ "Path=/api/employees/**" ]
            - id: department-service
              uri: lb://department-service
              predicates: [ "Path=/api/departments/**" ]
            - id: leave-service
              uri: lb://leave-service
              predicates: [ "Path=/api/leaves/**" ]
            - id: announcement-service
              uri: lb://announcement-service
              predicates: [ "Path=/api/announcements/**" ]
```

### Role checks (M11)
```java
@PutMapping("/{id}/approve")
@PreAuthorize("hasRole('MANAGER')")
public LeaveResponse approve(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
    return leaveService.approve(id, jwt.getSubject());   // service checks that the caller is the employee's manager
}
```

### Listeners (M9/M10, notification-service)
```java
@RabbitListener(queues = "notification.leave")
public void onLeaveRequested(LeaveRequestedEvent e) {
    log.info("🔔 To {}: {} requested {} leave {} → {}", e.managerEmail(), e.employeeName(), e.type(), e.startDate(), e.endDate());
}

@KafkaListener(topics = "company.announcements", groupId = "notification-service")
public void onAnnouncement(AnnouncementPublishedEvent e) {
    log.info("📢 [{}] {}: {}", e.audience(), e.title(), e.body());
}
```

---

## 12. Testing the Whole Flow

```powershell
docker compose up -d --build
docker compose ps                                     # everything running / healthy

# 1. Get a token for Bob (dev only: password grant enabled on a test client; use Auth Code + PKCE in Postman normally)
$bob = (Invoke-RestMethod -Method Post http://localhost:8180/realms/company/protocol/openid-connect/token `
  -Body @{ grant_type="password"; client_id="portal-dev"; username="bob"; password="bob" }).access_token
$alice = (Invoke-RestMethod -Method Post http://localhost:8180/realms/company/protocol/openid-connect/token `
  -Body @{ grant_type="password"; client_id="portal-dev"; username="alice"; password="alice" }).access_token

# 2. Directory
Invoke-RestMethod http://localhost:8080/api/employees -Headers @{ Authorization = "Bearer $alice" }

# 3. Alice requests leave
$leave = Invoke-RestMethod -Method Post http://localhost:8080/api/leaves -ContentType "application/json" `
  -Headers @{ Authorization = "Bearer $alice" } `
  -Body '{"type":"VACATION","startDate":"2027-01-10","endDate":"2027-01-14","reason":"Family trip"}'

# 4. Bob approves it
Invoke-RestMethod -Method Put "http://localhost:8080/api/leaves/$($leave.id)/approve" -Headers @{ Authorization = "Bearer $bob" }

# 5. Check results
docker compose logs notification-service --tail 20   # 🔔 notifications
# RabbitMQ UI  http://localhost:15672   · Eureka http://localhost:8761
# Zipkin       http://localhost:9411    · Keycloak http://localhost:8180
```

**Failure drills (M8):**
| Drill | Expected |
|---|---|
| `docker compose stop employee-service`, then create a leave | Fallback response; circuit breaker shows OPEN in `/actuator/health` |
| `docker compose stop notification-service`, approve a leave, start it again | Messages wait in RabbitMQ, then get processed |
| Send a token for Alice to `/approve` | `403 Forbidden` |
| No token | `401 Unauthorized` |
| Start a new Kafka consumer group with `auto-offset-reset: earliest` | Old announcements are replayed |

---

## 13. Done Checklist and Stretch Goals

**Done checklist**
- [ ] Every service builds with `./gradlew build` and has tests
- [ ] `docker compose up -d --build` starts everything; only gateway (8080) + admin UIs are published
- [ ] Services register in Eureka and get their config from config-server
- [ ] All API calls go through the gateway and require a valid JWT
- [ ] Role rules work (EMPLOYEE / MANAGER / HR_ADMIN)
- [ ] leave → employee Feign call has a circuit breaker and fallback
- [ ] Leave events flow through RabbitMQ with a DLQ; announcements flow through Kafka
- [ ] One request is visible end-to-end in Zipkin
- [ ] README explains how to run and test it

**Stretch goals**
| Idea | Practices |
|---|---|
| Real emails with **Mailpit** (`axllent/mailpit`) + `spring-boot-starter-mail` | Integration |
| **Transactional Outbox** in leave-service | Reliable messaging |
| **audit-service** consuming everything from Kafka into its own DB | Event streaming, replay |
| Leave **balance** per employee (days left per year) | Business rules, JPA |
| **Frontend** (React/Angular) with Auth Code + PKCE, or gateway as a **BFF** with `oauth2Login` | OAuth2 client |
| **Rate limiting** on the gateway (Redis) | API Gateway filters |
| **Testcontainers** end-to-end tests (Postgres, RabbitMQ, Kafka, Keycloak) | Testing |
| **GitHub Actions** CI: build, test, push images | DevOps |
| Deploy to **Kubernetes** (replace Eureka/Config with K8s Services/ConfigMaps) | Next level |

See also: [Microservices.md](Microservices.md) · [API-Gateway.md](API-Gateway.md) · [FeignClient.md](FeignClient.md) · [Circuit-Breaker-Tracing.md](Circuit-Breaker-Tracing.md) · [RabbitMQ.md](RabbitMQ.md) · [Kafka.md](Kafka.md) · [OAuth2.md](OAuth2.md) · [Keycloak.md](Keycloak.md)
