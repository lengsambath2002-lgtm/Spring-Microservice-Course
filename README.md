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

## Project Structure

```
spring microservice/
├── README.md
├── docs/
│   ├── Microservices.md            ← 1
│   ├── Gradle.md                   ← 2
│   ├── JPA-Hibernate.md            ← 3
│   ├── Spring-Data-JPA.md          ← 4
│   ├── Spring-Boot-Testing.md      ← 5
│   ├── Docker.md                   ← 6
│   ├── Docker-Compose.md           ← 7
│   ├── FeignClient.md              ← 8
│   ├── Service-Discovery.md        ← 9
│   ├── API-Gateway.md              ← 10
│   ├── Spring-Cloud-Config.md      ← 11
│   ├── Circuit-Breaker-Tracing.md  ← 12
│   ├── Message-Broker.md           ← 13
│   ├── RabbitMQ.md                 ← 14
│   ├── Kafka.md                    ← 15
│   ├── OAuth2.md                   ← 16
│   ├── Keycloak.md                 ← 17
│   └── Mini-Project-Company-Portal.md ← 18
├── docker-compose.yml
├── Dockerfile                      ← spring-microservice image
├── build.gradle
├── settings.gradle
├── src/main/java/com/lsb/spring_microservice/
│   ├── SpringMicroserviceApplication.java
│   └── HomeController.java
└── user-service/                   ← mini project seed (becomes employee-service)
    ├── Dockerfile                  ← user-service image
    ├── build.gradle
    └── src/main/java/com/lsb/user_servicce/
        ├── UserServiceApplication.java
        └── UserController.java
```

## Services

| Service | Image | Port |
|---|---|---|
| spring-microservice | `lsb23/spring-microservice:0.0.1` | 8080 |
| user-service | `lsb23/user-service:0.0.1` | 8081 |

> **user-service is part of the mini project.** It is the first version of the Company Portal's **employee-service** (same port 8081). See [Starting point in this repo](docs/Mini-Project-Company-Portal.md#mini-project-company-portal) for how it grows, milestone by milestone.

## Tech Stack
- Java 17
- Spring Boot 4.2.0
- Gradle (wrapper)
- Docker / Docker Compose

## Run

```powershell
docker compose up -d --build
docker compose ps
docker compose down
```

Without Docker:
```powershell
.\gradlew :user-service:bootRun                                     # port 8081
.\gradlew bootRun                                                  # port 8080
```

## Endpoints

| URL | Description |
|---|---|
| http://localhost:8080/ | spring-microservice status |
| http://localhost:8080/users | Users fetched from user-service |
| http://localhost:8081/ | user-service status |
| http://localhost:8081/users | All users |
| http://localhost:8081/users/{id} | One user |
