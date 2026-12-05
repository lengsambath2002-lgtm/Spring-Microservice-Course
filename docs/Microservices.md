# Introduction to Microservices

## Table of Contents
> 📚 **Topic 1 of 18** in [Topics (learning path)](../README.md#topics-learning-path) · Start here · Next: [Gradle](Gradle.md) →

- [Monolith vs. Microservice](#monolith-vs-microservice)
  - [What is Monolith Architecture?](#what-is-monolith-architecture)
  - [Benefits of the Monolith Architecture](#benefits-of-the-monolith-architecture)
  - [Problems with the Monolith Architecture](#problems-with-the-monolith-architecture)
  - [What is Microservice Architecture?](#what-is-microservice-architecture)
  - [Benefits of the Microservice Architecture](#benefits-of-the-microservice-architecture)
  - [Challenges of the Microservice Architecture](#challenges-of-the-microservice-architecture)
  - [Monolith vs. Microservice Summary](#monolith-vs-microservice-summary)
- [Components of a Microservice Architecture](#components-of-a-microservice-architecture)
  - [Microservices](#microservices)
  - [Service Discovery](#service-discovery)
  - [API Gateway](#api-gateway)
  - [Service Orchestration](#service-orchestration)
  - [Externalized Configuration](#externalized-configuration)
  - [How the Components Fit Together](#how-the-components-fit-together)
- [Mapping to This Project](#mapping-to-this-project)

---

## Monolith vs. Microservice

### What is Monolith Architecture?

A **monolith** is an application built and deployed as **one single unit**. All features (users, products, orders, payments) live in **one codebase**, are packaged into **one jar/war**, run in **one process**, and usually share **one database**.

```
┌─────────────────────────────────────────┐
│          E-Commerce Application          │   ← one jar, one process
│  ┌────────┐ ┌─────────┐ ┌──────┐ ┌─────┐ │
│  │  User  │ │ Product │ │Order │ │ Pay │ │
│  └────────┘ └─────────┘ └──────┘ └─────┘ │
└────────────────────┬────────────────────┘
                     ▼
              ┌─────────────┐
              │ One Database │
              └─────────────┘
```

Inside, a monolith is usually split into layers:
```
Controller  →  Service  →  Repository  →  Database
```

Modules call each other through **plain method calls**:
```java
@Service
public class OrderService {
    private final UserService userService;        // same app → direct call
    private final PaymentService paymentService;

    public Order placeOrder(Long userId, Order order) {
        User user = userService.findById(userId);  // in-memory method call
        paymentService.charge(user, order.getTotal());
        return orderRepository.save(order);
    }
}
```

### Benefits of the Monolith Architecture

| Benefit | Why |
|---|---|
| **Simple to develop** | One project, one IDE, one codebase to understand |
| **Simple to test** | End-to-end tests run against one application |
| **Simple to deploy** | Copy one jar/war and run it |
| **Fast internal calls** | Method calls in memory, no network latency |
| **Easy transactions** | One database, so `@Transactional` covers everything (ACID) |
| **Easy debugging** | One process, one log, one stack trace |
| **Low operational cost** | No service discovery, gateway or distributed tracing needed |

A monolith is often the **right choice** for small teams, new products, MVPs and simple domains.

### Problems with the Monolith Architecture

As the application and team grow:

| Problem | Explanation |
|---|---|
| **Large, complex codebase** | Hard to understand; modules become tightly coupled ("big ball of mud") |
| **Slow builds and startup** | Every change rebuilds and restarts the whole app |
| **Deploy everything for any change** | A one-line fix in Payments redeploys Users, Orders and Products too |
| **Scaling is all-or-nothing** | If only Orders is busy, you must scale the **whole app** (more memory/CPU wasted) |
| **Low reliability** | A memory leak or crash in one module takes the entire application down |
| **Technology lock-in** | One language, one framework version; upgrading is risky and big |
| **Team bottlenecks** | Many developers in one codebase → merge conflicts, coordinated releases |
| **Hard to adopt new tech** | Can't try a new database or language for just one feature |

```
Only Orders has heavy traffic, but you must scale everything:

┌──────────────────┐ ┌──────────────────┐ ┌──────────────────┐
│ User Product     │ │ User Product     │ │ User Product     │
│ ORDER Payment    │ │ ORDER Payment    │ │ ORDER Payment    │
└──────────────────┘ └──────────────────┘ └──────────────────┘
```

### What is Microservice Architecture?

**Microservice architecture** builds an application as a **collection of small, independent services**. Each service:
- Focuses on **one business capability** (users, orders, payments…)
- Has its **own codebase** and is **deployed independently**
- Runs in its **own process** (often its own container)
- Owns its **own database** (*database per service*)
- Talks to other services over the **network** (REST/HTTP, gRPC, or messaging like Kafka/RabbitMQ)

```
                      ┌──────────────┐
      Client ───────► │ API Gateway  │
                      └──────┬───────┘
          ┌──────────────────┼──────────────────┐
          ▼                  ▼                  ▼
   ┌─────────────┐   ┌──────────────┐   ┌───────────────┐
   │ User Service│   │ Order Service│   │Payment Service│
   └──────┬──────┘   └──────┬───────┘   └───────┬───────┘
          ▼                 ▼                   ▼
      ┌───────┐         ┌───────┐           ┌───────┐
      │User DB│         │OrderDB│           │Pay DB │
      └───────┘         └───────┘           └───────┘
```

Services call each other over HTTP instead of method calls:
```java
@Service
public class OrderService {
    private final RestClient userClient = RestClient.create("http://user-service:8081");

    public Order placeOrder(Long userId, Order order) {
        UserDto user = userClient.get()
                .uri("/users/{id}", userId)
                .retrieve()
                .body(UserDto.class);       // network call to another service
        ...
    }
}
```

### Benefits of the Microservice Architecture

| Benefit | Explanation |
|---|---|
| **Independent deployment** | Change and release one service without touching the others |
| **Independent scaling** | Scale only the busy service (e.g., 5 × order-service, 1 × user-service) |
| **Fault isolation** | One failing service doesn't crash the whole system (with proper resilience) |
| **Technology freedom** | Each service can choose its own language, framework or database |
| **Small, understandable codebases** | Easier for new developers; faster builds and startup |
| **Team autonomy** | Small teams own a service end-to-end ("you build it, you run it") |
| **Faster delivery** | Many teams release in parallel, often several times a day |
| **Easier to replace** | A small service can be rewritten without a big-bang migration |

```
Only Orders has heavy traffic → scale only Orders:

┌──────┐  ┌───────┐ ┌───────┐ ┌───────┐  ┌─────────┐
│ User │  │ ORDER │ │ ORDER │ │ ORDER │  │ Payment │
└──────┘  └───────┘ └───────┘ └───────┘  └─────────┘
```

### Challenges of the Microservice Architecture

| Challenge | Explanation | Common solution |
|---|---|---|
| **Distributed system complexity** | Network calls can be slow or fail | Timeouts, retries, circuit breakers (Resilience4j) |
| **Service communication** | Services must find and call each other | Service discovery (Eureka), API gateway |
| **Data consistency** | No single `@Transactional` across databases | Saga pattern, eventual consistency, events |
| **Distributed debugging** | One request crosses many services and logs | Distributed tracing (Micrometer Tracing, Zipkin), centralized logging (ELK) |
| **Configuration management** | Many services × many environments | Spring Cloud Config Server |
| **Deployment and operations** | Many services to build, deploy and monitor | Docker, Docker Compose, Kubernetes, CI/CD |
| **Testing** | Integration tests involve many services | Contract tests, Testcontainers |
| **Security** | Every service must be protected | OAuth2/JWT, security at the gateway |
| **Network latency** | Remote calls are slower than method calls | Good service boundaries, caching, async messaging |
| **Higher cost** | More infrastructure and expertise needed | Start with a monolith; split when needed |

> **Rule of thumb:** Don't start with microservices just because they are popular. Many teams start with a **well-structured modular monolith** and extract services when there is a real need (scaling, team size, release speed).

### Monolith vs. Microservice Summary

| Aspect | Monolith | Microservice |
|---|---|---|
| Codebase | One | Many (one per service) |
| Deployment | All together | Each service independently |
| Scaling | Whole app | Per service |
| Database | Usually one shared | One per service |
| Communication | Method calls | Network (HTTP, messaging) |
| Failure impact | Whole app can go down | Isolated to one service |
| Technology | One stack | Mixed stacks possible |
| Transactions | Simple ACID | Distributed (Saga, eventual consistency) |
| Complexity | In the code | In the infrastructure / operations |
| Best for | Small teams, MVPs, simple domains | Large teams, complex domains, high scale |

---

## Components of a Microservice Architecture

### Microservices

The **business services** themselves: small Spring Boot applications, each responsible for one business capability.

Characteristics of a good microservice:
- **Single responsibility**: one business capability (bounded context)
- **Loosely coupled**: changes in one service rarely force changes in others
- **Highly cohesive**: related logic lives together
- **Owns its data**: no other service reads its database directly
- **Independently deployable**: own build, own image, own release
- **Communicates via APIs**: REST, gRPC, or events

```
user-service      → manages users          → user_db
order-service     → manages orders         → order_db
payment-service   → handles payments       → payment_db
notification-svc  → sends emails / SMS     → (none)
```

Communication styles:

| Style | Example | When |
|---|---|---|
| **Synchronous** | REST (`RestClient`, OpenFeign), gRPC | Need an immediate answer |
| **Asynchronous** | Kafka, RabbitMQ events | Fire-and-forget, decoupling, high load |

### Service Discovery

**Problem:** In a dynamic environment, service instances start, stop and scale all the time, and their IP addresses and ports change. Hard-coding `http://192.168.1.10:8081` doesn't work.

**Solution:** A **service registry** (phone book of services).
1. Each service **registers** itself on startup (name, host, port).
2. Services send **heartbeats**; dead instances are removed.
3. A client asks the registry for `user-service` and gets a list of live instances.
4. The client **load-balances** between them.

```
                ┌─────────────────────────┐
     register   │   Service Registry      │   register
  ┌───────────► │   (Eureka Server :8761) │ ◄───────────┐
  │             │  user-service → [a, b]  │             │
  │             │  order-service → [c]    │             │
  │             └───────────▲─────────────┘             │
  │                         │ lookup "user-service"     │
┌─┴────────────┐   ┌────────┴──────┐           ┌────────┴─────┐
│ user-service │◄──│ order-service │           │ user-service │
│ instance a   │   └───────────────┘           │ instance b   │
└──────────────┘                               └──────────────┘
```

| Type | How it works | Example |
|---|---|---|
| **Client-side discovery** | Client queries the registry and picks an instance | Netflix **Eureka** + Spring Cloud LoadBalancer |
| **Server-side discovery** | Client calls a load balancer/router that queries the registry | Kubernetes Services, AWS ELB |

Spring Cloud example:
```gradle
// Eureka Server
implementation 'org.springframework.cloud:spring-cloud-starter-netflix-eureka-server'

// Each microservice (client)
implementation 'org.springframework.cloud:spring-cloud-starter-netflix-eureka-client'
```
```java
@SpringBootApplication
@EnableEurekaServer
public class DiscoveryServerApplication { ... }
```
```properties
# in each client service
spring.application.name=user-service
eureka.client.service-url.defaultZone=http://localhost:8761/eureka/
```
Clients then call by **name** instead of host/port: `http://user-service/users` (with `@LoadBalanced`), or `lb://user-service` in the gateway.

Other tools: Consul, Zookeeper, Kubernetes DNS.

### API Gateway

**Problem:** Clients (web, mobile) shouldn't know every service's address, and cross-cutting concerns (auth, CORS, rate limiting) shouldn't be repeated in every service.

**Solution:** An **API Gateway**: the **single entry point** for all clients. It receives every request and routes it to the right service.

```
                         ┌──────────────────────────┐
  Web / Mobile ───────►  │       API Gateway        │
                         │  - routing               │──► /users/**   → user-service
                         │  - authentication (JWT)  │──► /orders/**  → order-service
                         │  - rate limiting         │──► /payments/**→ payment-service
                         │  - CORS, logging         │
                         └──────────────────────────┘
```

Responsibilities:

| Feature | Description |
|---|---|
| **Routing** | Map paths to services (`/users/**` → user-service) |
| **Load balancing** | Spread requests across instances (with service discovery) |
| **Authentication / authorization** | Validate JWT/OAuth2 tokens once at the edge |
| **Rate limiting** | Protect services from too many requests |
| **Resilience** | Timeouts, retries, circuit breakers, fallbacks |
| **Request/response transformation** | Add headers, rewrite paths |
| **Cross-cutting concerns** | CORS, logging, metrics, tracing |
| **Aggregation** | Combine results from several services into one response |

Spring Cloud Gateway example:
```gradle
implementation 'org.springframework.cloud:spring-cloud-starter-gateway-server-webmvc'
```
```properties
spring.cloud.gateway.server.webmvc.routes[0].id=user-service
spring.cloud.gateway.server.webmvc.routes[0].uri=lb://user-service
spring.cloud.gateway.server.webmvc.routes[0].predicates[0]=Path=/users/**
```

Other tools: Kong, NGINX, AWS API Gateway, Netflix Zuul (legacy).

### Service Orchestration

When a business process involves **several services**, something must coordinate them. There are two styles, plus **container orchestration** at the infrastructure level.

#### Orchestration (central coordinator)
One service (the **orchestrator**) tells the others what to do, step by step.

```
               ┌──────────────────────┐
               │  Order Orchestrator  │
               └──┬──────┬─────────┬──┘
     1. reserve   │      │ 2. pay  │ 3. notify
                  ▼      ▼         ▼
          ┌──────────┐ ┌─────────┐ ┌──────────────┐
          │Inventory │ │ Payment │ │ Notification │
          └──────────┘ └─────────┘ └──────────────┘
```
- ✅ The flow is visible in one place; easy to understand and monitor
- ❌ The orchestrator can become a central point of coupling
- Tools: Camunda, Temporal, Netflix Conductor, Spring State Machine

#### Choreography (event-driven)
No central coordinator. Each service **publishes events** and **reacts** to events from others.

```
Order Service ──"OrderCreated"──► [ Kafka / RabbitMQ ]
                                       │
              ┌────────────────────────┼────────────────────┐
              ▼                        ▼                    ▼
       Inventory Service        Payment Service     Notification Service
       ("StockReserved")        ("PaymentDone")     (sends email)
```
- ✅ Loosely coupled; easy to add new consumers
- ❌ The overall flow is harder to see and debug
- Tools: Kafka, RabbitMQ, Spring Cloud Stream

#### Saga pattern
Because each service has its own database, a business transaction is a **sequence of local transactions**. If one step fails, **compensating actions** undo the earlier steps (e.g., refund payment, release stock). A saga can be implemented with either orchestration or choreography.

#### Container orchestration
At the infrastructure level, orchestration also means **running and managing the service containers**: starting them, networking, scaling, health checks, restarts.

| Tool | Use |
|---|---|
| **Docker Compose** | Many containers on one machine (development) → see [Docker-Compose.md](Docker-Compose.md) |
| **Kubernetes** | Production clusters: auto-scaling, self-healing, rolling updates |

### Externalized Configuration

**Problem:** Each service needs configuration (database URLs, credentials, ports, feature flags) and it differs per environment (dev, test, prod). Putting it inside the jar means **rebuilding** for every change, and with many services it becomes unmanageable.

**Solution:** Keep configuration **outside the code** and load it at runtime. The **same image** runs in every environment with different config.

Ways to externalize configuration in Spring Boot:

| Method | Example |
|---|---|
| **Environment variables** | `SERVER_PORT=8081`, `SPRING_DATASOURCE_URL=...` (used in docker-compose.yml) |
| **Profiles** | `application-dev.properties`, `application-prod.properties`, `SPRING_PROFILES_ACTIVE=prod` |
| **Command-line arguments** | `java -jar app.jar --server.port=8081` |
| **External files** | `--spring.config.location=/config/` |
| **Config server** | Spring Cloud Config Server (central, Git-backed) |
| **Secrets managers** | Vault, Kubernetes Secrets, AWS Secrets Manager |

#### Spring Cloud Config Server
A central service that serves configuration for **all** services, usually stored in a **Git repository** (versioned, auditable).

```
          ┌──────────────┐
          │  Git repo    │   user-service.properties
          │  (configs)   │   user-service-prod.properties
          └──────┬───────┘   order-service.properties
                 ▼
       ┌───────────────────┐
       │  Config Server    │  :8888
       └──┬─────────────┬──┘
          ▼             ▼
   user-service    order-service      ← fetch config on startup
```

```gradle
// Config Server
implementation 'org.springframework.cloud:spring-cloud-config-server'

// Each client service
implementation 'org.springframework.cloud:spring-cloud-starter-config'
```
```java
@SpringBootApplication
@EnableConfigServer
public class ConfigServerApplication { ... }
```
```properties
# Config Server
server.port=8888
spring.cloud.config.server.git.uri=https://github.com/<you>/config-repo

# Client service
spring.application.name=user-service
spring.config.import=optional:configserver:http://localhost:8888
```

Benefits:
- **One place** to manage config for all services and environments
- **No rebuild** to change configuration
- **Versioned** history in Git
- **Refresh at runtime** with `@RefreshScope` and `/actuator/refresh` (or Spring Cloud Bus for all instances)

> Never commit secrets (passwords, API keys) in plain text. Use environment variables, encrypted values (`{cipher}...`) or a secrets manager.

### How the Components Fit Together

```
                         ┌────────────────────┐
                         │   Config Server    │  (externalized configuration)
                         └─────────┬──────────┘
                                   │ config on startup
                                   ▼
 Client ──► ┌─────────────┐   ┌──────────────────────────────────────┐
            │ API Gateway │──►│  user-service   order-service   ...  │  (microservices)
            └──────┬──────┘   └──────────────────┬───────────────────┘
                   │                             │ register / lookup
                   └──────────────┬──────────────┘
                                  ▼
                       ┌────────────────────┐
                       │  Discovery Server  │  (service discovery – Eureka)
                       └────────────────────┘

         All running as containers managed by Docker Compose / Kubernetes (orchestration)
```

Typical startup order:
1. **Config Server**: other services need their config first
2. **Discovery Server** (Eureka)
3. **Microservices**: register with Eureka
4. **API Gateway**: routes requests to services found in Eureka

| Component | Spring Cloud project | Default port |
|---|---|---|
| Config Server | Spring Cloud Config | 8888 |
| Service Discovery | Spring Cloud Netflix Eureka | 8761 |
| API Gateway | Spring Cloud Gateway | 8080 |
| Load Balancing | Spring Cloud LoadBalancer | – |
| Service calls | OpenFeign / RestClient | – |
| Resilience | Resilience4j (Spring Cloud Circuit Breaker) | – |
| Tracing | Micrometer Tracing + Zipkin | 9411 |
| Messaging | Spring Cloud Stream (Kafka / RabbitMQ) | – |

---

## Mapping to This Project

| Component | Status in this project |
|---|---|
| Microservices | ✅ `user-service` (port 8081) |
| API Gateway | 🟡 Root app (`spring-microservice`, port 8080) forwards `/users` with `RestClient` (can become Spring Cloud Gateway) |
| Service Discovery | ⬜ Not yet: uses Docker Compose service names (`http://user-service:8081`) |
| Externalized Configuration | 🟡 Environment variables in `docker-compose.yml` (`SERVER_PORT`, `USER_SERVICE_URL`) |
| Container Orchestration | ✅ Docker Compose |

Possible next steps:
1. Convert the root app into a **Spring Cloud Gateway**
2. Add a **Eureka discovery server** and register services
3. Add a **Config Server**
4. Add more services (e.g., `order-service`) with their own databases
