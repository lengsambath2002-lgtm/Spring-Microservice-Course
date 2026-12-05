# Docker Compose

## Table of Contents
> 📚 **Topic 7 of 18** in [Topics (learning path)](../README.md#topics-learning-path) · ← Previous: [Docker Deployment](Docker.md) · Next: [FeignClient](FeignClient.md) →

- [Compose](#compose)
  - [What is container orchestration?](#what-is-container-orchestration)
  - [What is Docker Compose?](#what-is-docker-compose)
  - [Installing Docker Compose plugin](#installing-docker-compose-plugin)
  - [Creating a Docker Compose File](#creating-a-docker-compose-file)
  - [Docker Compose CLI](#docker-compose-cli)
- [Docker Compose YML File](#docker-compose-yml-file)
  - [Version](#version)
  - [Services](#services)
  - [Volumes](#volumes)
  - [Network](#network)
- [This Project's docker-compose.yml](#this-projects-docker-composeyml)

---

## Compose

### What is container orchestration?

Container orchestration means managing many containers automatically: starting them in the right order, connecting them over a network, scaling them, restarting them when they fail, and handling their configuration and storage.

A Spring microservice system usually has many containers:

```
config-server → eureka-server → api-gateway → user-service, order-service → mysql, rabbitmq
```

Starting each one by hand with `docker run` takes a lot of typing and mistakes are easy to make. Orchestration tools fix that:

| Tool | Scope |
|---|---|
| **Docker Compose** | Many containers on **one host** (development, testing, small deployments) |
| Docker Swarm | A cluster of Docker hosts |
| Kubernetes | Production-grade orchestration across many machines |

### What is Docker Compose?

Docker Compose lets you **define and run applications made of several containers** using a single YAML file, `docker-compose.yml` (newer name: `compose.yaml`).

Without Compose:
```bash
docker network create ms-net
docker run -d --name mysql --network ms-net -e MYSQL_ROOT_PASSWORD=root mysql:8
docker run -d --name eureka --network ms-net -p 8761:8761 eureka-server
docker run -d --name user-service --network ms-net -p 8081:8081 user-service
```

With Compose, all of that lives in one file and starts with one command:
```bash
docker compose up -d
```

Main benefits:
- **Declarative:** you describe what should run, not the steps to start it
- **Reproducible:** anyone who has the file gets the same environment
- **Automatic networking:** services find each other by service name
- **Dependency order:** set with `depends_on`

### Installing Docker Compose plugin

Compose V2 is a **Docker CLI plugin**, so the command is `docker compose` with a space. The old standalone binary was `docker-compose` with a hyphen.

**Windows / macOS:** Docker Desktop already includes it.
```powershell
docker compose version
```

**Linux (Ubuntu/Debian):**
```bash
sudo apt-get update
sudo apt-get install docker-compose-plugin
docker compose version
```

**Linux manual install:**
```bash
mkdir -p ~/.docker/cli-plugins
curl -SL https://github.com/docker/compose/releases/latest/download/docker-compose-linux-x86_64 \
  -o ~/.docker/cli-plugins/docker-compose
chmod +x ~/.docker/cli-plugins/docker-compose
```

### Creating a Docker Compose File

Create `docker-compose.yml` in the project root:

```
spring-microservice/
├── docker-compose.yml
├── Dockerfile
└── user service/
    └── Dockerfile
```

A minimal example:
```yaml
services:
  mysql:
    image: mysql:8.0
    environment:
      MYSQL_ROOT_PASSWORD: root
      MYSQL_DATABASE: userdb
    ports:
      - "3306:3306"

  user-service:
    build: ./user-service
    ports:
      - "8081:8081"
    depends_on:
      - mysql
```

A typical two-stage Spring Boot `Dockerfile` (Gradle):
```dockerfile
# ---- Stage 1: build the jar ----
FROM eclipse-temurin:17-jdk AS build
WORKDIR /app
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew
RUN ./gradlew dependencies --no-daemon > /dev/null 2>&1 || true
COPY src src
RUN ./gradlew bootJar --no-daemon

# ---- Stage 2: run the jar ----
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/build/libs/*.jar app.jar
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]
```

### Docker Compose CLI

| Command | Purpose |
|---|---|
| `docker compose up` | Create and start all services |
| `docker compose up -d` | Same, in the background (detached) |
| `docker compose up --build` | Rebuild images, then start |
| `docker compose up -d --build user-service` | Rebuild and restart one service |
| `docker compose down` | Stop and remove containers and networks |
| `docker compose down -v` | Same, and also remove volumes ⚠️ deletes data |
| `docker compose down --rmi all` | Same, and also remove images |
| `docker compose ps` | List running services |
| `docker compose logs -f user-service` | Follow one service's logs |
| `docker compose build` | Build images only |
| `docker compose build --no-cache` | Build from scratch, ignoring the cache |
| `docker compose start` / `stop` | Start or stop existing containers |
| `docker compose restart user-service` | Restart one service |
| `docker compose exec user-service sh` | Open a shell inside a running container |
| `docker compose pull` / `push` | Pull or push images |
| `docker compose config` | Check the file and print the merged result |
| `docker compose up -d --scale user-service=3` | Run 3 instances of a service |
| `docker compose -f other.yml up` | Use a different file |

---

## Docker Compose YML File

A Compose file has four main top-level sections:

```yaml
version: "3.8"   # optional / obsolete
services:   {}   # containers
volumes:    {}   # persistent storage
networks:   {}   # communication between containers
```

### Version

```yaml
version: "3.8"
```
- In old Compose (V1), this set which file-format features you could use (`2.x`, `3.x`).
- **Compose V2 ignores it.** It follows the unified *Compose Specification*, and recent versions print a warning that `version` is obsolete.
- Best practice now is to **leave it out**. You'll still see it often in tutorials and older projects.

### Services

Each service becomes one or more containers. These are the most common keys:

```yaml
services:
  user-service:
    image: lsb23/user-service:0.0.1     # use an existing image (or name the built one)
    build:                              # build one from a Dockerfile
      context: ./user-service
      dockerfile: Dockerfile
    container_name: user-service
    ports:
      - "8081:8081"                     # "HOST:CONTAINER"
    environment:
      SPRING_PROFILES_ACTIVE: docker
      SPRING_DATASOURCE_URL: jdbc:mysql://mysql:3306/userdb
    env_file:
      - .env
    depends_on:
      mysql:
        condition: service_healthy      # wait until MySQL is actually ready
    restart: unless-stopped             # no | always | on-failure | unless-stopped
    networks:
      - backend
    volumes:
      - ./logs:/app/logs
    healthcheck:
      test: ["CMD", "curl", "-f", "http://localhost:8081/actuator/health"]
      interval: 10s
      timeout: 5s
      retries: 5
```

Key points:
- **`image` vs `build`:** `image` pulls an image that already exists. `build` creates one from your Dockerfile. If you set both, the built image gets the `image` name.
- **`depends_on`** controls start order only. Add `condition: service_healthy` plus a `healthcheck` if you need to wait until a service is actually ready.
- **Service name = hostname.** Inside the network, `user-service` reaches MySQL at `mysql:3306`, not `localhost`.
- Spring Boot maps environment variables to properties automatically, so `SERVER_PORT` becomes `server.port` and `SPRING_DATASOURCE_URL` becomes `spring.datasource.url`.

### Volumes

Containers are temporary; volumes keep data after a container is removed.

```yaml
services:
  mysql:
    image: mysql:8.0
    volumes:
      - mysql-data:/var/lib/mysql                          # named volume
      - ./init.sql:/docker-entrypoint-initdb.d/init.sql    # bind mount

volumes:
  mysql-data:          # Docker creates and manages this volume
```

| Type | Syntax | Use case |
|---|---|---|
| **Named volume** | `mysql-data:/var/lib/mysql` | Database data; managed by Docker |
| **Bind mount** | `./config:/app/config` | Sharing host files such as config, source code or init scripts |
| **Anonymous volume** | `/var/lib/mysql` | Temporary; hard to track |

`docker compose down` **keeps** named volumes. `docker compose down -v` **deletes** them.

### Network

By default, Compose creates one network for the project (`<project>_default`), and every service joins it. You can define your own networks to keep groups of services apart:

```yaml
services:
  api-gateway:
    networks: [frontend, backend]
  user-service:
    networks: [backend]
  mysql:
    networks: [backend]

networks:
  frontend:
    driver: bridge
  backend:
    driver: bridge
```

| Driver | Description |
|---|---|
| `bridge` | Default; a private network on a single host |
| `host` | The container shares the host's network directly |
| `overlay` | Spans several hosts (Swarm) |
| `none` | No networking |

In this example the gateway can reach `user-service`, but nothing on `frontend` can reach `mysql` directly.

---

## This Project's docker-compose.yml

```yaml
services:
  spring-microservice:
    build:
      context: .
      dockerfile: Dockerfile
    image: lsb23/spring-microservice:0.0.1
    container_name: spring-microservice
    ports:
      - "8080:8080"
    environment:
      SERVER_PORT: 8080
      USER_SERVICE_URL: http://user-service:8081   # service name, not localhost
    depends_on:
      - user-service
    restart: on-failure
    networks:
      - backend

  user-service:
    build:
      context: "./user service"   # quoted because the folder name has a space
      dockerfile: Dockerfile
    image: lsb23/user-service:0.0.1
    container_name: user-service
    ports:
      - "8081:8081"
    environment:
      SERVER_PORT: 8081
    restart: on-failure
    networks:
      - backend

networks:
  backend:
    driver: bridge
```

How one service calls the other over the Compose network:
```
Browser ──► localhost:8080/users
              │  spring-microservice
              │  calls http://user-service:8081/users
              ▼
            user-service ──► [{"id":1,"name":"Alice"},{"id":2,"name":"Bob"}]
```

### Run it
```powershell
docker compose up -d --build
docker compose ps
docker compose logs -f user-service
docker compose down
```

### Endpoints
| URL | Response |
|---|---|
| http://localhost:8080/ | `{"service":"spring-microservice","status":"UP"}` |
| http://localhost:8080/users | Users fetched from user-service |
| http://localhost:8081/ | `{"service":"user-service","status":"UP"}` |
| http://localhost:8081/users | `[{"id":1,"name":"Alice"},{"id":2,"name":"Bob"}]` |
| http://localhost:8081/users/1 | `{"id":1,"name":"Alice"}` |

### Troubleshooting
| Problem | Cause / fix |
|---|---|
| Container `Exited (0)` right after start | The app finished normally because it has no web server. Add `spring-boot-starter-web`. |
| **Whitelabel Error Page** (404) | The server is running but no controller maps that URL. Add a `@RestController`. |
| Service can't reach `localhost:8081` | Inside Docker, use the service name: `http://user-service:8081`. |
