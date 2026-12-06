# Docker Deployment

## Table of Contents
> 📚 **Topic 6 of 18** in [Topics (learning path)](../README.md#topics-learning-path) · ← Previous: [Spring Boot Testing](Spring-Boot-Testing.md) · Next: [Docker Compose](Docker-Compose.md) →

- [Introduction to Docker](#introduction-to-docker)
  - [What is Docker?](#what-is-docker)
  - [Brief History of Docker](#brief-history-of-docker)
  - [Benefits of Using Docker](#benefits-of-using-docker)
  - [Docker Use Cases](#docker-use-cases)
- [Basic Docker Concepts](#basic-docker-concepts)
  - [What is a Dockerfile?](#what-is-a-dockerfile)
  - [What are Docker Images?](#what-are-docker-images)
  - [What are Docker Containers?](#what-are-docker-containers)
  - [Dockerfile Commands](#dockerfile-commands)
- [Container Lifecycle](#container-lifecycle)
  - [Container Lifecycle States](#container-lifecycle-states)
  - [Basic Docker CLI Commands](#basic-docker-cli-commands)
- [Docker Storage](#docker-storage)
  - [What is Docker Storage?](#what-is-docker-storage)
  - [Three Docker Storage Mount Types](#three-docker-storage-mount-types)
- [Docker Networks](#docker-networks)
  - [What are Docker Networks?](#what-are-docker-networks)
  - [Importance of Docker Networks](#importance-of-docker-networks)
  - [User-defined bridge networks](#user-defined-bridge-networks)
  - [Host network](#host-network)
- [Docker Hub](#docker-hub)
  - [Publishing images to Docker Hub](#publishing-images-to-docker-hub)
  - [Pulling images from Docker Hub](#pulling-images-from-docker-hub)
- [Best Practices](#best-practices)
- [This Project](#this-project)

---

## Introduction to Docker

### What is Docker?

**Docker** is an open-source platform for **building, shipping and running applications in containers**.

A **container** packages an application **together with everything it needs**: code, runtime (e.g., Java 17), libraries, system tools and configuration. The container runs the same way on any machine that has Docker: your laptop, a test server or the cloud.

> "It works on my machine" → with Docker, **your machine ships with the app**.

#### Containers vs. Virtual Machines

```
        Virtual Machines                         Containers
┌──────┐ ┌──────┐ ┌──────┐            ┌──────┐ ┌──────┐ ┌──────┐
│ App A│ │ App B│ │ App C│            │ App A│ │ App B│ │ App C│
│ Libs │ │ Libs │ │ Libs │            │ Libs │ │ Libs │ │ Libs │
│Guest │ │Guest │ │Guest │            └──────┘ └──────┘ └──────┘
│  OS  │ │  OS  │ │  OS  │            ┌──────────────────────────┐
└──────┘ └──────┘ └──────┘            │      Docker Engine       │
┌──────────────────────────┐          ├──────────────────────────┤
│        Hypervisor        │          │     Host OS (kernel)     │
├──────────────────────────┤          ├──────────────────────────┤
│         Host OS          │          │      Infrastructure      │
├──────────────────────────┤          └──────────────────────────┘
│      Infrastructure      │
└──────────────────────────┘
```

| | Virtual Machine | Container |
|---|---|---|
| Includes | Full guest OS | Only app + libraries (shares host kernel) |
| Size | GBs | MBs |
| Startup | Minutes | Seconds (or less) |
| Isolation | Strong (hardware-level) | Process-level (namespaces, cgroups) |
| Density | Few per host | Many per host |

#### Docker architecture

```
┌──────────────┐  REST API   ┌─────────────────────────────┐        ┌──────────────┐
│ Docker Client│ ──────────► │ Docker Daemon (dockerd)     │ ◄────► │   Registry   │
│ docker build │             │  - images                   │  pull  │ (Docker Hub) │
│ docker run   │             │  - containers               │  push  └──────────────┘
│ docker pull  │             │  - networks, volumes        │
└──────────────┘             └─────────────────────────────┘
```
- **Docker Client**: the `docker` CLI you type commands into
- **Docker Daemon (`dockerd`)**: background service that builds and runs containers
- **Registry**: stores images (Docker Hub, GitHub Container Registry, AWS ECR…)
- **Docker Desktop**: app for Windows/macOS that bundles all of this (plus a Linux VM / WSL 2)

### Brief History of Docker

| Year | Event |
|---|---|
| 1979–2008 | Container ideas mature in Unix/Linux: `chroot` (1979), FreeBSD Jails (2000), Solaris Zones (2004), Linux cgroups and **LXC** (2008) |
| 2010 | **dotCloud**, a PaaS company founded by Solomon Hykes and others, builds internal container tooling |
| **2013** | Solomon Hykes demos Docker at **PyCon** (March); Docker is **open-sourced**. dotCloud renames itself **Docker, Inc.** |
| 2014 | Docker replaces LXC with its own **libcontainer**; **Docker 1.0** released (June). Docker Hub grows fast |
| 2015 | **Open Container Initiative (OCI)** founded to standardize image and runtime formats; `runc` donated |
| 2016 | Docker for Mac and Windows; Swarm mode built into Docker Engine |
| 2017 | **containerd** donated to the CNCF; Docker introduces multi-stage builds and the **Moby** project |
| 2019 | Docker Enterprise sold to **Mirantis**; Docker, Inc. refocuses on developer tools (Desktop, Hub) |
| 2020+ | Kubernetes moves from Docker to containerd as runtime (2020–2022); Docker images still work because they follow the OCI standard. **Compose V2** becomes a CLI plugin (`docker compose`) |

### Benefits of Using Docker

| Benefit | Explanation |
|---|---|
| **Consistency / portability** | Same image runs identically on dev, test and production ("build once, run anywhere") |
| **Isolation** | Each container has its own filesystem, processes and network; apps don't conflict (e.g., Java 17 and Java 21 side by side) |
| **Lightweight** | Shares the host kernel: small images, low memory, starts in seconds |
| **Fast deployment and rollback** | Deploy a new image tag; roll back by running the previous tag |
| **Scalability** | Start more containers of the same image to handle more load |
| **Version control for environments** | Dockerfile is code: reviewed, versioned in Git, reproducible |
| **Fast onboarding** | New developer runs `docker compose up` instead of installing MySQL, Kafka, Redis manually |
| **Efficient resource use** | Many containers on one host; better than one VM per app |
| **Ecosystem** | Thousands of official images (MySQL, Redis, Nginx, Kafka…) on Docker Hub |
| **CI/CD friendly** | Build image in CI → push to registry → deploy anywhere |

### Docker Use Cases

| Use case | Example |
|---|---|
| **Microservices** | Each service (user-service, order-service) in its own container |
| **Consistent dev environments** | Whole stack (app + MySQL + Redis) started with Docker Compose |
| **CI/CD pipelines** | Build, test and package inside containers; deploy the same image |
| **Running dependencies locally** | `docker run -d -p 3306:3306 mysql:8` instead of installing MySQL |
| **Integration testing** | Testcontainers starts real databases for tests |
| **Cloud deployment** | AWS ECS, Azure Container Apps, Google Cloud Run, Kubernetes |
| **Legacy app modernization** | Package old apps with their exact old runtime |
| **Isolation / sandboxing** | Run untrusted or experimental code safely |
| **Multiple versions side by side** | Java 8 app and Java 21 app on the same server |

---

## Basic Docker Concepts

```
 Dockerfile ──── docker build ───► Image ──── docker run ───► Container
 (recipe)                          (template / snapshot)      (running instance)
                                     │  ▲
                         docker push │  │ docker pull
                                     ▼  │
                                  Registry (Docker Hub)
```

Analogy for Java developers:

| Docker | Java |
|---|---|
| Dockerfile | Source code (`.java`) |
| Image | Class (`.class`) / blueprint |
| Container | Object (instance) created with `new` |
| Registry | Maven Central |

### What is a Dockerfile?

A **Dockerfile** is a **text file of instructions** that tells Docker how to build an image, step by step: which base image to start from, what files to copy, what commands to run, and how to start the app.

This project's Dockerfile (multi-stage, Gradle):
```dockerfile
# ---- Stage 1: build the jar ----
FROM eclipse-temurin:17-jdk AS build          # base image with JDK
WORKDIR /app                                  # working directory
COPY gradlew settings.gradle build.gradle ./  # copy build files
COPY gradle gradle
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew
RUN ./gradlew dependencies --no-daemon > /dev/null 2>&1 || true   # cache dependencies
COPY src src                                  # copy source code
RUN ./gradlew bootJar --no-daemon             # build the jar

# ---- Stage 2: run the jar ----
FROM eclipse-temurin:17-jre                   # smaller runtime-only image
WORKDIR /app
COPY --from=build /app/build/libs/*.jar app.jar   # copy only the jar from stage 1
EXPOSE 8081                                   # document the port
ENTRYPOINT ["java", "-jar", "app.jar"]        # start command
```

Build it:
```powershell
docker build -t lsb23/user-service:0.0.1 .
```

### What are Docker Images?

A **Docker image** is a **read-only template** containing everything to run an app: filesystem, libraries, runtime, app code and the default start command.

Key properties:
- **Layered**: each Dockerfile instruction (`FROM`, `COPY`, `RUN`…) creates a **layer**. Layers are cached and shared between images.
- **Immutable**: once built, an image never changes; a change produces a new image.
- **Identified by name and tag**: `repository:tag`, e.g. `lsb23/user-service:0.0.1`. No tag means `:latest`.

```
lsb23/user-service:0.0.1
┌────────────────────────────────────┐
│ COPY app.jar                       │  ← your layer (changes often)
├────────────────────────────────────┤
│ WORKDIR /app                       │
├────────────────────────────────────┤
│ eclipse-temurin:17-jre (Java)      │  ← shared base layers (cached)
├────────────────────────────────────┤
│ Ubuntu base                        │
└────────────────────────────────────┘
```

Full image name format:
```
[registry/][username/]repository[:tag]

mysql:8.0                         → Docker Hub official image
lsb23/user-service:0.0.1          → Docker Hub user image
ghcr.io/lsb23/user-service:0.0.1  → GitHub Container Registry
```

### What are Docker Containers?

A **container** is a **running instance of an image**. Docker adds a thin **writable layer** on top of the read-only image layers.

```
┌──────────────────────────────┐
│ Writable container layer     │  ← logs, temp files (lost when container is removed)
├──────────────────────────────┤
│ Image layers (read-only)     │  ← shared by all containers of this image
└──────────────────────────────┘
```

- One image → **many containers** (e.g., 3 × user-service)
- Each container is **isolated**: own filesystem, processes, network interface
- Containers are **ephemeral**: remove one and its writable layer is gone (use **volumes** for data you want to keep)
- A container runs as long as its **main process** (`ENTRYPOINT`/`CMD`) runs. When the process exits, the container stops. (That's why a Spring Boot app without a web server exits right away.)

```powershell
docker run -d --name user-service -p 8081:8081 lsb23/user-service:0.0.1
```

### Dockerfile Commands

| Instruction | Purpose | Example |
|---|---|---|
| `FROM` | Base image (must be first; multiple = multi-stage) | `FROM eclipse-temurin:17-jre` |
| `WORKDIR` | Set working directory (created if missing) | `WORKDIR /app` |
| `COPY` | Copy files from build context into image | `COPY build/libs/app.jar app.jar` |
| `ADD` | Like COPY, plus URLs and auto-extracting tar files | `ADD app.tar.gz /opt/` |
| `RUN` | Run a command **at build time** (creates a layer) | `RUN apt-get update && apt-get install -y curl` |
| `CMD` | Default command/arguments **at run time** (can be overridden) | `CMD ["java", "-jar", "app.jar"]` |
| `ENTRYPOINT` | Main executable **at run time** (harder to override) | `ENTRYPOINT ["java", "-jar", "app.jar"]` |
| `EXPOSE` | Document which port the app listens on (doesn't publish it) | `EXPOSE 8080` |
| `ENV` | Environment variable (build and run time) | `ENV SPRING_PROFILES_ACTIVE=prod` |
| `ARG` | Build-time variable only | `ARG JAR_FILE=build/libs/*.jar` |
| `LABEL` | Metadata | `LABEL authors="lsb23"` |
| `USER` | Run as a specific user (security) | `USER spring` |
| `VOLUME` | Declare a mount point for persistent data | `VOLUME /tmp` |
| `HEALTHCHECK` | Command Docker runs to check health | `HEALTHCHECK CMD curl -f http://localhost:8080/actuator/health \|\| exit 1` |

**`RUN` vs `CMD` vs `ENTRYPOINT`:**
- `RUN` → executes **during `docker build`** (install packages, compile code)
- `CMD` → default command **when the container starts**; replaced by args to `docker run image <cmd>`
- `ENTRYPOINT` → fixed executable **when the container starts**; `CMD` (or `docker run` args) become its arguments

```dockerfile
ENTRYPOINT ["java", "-jar", "app.jar"]
CMD ["--server.port=8080"]
# docker run image                    → java -jar app.jar --server.port=8080
# docker run image --server.port=9090 → java -jar app.jar --server.port=9090
```

**`COPY` vs `ADD`:** prefer `COPY` (simple, predictable). Use `ADD` only for auto-extracting local tar files.

**Exec form vs shell form:** prefer exec form `["java", "-jar", "app.jar"]`. Shell form `java -jar app.jar` runs through `/bin/sh`, so the app doesn't receive stop signals (SIGTERM) properly.

---

## Container Lifecycle

### Container Lifecycle States

```
                docker create
   (image) ─────────────────────► Created
                                     │ docker start
                                     ▼
               docker run      ┌──────────┐   docker pause    ┌────────┐
   (image) ──────────────────► │ Running  │ ────────────────► │ Paused │
                               │          │ ◄──────────────── │        │
                               └──┬────▲──┘   docker unpause  └────────┘
         docker stop / kill /     │    │ docker start / restart
         main process exits       ▼    │
                               ┌──────────┐
                               │  Exited  │  (Stopped)
                               └────┬─────┘
                                    │ docker rm
                                    ▼
                                 Removed (Deleted)
```

| State | Meaning |
|---|---|
| **Created** | Container exists but hasn't started (`docker create`) |
| **Running** | Main process is running (`docker run` = create + start) |
| **Paused** | Processes frozen in memory (`docker pause`) |
| **Exited / Stopped** | Main process ended or was stopped; filesystem still kept |
| **Restarting** | Docker is restarting it (restart policy) |
| **Removed** | Container and its writable layer deleted (`docker rm`) |
| **Dead** | Failed to be removed (rare) |

Exit codes (see them in `docker ps -a`):
- `Exited (0)` → process finished normally (e.g., app with no web server)
- `Exited (1)` → application error
- `Exited (137)` → killed (SIGKILL / out of memory)
- `Exited (143)` → stopped gracefully (SIGTERM, from `docker stop`)

`docker stop` sends **SIGTERM**, waits 10 seconds, then sends **SIGKILL**. `docker kill` sends SIGKILL immediately.

**Restart policies** (`docker run --restart <policy>`):

| Policy | Behavior |
|---|---|
| `no` | Never restart (default) |
| `on-failure[:N]` | Restart only on non-zero exit code |
| `always` | Always restart, including after Docker restarts |
| `unless-stopped` | Like `always`, but not if you stopped it manually |

### Basic Docker CLI Commands

#### Images
| Command | Description |
|---|---|
| `docker build -t name:tag .` | Build an image from the Dockerfile in `.` |
| `docker build --no-cache -t name:tag .` | Build without cache |
| `docker images` / `docker image ls` | List images |
| `docker pull mysql:8.0` | Download an image |
| `docker push lsb23/user-service:0.0.1` | Upload an image |
| `docker tag src:tag new:tag` | Give an image another name |
| `docker rmi name:tag` | Remove an image |
| `docker image prune` | Remove dangling (untagged) images |
| `docker history name:tag` | Show image layers |
| `docker inspect name:tag` | Show detailed info |

#### Containers
| Command | Description |
|---|---|
| `docker run -d --name app -p 8080:8080 image` | Create and start in background |
| `docker run -it ubuntu bash` | Interactive container with a shell |
| `docker run --rm image` | Remove automatically when it stops |
| `docker run -e KEY=value image` | Set environment variable |
| `docker ps` | List running containers |
| `docker ps -a` | List all containers (including stopped) |
| `docker stop app` / `docker start app` | Stop / start |
| `docker restart app` | Restart |
| `docker pause app` / `docker unpause app` | Freeze / resume |
| `docker kill app` | Force stop |
| `docker rm app` | Remove a stopped container |
| `docker rm -f app` | Force remove a running container |
| `docker logs -f app` | Follow logs |
| `docker exec -it app sh` | Open a shell inside a running container |
| `docker inspect app` | Detailed info (IP, mounts, env…) |
| `docker stats` | Live CPU / memory usage |
| `docker cp app:/app/logs ./logs` | Copy files out of / into a container |
| `docker container prune` | Remove all stopped containers |

#### System
| Command | Description |
|---|---|
| `docker version` / `docker info` | Docker version / system info |
| `docker system df` | Disk usage |
| `docker system prune` | Remove stopped containers, unused networks, dangling images |
| `docker system prune -a --volumes` | ⚠️ Remove everything unused, including volumes |

`docker run` options:
| Option | Meaning |
|---|---|
| `-d` | Detached (background) |
| `-p 8080:80` | Publish port `HOST:CONTAINER` |
| `--name` | Container name |
| `-e` / `--env-file` | Environment variables |
| `-v` / `--mount` | Volumes / bind mounts |
| `--network` | Connect to a network |
| `--restart` | Restart policy |
| `--rm` | Auto-remove on exit |
| `-it` | Interactive terminal |
| `-m 512m` / `--cpus 1` | Memory / CPU limits |

---

## Docker Storage

### What is Docker Storage?

A container's writable layer is **temporary**: when the container is removed, its data is **lost**. It is also slow and tied to that one container.

**Docker storage** lets containers **save data outside the container** so it:
- **Persists** after the container is removed or recreated (e.g., database files)
- Can be **shared** between containers
- Can be **shared with the host** (config files, source code)

```
Without a volume:                    With a volume:
docker rm mysql → data gone ❌        docker rm mysql → data kept in volume ✅
```

### Three Docker Storage Mount Types

```
              ┌──────────────────────── Host ─────────────────────────┐
              │                                                       │
              │  Filesystem          Docker area          Memory      │
              │  (any path)          /var/lib/docker/     (RAM)       │
              │      │               volumes/                │        │
              │      │                   │                   │        │
              │  bind mount           volume              tmpfs       │
              │      │                   │                   │        │
              │      └───────────────────┼───────────────────┘        │
              │                    ┌─────▼─────┐                      │
              │                    │ Container │                      │
              │                    └───────────┘                      │
              └───────────────────────────────────────────────────────┘
```

#### 1. Volumes (recommended)
Created and **managed by Docker**, stored in Docker's area (`/var/lib/docker/volumes/` on Linux).

```powershell
docker volume create mysql-data
docker run -d --name mysql -e MYSQL_ROOT_PASSWORD=root `
  -v mysql-data:/var/lib/mysql mysql:8.0

docker volume ls
docker volume inspect mysql-data
docker volume rm mysql-data
docker volume prune
```
- ✅ Persist independently of containers; easy to back up and share
- ✅ Work the same on Linux, Windows and macOS; best performance on Docker Desktop
- **Use for:** databases, persistent application data

#### 2. Bind mounts
Mount **any file or folder from the host** into the container.

```powershell
docker run -d -v "D:\spring microservice\config:/app/config" lsb23/user-service:0.0.1
# or
docker run -d --mount type=bind,source="D:\spring microservice\config",target=/app/config lsb23/user-service:0.0.1
```
- ✅ Changes on the host are visible immediately in the container (and the other way round)
- ❌ Depends on the host's folder structure; less portable; the container can modify host files
- **Use for:** config files, source code during development, sharing logs

#### 3. tmpfs mounts
Stored **only in the host's memory** (RAM); never written to disk. Linux only.

```bash
docker run -d --tmpfs /app/tmp lsb23/user-service:0.0.1
# or
docker run -d --mount type=tmpfs,target=/app/tmp,tmpfs-size=64m lsb23/user-service:0.0.1
```
- ✅ Very fast; data disappears when the container stops (good for secrets/temp data)
- ❌ Not persistent; can't be shared between containers
- **Use for:** temporary files, caches, sensitive data you don't want on disk

#### Comparison

| | Volume | Bind mount | tmpfs |
|---|---|---|---|
| Location | Docker-managed area | Any host path | Host memory |
| Managed by | Docker | You | Docker |
| Persists after container removal | ✅ | ✅ | ❌ |
| Shareable between containers | ✅ | ✅ | ❌ |
| Portable | ✅ | ❌ | ✅ |
| Typical use | Databases | Config / source code | Temp / secrets |
| Syntax | `-v name:/path` | `-v /host/path:/path` | `--tmpfs /path` |

`-v` vs `--mount`: both work. `--mount` is more explicit (`type=`, `source=`, `target=`) and recommended for clarity.

---

## Docker Networks

### What are Docker Networks?

A **Docker network** is a virtual network that lets containers **communicate with each other**, with the host, and with the outside world, while staying isolated from containers on other networks.

Network drivers:

| Driver | Description |
|---|---|
| `bridge` | Default. Private network on one host; containers talk to each other; ports published with `-p` |
| `host` | Container uses the host's network directly (no isolation, no `-p`) |
| `none` | No networking at all |
| `overlay` | Connects containers across **multiple hosts** (Docker Swarm) |
| `macvlan` | Container gets its own MAC/IP address on the physical network |

```powershell
docker network ls
```
```
NETWORK ID     NAME      DRIVER
xxxxxxxxxxxx   bridge    bridge     ← default bridge
xxxxxxxxxxxx   host      host
xxxxxxxxxxxx   none      null
```

### Importance of Docker Networks

| Why | Explanation |
|---|---|
| **Service-to-service communication** | Microservices must call each other (gateway → user-service → DB) |
| **Name-based discovery** | On user-defined networks, containers find each other by **name** (built-in DNS), not by changing IPs |
| **Isolation and security** | Containers on different networks can't reach each other; e.g., the database is only on the `backend` network |
| **Control of exposure** | Only published ports (`-p`) are reachable from outside; internal services stay hidden |
| **Environment parity** | Same networking setup in development and production |

### User-defined bridge networks

The **default `bridge` network** works, but containers can only reach each other by **IP address**. A **user-defined bridge network** is better:

| | Default bridge | User-defined bridge |
|---|---|---|
| DNS by container name | ❌ (IP only) | ✅ `http://user-service:8081` |
| Isolation | All default containers share it | Only containers you attach |
| Connect/disconnect while running | ❌ | ✅ |
| Recommended | For quick tests only | ✅ For real applications |

```powershell
# 1. Create the network
docker network create backend

# 2. Run containers on it
docker run -d --name user-service --network backend lsb23/user-service:0.0.1
docker run -d --name spring-microservice --network backend -p 8080:8080 `
  -e USER_SERVICE_URL=http://user-service:8081 lsb23/spring-microservice:0.0.1

# 3. spring-microservice reaches user-service by NAME
docker exec spring-microservice curl http://user-service:8081/users

# Manage
docker network inspect backend
docker network connect backend some-container
docker network disconnect backend some-container
docker network rm backend
```

```
┌──────────────────── network: backend ────────────────────┐
│                                                          │
│  ┌─────────────────────┐   http://user-service:8081      │
│  │ spring-microservice │ ─────────────────────────────►  │
│  │      :8080          │                 ┌──────────────┐│
│  └─────────▲───────────┘                 │ user-service ││
│            │                             │    :8081     ││
└────────────┼─────────────────────────────┴──────────────┴┘
             │ -p 8080:8080
        localhost:8080 (host / browser)
```

Docker Compose creates a user-defined bridge network automatically (this project: `springmicroservice_backend`).

### Host network

With `--network host`, the container **shares the host's network stack**: no separate IP, no network isolation, no port mapping.

```bash
docker run -d --network host lsb23/user-service:0.0.1
# App listening on 8081 is directly available at host:8081 (no -p needed)
```

| | Bridge | Host |
|---|---|---|
| Container IP | Own private IP | Same as host |
| Port mapping (`-p`) | Required to expose | Not used (ignored) |
| Isolation | ✅ | ❌ |
| Performance | Small NAT overhead | Slightly faster (no NAT) |
| Port conflicts | No (each container has own ports) | Yes (two containers can't use the same port) |

- **Use for:** performance-sensitive apps, apps that need many ports, network tools
- Mostly a **Linux** feature. On Docker Desktop (Windows/macOS) host networking is limited and must be enabled in settings; it refers to the Docker VM, not always your PC.

---

## Docker Hub

**Docker Hub** (hub.docker.com) is Docker's public **registry**: a place to store and share images.
- **Official images**: `mysql`, `redis`, `nginx`, `eclipse-temurin`, `postgres`…
- **Verified publisher** images
- **Your own** public or private repositories: `<username>/<repository>`

### Publishing images to Docker Hub

```powershell
# 1. Create an account at https://hub.docker.com (username: lsb23)

# 2. Log in
docker login
#    (use an access token instead of your password:
#     Hub → Account settings → Personal access tokens)

# 3. Build the image with your username as prefix
docker build -t lsb23/user-service:0.0.1 "./user service"

#    or tag an existing image
docker tag user-service:latest lsb23/user-service:0.0.1

# 4. Optional: also tag as latest
docker tag lsb23/user-service:0.0.1 lsb23/user-service:latest

# 5. Push
docker push lsb23/user-service:0.0.1
docker push lsb23/user-service:latest

# 6. Check: https://hub.docker.com/r/lsb23/user-service
```

With Docker Compose (images already named `lsb23/...` in `docker-compose.yml`):
```powershell
docker compose build
docker compose push
```

Tagging tips:
- Use **version tags** (`0.0.1`, `1.2.0`) for deployments; `latest` is only a moving label
- Optionally tag with the Git commit: `lsb23/user-service:0.0.1-a1b2c3d`

### Pulling images from Docker Hub

```powershell
docker pull mysql:8.0                       # official image
docker pull lsb23/user-service:0.0.1        # your image
docker pull lsb23/user-service              # same as :latest

docker search mysql                         # search Docker Hub

# docker run pulls automatically if the image isn't local
docker run -d -p 8081:8081 lsb23/user-service:0.0.1
```

On another machine (e.g., a server), deploy without the source code:
```powershell
docker pull lsb23/user-service:0.0.1
docker run -d --name user-service -p 8081:8081 lsb23/user-service:0.0.1
```
or copy only `docker-compose.yml` there and run `docker compose pull && docker compose up -d`.

Private repositories need `docker login` before pulling.

---

## Best Practices

### Images and Dockerfiles

| Practice | Why / how |
|---|---|
| **Use official, minimal base images** | `eclipse-temurin:17-jre` (or `-alpine`) instead of a full JDK/OS: smaller, fewer vulnerabilities |
| **Use multi-stage builds** | Build with JDK, run with JRE; final image has no build tools or source code |
| **Pin versions** | `eclipse-temurin:17-jre`, `mysql:8.0`, never just `latest` for production |
| **Order layers for caching** | Copy build files and download dependencies **before** copying `src`, so code changes don't re-download dependencies |
| **Use `.dockerignore`** | Exclude `build/`, `.gradle/`, `.git/`, `.idea/`, secrets: faster builds, smaller context |
| **Combine and clean `RUN` steps** | `RUN apt-get update && apt-get install -y curl && rm -rf /var/lib/apt/lists/*` |
| **One process per container** | One service per container; scale and restart them independently |
| **Use exec form** | `ENTRYPOINT ["java", "-jar", "app.jar"]` so the app gets SIGTERM and shuts down gracefully |
| **Prefer `COPY` over `ADD`** | More predictable |
| **Add `HEALTHCHECK`** | Docker/Compose know if the app is really healthy (e.g., Spring Actuator `/actuator/health`) |
| **Use Spring Boot layered jars** (advanced) | Split dependencies and app classes into separate layers for faster rebuilds |

### Security

| Practice | Why / how |
|---|---|
| **Don't run as root** | `RUN useradd -r spring` + `USER spring` |
| **Never bake secrets into images** | No passwords/API keys in Dockerfile or image; use env vars, Docker secrets, or a vault |
| **Scan images** | `docker scout cves lsb23/user-service:0.0.1` |
| **Keep images updated** | Rebuild regularly to get base-image security patches |
| **Publish only needed ports** | Internal services (DB) don't need `-p` |
| **Use access tokens** for `docker login` | Not your account password |

### Running containers

| Practice | Why / how |
|---|---|
| **Use volumes for persistent data** | Containers are disposable; data isn't |
| **Use user-defined networks** | DNS by name and isolation |
| **Set resource limits** | `-m 512m --cpus 1` (or `deploy.resources` in Compose) so one container can't starve others |
| **Set a restart policy** | `unless-stopped` / `on-failure` |
| **Configure via environment** | Same image for dev/test/prod; config via env vars or profiles |
| **Log to stdout/stderr** | Docker collects logs (`docker logs`); don't write logs only inside the container |
| **Use Docker Compose** for multi-container apps | Version-controlled, reproducible setup |
| **Clean up regularly** | `docker system prune` |
| **Use version tags, not `latest`, in deployments** | Reproducible and easy to roll back |

### Example: production-ready Spring Boot Dockerfile

```dockerfile
# ---- Build stage ----
FROM eclipse-temurin:17-jdk AS build
WORKDIR /app
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew
RUN ./gradlew dependencies --no-daemon > /dev/null 2>&1 || true
COPY src src
RUN ./gradlew bootJar --no-daemon

# ---- Runtime stage ----
FROM eclipse-temurin:17-jre
WORKDIR /app

# non-root user
RUN groupadd --system spring && useradd --system --gid spring spring
USER spring

COPY --from=build --chown=spring:spring /app/build/libs/*.jar app.jar

EXPOSE 8081
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75"
HEALTHCHECK --interval=30s --timeout=5s --retries=3 \
  CMD curl -f http://localhost:8081/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
```
(The `HEALTHCHECK` needs `spring-boot-starter-actuator` and `curl` in the image.)

---

## This Project

| Concept | Where it is used |
|---|---|
| Dockerfile (multi-stage) | `Dockerfile`, `user service/Dockerfile` |
| `.dockerignore` | Root and `user service/` |
| Images | `lsb23/spring-microservice:0.0.1`, `lsb23/user-service:0.0.1` |
| User-defined bridge network | `backend` in `docker-compose.yml` |
| Name-based communication | `USER_SERVICE_URL=http://user-service:8081` |
| Restart policy | `restart: on-failure` |
| Volumes | Not yet (needed when MySQL is added) |
| Docker Hub | Ready to push: `docker login` → `docker compose push` |

See also: [Docker-Compose.md](Docker-Compose.md)
