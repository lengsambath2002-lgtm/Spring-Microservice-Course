# Service Discovery

## Table of Contents
> 📚 **Topic 9 of 18** in [Topics (learning path)](../README.md#topics-learning-path) · ← Previous: [FeignClient](FeignClient.md) · Next: [API Gateway](API-Gateway.md) →

1. [What is Service Discovery?](#1-what-is-service-discovery)
2. [Understanding Popular Service Discovery Tools](#2-understanding-popular-service-discovery-tools)
3. [Benefits of Using a Service Registry](#3-benefits-of-using-a-service-registry)
4. [Understanding Spring Cloud Service Registration and Discovery](#4-understanding-spring-cloud-service-registration-and-discovery)
   - [Creating a Eureka Service Registry in Spring Boot](#creating-a-eureka-service-registry-in-spring-boot)
   - [Registering a Spring Boot App with Eureka](#registering-a-spring-boot-app-with-eureka)
   - [Discovering services in code (DiscoveryClient)](#discovering-services-in-code-discoveryclient)
   - [Understanding Load Balancing with OpenFeign](#understanding-load-balancing-with-openfeign)
5. [Running Everything with Docker Compose](#5-running-everything-with-docker-compose)
6. [Service Discovery in This Project](#6-service-discovery-in-this-project)

---

## 1. What is Service Discovery?

### The problem
In a microservice system, services call each other over the network, so a caller needs the **host and port** of the service it calls.

Hard-coding addresses breaks in a dynamic environment:
```java
RestClient.create("http://192.168.1.10:8081");   // ❌ what if the IP changes?
```
- Containers get **new IP addresses** every time they restart
- Services are **scaled up and down** (1 → 5 → 2 instances)
- Instances **crash** and are replaced
- Ports may be **assigned dynamically**
- Different environments (dev, test, prod) have different addresses

```
order-service needs user-service... but which address?

   user-service #1  10.0.0.5:8081   ✅ running
   user-service #2  10.0.0.9:8081   ❌ crashed
   user-service #3  10.0.0.12:8081  🆕 just started
```

### The solution
**Service discovery** is the mechanism that lets services **find each other automatically by name**, without hard-coded addresses.

It is built around a **service registry**: a database (a "phone book") of all **available service instances** and their locations.

```
                    ┌────────────────────────────────────┐
                    │        SERVICE REGISTRY            │
                    │  user-service  → 10.0.0.5:8081     │
                    │                  10.0.0.12:8081    │
                    │  order-service → 10.0.0.7:8082     │
                    └─────▲───────────────────┬──────────┘
       1. register        │                   │ 3. lookup "user-service"
       2. heartbeat       │                   │    → [10.0.0.5, 10.0.0.12]
                          │                   ▼
              ┌───────────┴────┐        ┌───────────────┐
              │  user-service  │◄───────│ order-service │
              │  (instances)   │ 4. call└───────────────┘
              └────────────────┘
```

### How it works: the lifecycle
| Step | What happens |
|---|---|
| **1. Register** | When an instance starts, it registers its **name, host, port, health URL, metadata** in the registry |
| **2. Heartbeat (renew)** | The instance sends a heartbeat regularly ("I'm still alive"), e.g., every 30 s |
| **3. Discover (lookup)** | A client asks the registry for the instances of `user-service` |
| **4. Call** | The client picks one instance (**load balancing**) and calls it |
| **5. Deregister / evict** | On shutdown the instance deregisters; if heartbeats stop, the registry **evicts** it after a timeout |

### Client-side vs. server-side discovery

**Client-side discovery**: the **client** queries the registry and chooses an instance itself.
```
┌────────────────────────┐  1. lookup   ┌──────────┐
│ order-service          │ ───────────► │ Registry │
│  + load balancer       │ ◄─────────── │ (Eureka) │
└──────────┬─────────────┘  instances   └──────────┘
           │ 2. call chosen instance directly
           ▼
     user-service #2
```
- ✅ No extra network hop; the client can use smart load-balancing rules
- ❌ Discovery logic in every client (Spring Cloud handles it for Java)
- Examples: **Eureka + Spring Cloud LoadBalancer**, Consul + client library

**Server-side discovery**: the client calls a **router/load balancer**, which queries the registry.
```
┌───────────────┐   call    ┌──────────────────┐  lookup  ┌──────────┐
│ order-service │ ────────► │ Load balancer /  │ ───────► │ Registry │
└───────────────┘           │ router           │          └──────────┘
                            └────────┬─────────┘
                                     ▼
                               user-service #2
```
- ✅ Clients stay simple and language-independent
- ❌ Extra hop; the router must be highly available
- Examples: **Kubernetes Service**, AWS ELB + ECS, NGINX + Consul

### Registration patterns
| Pattern | Who registers the instance | Example |
|---|---|---|
| **Self-registration** | The service itself, on startup | Eureka client in Spring Boot |
| **Third-party registration** | A separate registrar watches the platform | Kubernetes, Registrator for Docker, AWS ECS |

---

## 2. Understanding Popular Service Discovery Tools

| Tool | Made by | Type | Consistency (CAP) | Health checks | Spring Cloud support | Notes |
|---|---|---|---|---|---|---|
| **Netflix Eureka** | Netflix (OSS) | Registry (REST), client-side discovery | **AP** (available, eventually consistent) | Client heartbeats | ✅ `spring-cloud-starter-netflix-eureka-*` | Simple, Java-friendly, very common with Spring Boot |
| **HashiCorp Consul** | HashiCorp | Registry + key/value store + DNS + service mesh | **CP** (Raft) | Active checks (HTTP, TCP, script) | ✅ `spring-cloud-starter-consul-discovery` | Multi-language, also a config store |
| **Apache ZooKeeper** | Apache | Coordination service | **CP** | Session-based (ephemeral nodes) | ✅ `spring-cloud-starter-zookeeper-discovery` | Older, used by Kafka (older versions), Hadoop |
| **etcd** | CNCF | Distributed key/value store | **CP** (Raft) | Leases/TTL | Indirect | Backbone of Kubernetes |
| **Kubernetes Services + DNS** | CNCF | Built into the platform; server-side discovery | Platform-managed | Liveness/readiness probes | ✅ `spring-cloud-kubernetes` (optional) | On Kubernetes you often **don't need** Eureka: call `http://user-service` |
| **Alibaba Nacos** | Alibaba | Registry + config server | AP or CP (switchable) | Heartbeat / active | ✅ Spring Cloud Alibaba | Popular in Asia |
| **AWS Cloud Map** | Amazon | Managed registry (API + DNS) | Managed | Route 53 health checks | Via AWS SDK | For AWS ECS/EKS |
| **Docker Compose DNS** | Docker | Name resolution on a network | – | – | – | Resolves `user-service` to a container; **not** a real registry (no health, no instance list) |

**CAP theorem in one line:** during a network partition, a distributed registry must choose **Consistency** (everyone sees the same data, may reject requests) or **Availability** (always answers, data may be slightly stale). For service discovery, slightly stale data is usually acceptable, which is why **Eureka chooses AP**.

**Which to choose?**
| Situation | Good choice |
|---|---|
| Learning Spring Cloud / Spring Boot microservices on Docker or VMs | **Eureka** |
| Polyglot system, need health checks + config KV + DNS | **Consul** |
| Running on Kubernetes | **Kubernetes Services** (built in) |
| AWS-native | AWS Cloud Map / ECS service discovery |

---

## 3. Benefits of Using a Service Registry

| Benefit | Explanation |
|---|---|
| **No hard-coded addresses** | Services call each other **by name** (`user-service`), not by IP/port |
| **Dynamic scaling** | New instances register automatically and receive traffic right away; removed instances disappear |
| **Automatic failover / self-healing** | Dead instances are evicted (missed heartbeats or failed health checks); traffic goes only to healthy ones |
| **Client-side load balancing** | The registry returns **all** instances; the client spreads requests across them |
| **Location transparency** | Services can move between hosts, containers or data centers without config changes |
| **Environment independence** | Same code and config in dev, test and prod; only the registry URL changes |
| **Visibility** | A dashboard shows what's running, how many instances, and their status |
| **Foundation for other components** | API Gateway (`lb://`), Feign, circuit breakers and config server all use the registry |
| **Metadata** | Instances can publish version, zone, or other info for smarter routing (e.g., canary, zone affinity) |

Trade-offs: the registry is **one more critical component** (run multiple instances for high availability), and data may be **briefly stale** (an instance may be called a few seconds after it died; use retries and circuit breakers).

---

## 4. Understanding Spring Cloud Service Registration and Discovery

Spring Cloud provides a **common abstraction** (`DiscoveryClient`, `ServiceInstance`, `@LoadBalanced`, Spring Cloud LoadBalancer) with implementations for Eureka, Consul, ZooKeeper and Kubernetes. Your code stays the same if you switch tools.

Architecture used below:
```
                     ┌──────────────────────────────┐
                     │  discovery-server (Eureka)   │  :8761  dashboard + registry
                     └───▲──────────▲───────────▲───┘
            register +   │          │           │  fetch registry
            heartbeat    │          │           │
     ┌───────────────────┴┐  ┌──────┴─────────┐ ┌┴────────────────────┐
     │ user-service #1    │  │ user-service #2│ │ api-gateway /       │
     │ :8081              │  │ :8081          │ │ order-service       │
     └────────────────────┘  └────────────────┘ │ (Feign → "user-     │
                                                │  service")          │
                                                └─────────────────────┘
```

**Spring Cloud version:** add the Spring Cloud BOM, with a release train **compatible with your Spring Boot version** (check the compatibility table on spring.io/projects/spring-cloud):
```gradle
ext {
    set('springCloudVersion', "2026.0.0")   // 2026.0.x ↔ Spring Boot 4.2 (this project)
}
dependencyManagement {
    imports {
        mavenBom "org.springframework.cloud:spring-cloud-dependencies:${springCloudVersion}"
    }
}
```

### Creating a Eureka Service Registry in Spring Boot

**1. New Spring Boot project** `discovery-server` (start.spring.io → dependency **Eureka Server**).

`build.gradle`:
```gradle
plugins {
    id 'java'
    id 'org.springframework.boot' version '4.2.0'
    id 'io.spring.dependency-management' version '1.1.7'
}

dependencies {
    implementation 'org.springframework.cloud:spring-cloud-starter-netflix-eureka-server'
    testImplementation 'org.springframework.boot:spring-boot-starter-test'
}

dependencyManagement {
    imports {
        mavenBom "org.springframework.cloud:spring-cloud-dependencies:${springCloudVersion}"
    }
}
```

**2. Enable the server** with `@EnableEurekaServer`:
```java
package com.lsb.discovery_server;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.netflix.eureka.server.EnableEurekaServer;

@SpringBootApplication
@EnableEurekaServer
public class DiscoveryServerApplication {
    public static void main(String[] args) {
        SpringApplication.run(DiscoveryServerApplication.class, args);
    }
}
```

**3. Configure** `application.yml`:
```yaml
server:
  port: 8761                       # Eureka's conventional port

spring:
  application:
    name: discovery-server

eureka:
  instance:
    hostname: localhost
  client:
    register-with-eureka: false    # the server shouldn't register itself
    fetch-registry: false          # and doesn't need to fetch the registry
  server:
    enable-self-preservation: true # default; can be false in local dev
```

| Property | Meaning |
|---|---|
| `register-with-eureka: false` | A standalone server doesn't register itself as a client |
| `fetch-registry: false` | It doesn't need a local copy of the registry |
| `enable-self-preservation` | If many heartbeats are lost at once (likely a network problem), Eureka **stops evicting** instances to avoid wiping the registry. In dev you'll see the red "EMERGENCY! EUREKA MAY BE INCORRECTLY CLAIMING INSTANCES ARE UP…" banner; that's this mode |
| `eviction-interval-timer-in-ms` | How often expired instances are removed (default 60 s) |

**4. Run and open the dashboard**: http://localhost:8761
```
┌──────────────────────────────────────────────────────────────┐
│ spring Eureka                                                 │
│ Instances currently registered with Eureka                    │
│ Application     AMIs   Availability Zones   Status            │
│ USER-SERVICE    n/a    (2)                  UP (2) - ...:8081 │
│ API-GATEWAY     n/a    (1)                  UP (1) - ...:8080 │
└──────────────────────────────────────────────────────────────┘
```
Registry REST API: `GET http://localhost:8761/eureka/apps` (XML or JSON with `Accept: application/json`).

**High availability (peer awareness):** in production, run 2–3 Eureka servers that replicate to each other:
```yaml
# eureka-1
eureka:
  client:
    service-url:
      defaultZone: http://eureka-2:8761/eureka/,http://eureka-3:8761/eureka/
```

**Security (optional):** protect the dashboard with Spring Security (basic auth) and use `http://user:pass@discovery-server:8761/eureka/` in clients.

### Registering a Spring Boot App with Eureka

**1. Add the Eureka client** to each service (e.g., `user-service`):
```gradle
dependencies {
    implementation 'org.springframework.boot:spring-boot-starter-web'
    implementation 'org.springframework.boot:spring-boot-starter-actuator'                  // health info
    implementation 'org.springframework.cloud:spring-cloud-starter-netflix-eureka-client'
}
dependencyManagement {
    imports {
        mavenBom "org.springframework.cloud:spring-cloud-dependencies:${springCloudVersion}"
    }
}
```

**2. Configure** `application.yml`:
```yaml
server:
  port: 8081

spring:
  application:
    name: user-service            # ← the SERVICE ID other services use

eureka:
  client:
    service-url:
      defaultZone: ${EUREKA_URL:http://localhost:8761/eureka/}
    register-with-eureka: true    # default
    fetch-registry: true          # default (needed if this service calls others)
    healthcheck:
      enabled: true               # report Actuator health (DOWN → not used) instead of just "alive"
  instance:
    prefer-ip-address: true       # register IP instead of hostname (useful in Docker)
    lease-renewal-interval-in-seconds: 30      # heartbeat every 30 s (default)
    lease-expiration-duration-in-seconds: 90   # evicted after 90 s without heartbeat (default)
    instance-id: ${spring.application.name}:${random.value}   # unique ID per instance
```

**3. No annotation is required**. Having `spring-cloud-starter-netflix-eureka-client` on the classpath enables registration automatically. (`@EnableDiscoveryClient` is optional/legacy.)

**4. Start it**: logs show:
```
DiscoveryClient_USER-SERVICE/...: registering service...
DiscoveryClient_USER-SERVICE/... - registration status: 204
```
and it appears on the Eureka dashboard as **USER-SERVICE: UP**.

| Property | Default | Meaning |
|---|---|---|
| `spring.application.name` | – | **Service ID** in the registry (shown uppercase in the dashboard) |
| `eureka.client.service-url.defaultZone` | `http://localhost:8761/eureka/` | Registry URL(s) |
| `eureka.instance.prefer-ip-address` | `false` | Register IP instead of hostname |
| `lease-renewal-interval-in-seconds` | 30 | Heartbeat interval |
| `lease-expiration-duration-in-seconds` | 90 | Time without heartbeat before eviction |
| `eureka.client.registry-fetch-interval-seconds` | 30 | How often clients refresh their local registry copy |
| `eureka.client.healthcheck.enabled` | `false` | Propagate Actuator health status |
| `eureka.instance.metadata-map.*` | – | Custom metadata (version, zone…) |

**Why changes aren't instant:** heartbeats (30 s), client registry cache (30 s) and the load balancer cache (default 35 s) mean a new or dead instance may take **up to about 1–2 minutes** to be noticed. For local demos you can lower these values; in production, combine with **retries and circuit breakers**.

### Discovering services in code (DiscoveryClient)

`DiscoveryClient` (Spring Cloud abstraction) lets you query the registry directly:
```java
@RestController
public class DiscoveryController {

    private final DiscoveryClient discoveryClient;

    public DiscoveryController(DiscoveryClient discoveryClient) {
        this.discoveryClient = discoveryClient;
    }

    @GetMapping("/services")
    public List<String> services() {
        return discoveryClient.getServices();                     // ["user-service", "api-gateway"]
    }

    @GetMapping("/services/{id}")
    public List<String> instances(@PathVariable String id) {
        return discoveryClient.getInstances(id).stream()          // List<ServiceInstance>
                .map(i -> i.getHost() + ":" + i.getPort())
                .toList();                                        // ["172.18.0.5:8081", "172.18.0.6:8081"]
    }
}
```
You rarely do this manually; **load-balanced clients** (`@LoadBalanced RestClient`, **Feign**, **Gateway `lb://`**) do it for you.

`@LoadBalanced RestClient` (without Feign):
```java
@Configuration
class RestClientConfig {
    @Bean
    @LoadBalanced                         // resolve service names via the registry
    RestClient.Builder loadBalancedRestClientBuilder() {
        return RestClient.builder();
    }
}

@Service
class UserLookup {
    private final RestClient client;
    UserLookup(RestClient.Builder builder) {
        this.client = builder.baseUrl("http://user-service").build();   // service name, no port!
    }
    List<UserDto> users() {
        return client.get().uri("/users").retrieve().body(new ParameterizedTypeReference<>() {});
    }
}
```

### Understanding Load Balancing with OpenFeign

When a `@FeignClient` has a **`name` but no `url`**, Feign:
1. Treats `name` as the **service ID**
2. Asks **Spring Cloud LoadBalancer** for an instance
3. The load balancer gets the instance list from **Eureka** (`DiscoveryClient`)
4. Picks one instance (**round robin** by default)
5. Sends the HTTP request to that instance

```
order-service
┌──────────────────────────────────────────────────────────────┐
│ userClient.getUser(1)                                        │
│      │                                                       │
│      ▼                                                       │
│ Feign proxy: @FeignClient(name = "user-service")             │
│      │                                                       │
│      ▼                                                       │
│ Spring Cloud LoadBalancer ──► DiscoveryClient (Eureka cache) │
│      │   instances: [#1 :8081, #2 :8081, #3 :8081]           │
│      │   round robin → #2                                    │
└──────┼───────────────────────────────────────────────────────┘
       ▼
 GET http://172.18.0.6:8081/users/1   (user-service #2)

Next calls → #3, #1, #2, #3, ...
```

**Dependencies** (in the calling service):
```gradle
implementation 'org.springframework.cloud:spring-cloud-starter-openfeign'
implementation 'org.springframework.cloud:spring-cloud-starter-netflix-eureka-client'
// spring-cloud-starter-loadbalancer comes with the Eureka client starter
```

**Enable Feign:**
```java
@SpringBootApplication
@EnableFeignClients
public class OrderServiceApplication { ... }
```

**Feign client with no URL**, so it's load-balanced through Eureka:
```java
@FeignClient(name = "user-service", path = "/users")   // ← service ID, no url
public interface UserClient {

    @GetMapping("/{id}")
    UserDto getUser(@PathVariable("id") Long id);

    @GetMapping("/instance")
    String whichInstance();                             // demo endpoint
}
```
| `@FeignClient` | Behavior |
|---|---|
| `name = "user-service"` (no `url`) | ✅ Discovery + **load balancing** |
| `name = "user-service", url = "http://user-service:8081"` | ❌ Fixed URL: no discovery, no load balancing |

**Demo: see load balancing working**

In `user-service`, add an endpoint that reveals which instance answered:
```java
@RestController
public class InstanceController {

    @Value("${eureka.instance.instance-id:unknown}")
    private String instanceId;

    @GetMapping("/users/instance")
    public String instance() throws UnknownHostException {
        return "Handled by " + InetAddress.getLocalHost().getHostName() + " (" + instanceId + ")";
    }
}
```
Call it through the Feign client several times:
```java
@GetMapping("/test-lb")
public List<String> testLoadBalancing() {
    return IntStream.range(0, 6).mapToObj(i -> userClient.whichInstance()).toList();
}
```
```json
[
  "Handled by 3f2a1c (user-service:a1)",
  "Handled by 9b7e4d (user-service:b2)",
  "Handled by c81f05 (user-service:c3)",
  "Handled by 3f2a1c (user-service:a1)",
  "Handled by 9b7e4d (user-service:b2)",
  "Handled by c81f05 (user-service:c3)"
]
```
↑ round robin across 3 instances.

**Changing the algorithm** (e.g., random for `user-service`):
```java
public class UserServiceLbConfig {        // NOT annotated with @Configuration
    @Bean
    ReactorLoadBalancer<ServiceInstance> randomLoadBalancer(Environment env,
                                                            LoadBalancerClientFactory factory) {
        String name = env.getProperty(LoadBalancerClientFactory.PROPERTY_NAME);
        return new RandomLoadBalancer(factory.getLazyProvider(name, ServiceInstanceListSupplier.class), name);
    }
}

@Configuration
@LoadBalancerClient(name = "user-service", configuration = UserServiceLbConfig.class)
class LoadBalancerConfig {}
```

**Useful LoadBalancer settings:**
```properties
# Retry another instance when a call fails (needs spring-retry)
spring.cloud.loadbalancer.retry.enabled=true
spring.cloud.loadbalancer.retry.max-retries-on-next-service-instance=1

# Instance list cache (default TTL 35s); lower for local demos
spring.cloud.loadbalancer.cache.ttl=5s

# Only use instances whose health check passes
spring.cloud.loadbalancer.configurations=health-check
```

**Feign + load balancer + circuit breaker together:**
```
userClient.getUser(1)
   → LoadBalancer picks instance #2
   → #2 fails → retry on #3 (retry enabled)
   → all fail → circuit breaker opens → fallbackFactory returns default
```

**Load balancing options in Spring Cloud:**
| Caller | How to make it load-balanced |
|---|---|
| **OpenFeign** | `@FeignClient(name = "service-id")` (no `url`) |
| **RestClient** | `@LoadBalanced RestClient.Builder` + `http://service-id` |
| **WebClient** | `@LoadBalanced WebClient.Builder` + `http://service-id` |
| **RestTemplate** | `@LoadBalanced RestTemplate` + `http://service-id` |
| **Spring Cloud Gateway** | Route `uri: lb://service-id` |

---

## 5. Running Everything with Docker Compose

```yaml
services:
  discovery-server:
    build: ./discovery-server
    image: lsb23/discovery-server:0.0.1
    ports:
      - "8761:8761"                                   # dashboard
    networks: [backend]
    healthcheck:
      test: ["CMD-SHELL", "curl -fs http://localhost:8761/actuator/health || exit 1"]
      interval: 10s
      retries: 10

  user-service:
    build: "./user service"
    image: lsb23/user-service:0.0.1
    environment:
      EUREKA_URL: http://discovery-server:8761/eureka/
      EUREKA_INSTANCE_PREFER_IP_ADDRESS: "true"
    depends_on:
      discovery-server:
        condition: service_healthy
    networks: [backend]
    # no container_name / host port → can be scaled

  api-gateway:
    build: .
    image: lsb23/api-gateway:0.0.1
    ports:
      - "8080:8080"
    environment:
      EUREKA_URL: http://discovery-server:8761/eureka/
    depends_on:
      discovery-server:
        condition: service_healthy
    networks: [backend]

networks:
  backend:
    driver: bridge
```
(The healthcheck needs Actuator in `discovery-server` and `curl` in the image.)

```powershell
docker compose up -d --build --scale user-service=3
# http://localhost:8761          → USER-SERVICE: UP (3)
# http://localhost:8080/...      → requests spread across the 3 instances
```

> ⚠️ To scale a service, remove `container_name` and the fixed host port (`ports: "8081:8081"`). Several containers can't share a name or a host port.

Startup order: **discovery-server → services → gateway**. Clients keep retrying registration, so a late Eureka also works, just slower.

---

## 6. Service Discovery in This Project

Today, services find each other through **Docker Compose DNS** and a fixed URL:
```yaml
USER_SERVICE_URL: http://user-service:8081
```
That works for one instance, but there's no health tracking, no instance list and no load balancing.

| Step | Change |
|---|---|
| 1 | Create `discovery-server/` (Eureka Server, port 8761) with its own Dockerfile |
| 2 | `user service`: add Eureka client + Actuator; `spring.application.name=user-service` |
| 3 | Root app: Eureka client + OpenFeign `@FeignClient(name = "user-service")` (or Gateway `lb://user-service`) |
| 4 | `docker-compose.yml`: add `discovery-server`, set `EUREKA_URL`, remove `user-service` fixed port/name |
| 5 | `docker compose up -d --build --scale user-service=3` → watch round robin |

All Spring Cloud parts use the **Spring Cloud 2026.0.x** release train, which matches **Spring Boot 4.2**.

See also: [API-Gateway.md](API-Gateway.md) · [FeignClient.md](FeignClient.md) · [Microservices.md](Microservices.md) · [Docker-Compose.md](Docker-Compose.md)
