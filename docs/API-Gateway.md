# API Gateway

## Table of Contents
> 📚 **Topic 10 of 18** in [Topics (learning path)](../README.md#topics-learning-path) · ← Previous: [Service Discovery](Service-Discovery.md) · Next: [Spring Cloud Config Server](Spring-Cloud-Config.md) →

1. [Understanding API Gateway](#1-understanding-api-gateway)
   - [What is an API Gateway?](#what-is-an-api-gateway)
   - [Understanding how an API Gateway works](#understanding-how-an-api-gateway-works)
   - [Benefits of using an API Gateway](#benefits-of-using-an-api-gateway)
   - [Challenges of using an API Gateway](#challenges-of-using-an-api-gateway)
2. [Understanding Spring Cloud Gateway](#2-understanding-spring-cloud-gateway)
   - [Definition of Spring Cloud Gateway](#definition-of-spring-cloud-gateway)
   - [Understanding Routing Handlers](#understanding-routing-handlers)
   - [Understanding Auto-mapping of Gateway Routes](#understanding-auto-mapping-of-gateway-routes)
   - [Understanding Manual Configuration of Gateway Routes](#understanding-manual-configuration-of-gateway-routes)
   - [Understanding API Gateway Predicates](#understanding-api-gateway-predicates)
   - [Understanding Web Filters](#understanding-web-filters)
3. [Understanding Load Balancing](#3-understanding-load-balancing)
   - [What is Load Balancing?](#what-is-load-balancing)
   - [Spring Cloud API Gateway as a Load Balancer](#understanding-spring-cloud-api-gateway-as-a-load-balancer)
   - [Global and Custom Filters in Spring Cloud API Gateway](#understanding-global-and-custom-filters-in-spring-cloud-api-gateway)
4. [API Gateway in This Project](#4-api-gateway-in-this-project)

---

## 1. Understanding API Gateway

### What is an API Gateway?

An **API Gateway** is a server that acts as the **single entry point** for all clients into a microservice system. Clients send every request to the gateway, and the gateway **routes** each request to the right backend service.

It's like a **hotel reception**: guests don't walk into the kitchen or laundry room. They ask the reception, which forwards the request to the right department.

**Without a gateway**, clients must know every service:
```
                 ┌──► user-service    :8081
Web / Mobile ────┼──► order-service   :8082
                 └──► payment-service :8083
```
Problems: clients must know many hosts and ports, every service is exposed to the internet, and auth, CORS and rate limiting are repeated in each service.

**With a gateway**:
```
                        ┌───────────────────┐      ┌──► user-service    :8081
Web / Mobile ──────────►│   API Gateway     │──────┼──► order-service   :8082
  (one URL :8080)       │                   │      └──► payment-service :8083
                        └───────────────────┘
                         public              private network (not exposed)
```

It implements the **"API Gateway" pattern** and is often combined with **"Backend for Frontend" (BFF)**: separate gateways for web and mobile clients.

### Understanding how an API Gateway works

Request flow:
```
 Client                API Gateway                                    Service
   │  GET /api/users/1      │                                            │
   │───────────────────────►│ 1. Receive request                         │
   │                        │ 2. Match route (predicates: path, method…) │
   │                        │ 3. Pre-filters: auth (JWT), rate limit,    │
   │                        │    add headers, rewrite path, logging      │
   │                        │ 4. Resolve target (service discovery,      │
   │                        │    load balancer picks an instance)        │
   │                        │──── GET /users/1 ─────────────────────────►│
   │                        │◄─── 200 {"id":1,"name":"Alice"} ───────────│
   │                        │ 5. Post-filters: add response headers,     │
   │                        │    metrics, transform response             │
   │◄───────────────────────│ 6. Return response                         │
```

Core responsibilities:

| Responsibility | Description |
|---|---|
| **Routing** | Map incoming paths to services (`/api/users/**` → user-service) |
| **Load balancing** | Spread requests across multiple instances of a service |
| **Authentication & authorization** | Validate tokens (JWT/OAuth2) once at the edge |
| **Rate limiting / throttling** | Limit requests per user/IP to protect services |
| **Resilience** | Timeouts, retries, circuit breakers, fallbacks |
| **Request/response transformation** | Add/remove headers, rewrite paths, modify bodies |
| **Protocol translation** | e.g., HTTP ↔ gRPC, REST ↔ WebSocket |
| **Aggregation** | Call several services and combine results into one response |
| **Cross-cutting concerns** | CORS, logging, metrics, tracing (correlation IDs), caching, SSL termination |

### Benefits of using an API Gateway

| Benefit | Explanation |
|---|---|
| **Single entry point** | Clients only know one URL; internal structure can change freely |
| **Encapsulation / security** | Internal services aren't exposed; only the gateway is public |
| **Centralized cross-cutting concerns** | Auth, CORS, rate limiting, logging written **once**, not in every service |
| **Simpler clients** | Fewer round-trips (aggregation); no knowledge of service locations |
| **Load balancing and service discovery** | Gateway finds healthy instances and distributes traffic |
| **Resilience** | Circuit breakers and fallbacks prevent cascading failures |
| **Decoupling / versioning** | Route `/v1/...` and `/v2/...` to different versions; canary releases (e.g., 10% traffic to the new version) |
| **Monitoring** | One place to collect metrics and traces for all incoming traffic |
| **SSL termination** | HTTPS handled at the gateway; internal traffic can be simpler |

### Challenges of using an API Gateway

| Challenge | Explanation | Mitigation |
|---|---|---|
| **Single point of failure** | If the gateway is down, everything is down | Run several gateway instances behind a load balancer; health checks |
| **Performance bottleneck / extra latency** | Every request makes an extra network hop | Non-blocking gateway (Spring Cloud Gateway on Netty), scale horizontally, keep filters light |
| **Added complexity** | One more component to build, deploy, monitor and secure | Use a mature product; configuration over code |
| **Risk of a "god gateway"** | Business logic creeps into the gateway | Keep it to routing and cross-cutting concerns; business logic belongs in services |
| **Development bottleneck** | Teams must change the gateway for every new endpoint | Auto-mapping via service discovery; per-team route config |
| **Configuration management** | Many routes, filters and environments | Externalized config (Config Server), version control |
| **Consistency of security** | Services must not trust traffic blindly | Also secure service-to-service calls (zero trust); private network |

---

## 2. Understanding Spring Cloud Gateway

### Definition of Spring Cloud Gateway

**Spring Cloud Gateway** is Spring's API Gateway, built on Spring Boot. It provides a simple, effective way to **route requests to APIs** and apply **cross-cutting concerns** (security, monitoring, resilience) through **predicates and filters**.

- Replaces the older **Netflix Zuul 1** (blocking, now retired)
- Two flavors:

| Flavor | Built on | Starter | Notes |
|---|---|---|---|
| **Server WebFlux** (original) | Spring WebFlux, Project Reactor, **Netty** (non-blocking) | `spring-cloud-starter-gateway-server-webflux` | Most features and tutorials; high concurrency |
| **Server WebMVC** | Spring MVC, Servlet (blocking; works great with virtual threads) | `spring-cloud-starter-gateway-server-webmvc` | Same concepts with a functional/servlet API |

> Recent Spring Cloud versions renamed the starters (old: `spring-cloud-starter-gateway`, `spring-cloud-starter-gateway-mvc`) and moved properties under `spring.cloud.gateway.server.webflux.*` / `spring.cloud.gateway.server.webmvc.*` (old: `spring.cloud.gateway.*`). Examples below use the **WebFlux** flavor and new property names.

> ⚠️ The WebFlux gateway **must not** have `spring-boot-starter-web` (Spring MVC) on the classpath.

**Three core concepts:**

| Concept | Meaning | Example |
|---|---|---|
| **Route** | The basic building block: an **ID**, a **destination URI**, **predicates** and **filters** | `user-service` route → `lb://user-service` |
| **Predicate** | A **condition** on the request; if all predicates match, the route is used | `Path=/api/users/**`, `Method=GET` |
| **Filter** | **Modifies** the request before sending it and/or the response afterwards | `StripPrefix=1`, `AddRequestHeader=X-Source, gateway` |

```
Route = ID + URI + [Predicates] + [Filters]

  id:         user-service
  uri:        lb://user-service
  predicates: Path=/api/users/**          ← "when"
  filters:    StripPrefix=1               ← "what to change"
```

Setup:
```gradle
dependencies {
    implementation 'org.springframework.cloud:spring-cloud-starter-gateway-server-webflux'
    implementation 'org.springframework.boot:spring-boot-starter-actuator'      // /actuator/gateway endpoints
    // optional:
    // implementation 'org.springframework.cloud:spring-cloud-starter-netflix-eureka-client'
    // implementation 'org.springframework.cloud:spring-cloud-starter-circuitbreaker-reactor-resilience4j'
    // implementation 'org.springframework.boot:spring-boot-starter-data-redis-reactive'   // rate limiter
}

dependencyManagement {
    imports {
        mavenBom "org.springframework.cloud:spring-cloud-dependencies:${springCloudVersion}"   // compatible with your Boot version
    }
}
```

### Understanding Routing Handlers

How Spring Cloud Gateway (WebFlux) processes a request internally:

```
            Client request
                  │
                  ▼
   ┌───────────────────────────────┐
   │  Gateway Handler Mapping      │  RoutePredicateHandlerMapping
   │  (find matching route)        │  evaluates each route's predicates in order
   └──────────────┬────────────────┘
                  │ route found
                  ▼
   ┌───────────────────────────────┐
   │  Gateway Web Handler          │  FilteringWebHandler
   │  (build filter chain)         │  = global filters + route filters, sorted by order
   └──────────────┬────────────────┘
                  ▼
   ┌───────────────────────────────┐
   │  Filter 1  ── pre logic ──┐   │
   │  Filter 2  ── pre logic ──┤   │   "pre" filters run before the proxy call
   │  ...                      ▼   │
   │       Proxied request ───────────────► Downstream service
   │                           ┌───◄────────────── response
   │  Filter 2  ── post logic ─┤   │   "post" filters run after, in reverse order
   │  Filter 1  ── post logic ─┘   │
   └──────────────┬────────────────┘
                  ▼
            Client response
```

| Component | Role |
|---|---|
| **`RoutePredicateHandlerMapping`** | Gateway's `HandlerMapping`: matches the request against all routes' predicates; the first match wins (routes sorted by `order`) |
| **`FilteringWebHandler`** | Gateway's `WebHandler`: runs the combined, ordered filter chain for the matched route |
| **`RouteLocator`** | Provides the routes: from properties (`PropertiesRouteDefinitionLocator`), Java DSL (`RouteLocatorBuilder`), or service discovery (`DiscoveryClientRouteDefinitionLocator`) |
| **Routing filters** (global) | Do the actual proxying: `ReactiveLoadBalancerClientFilter` resolves `lb://`, `NettyRoutingFilter` sends the HTTP request, `NettyWriteResponseFilter` writes the response |

Inspect routes at runtime (with Actuator):
```properties
management.endpoints.web.exposure.include=gateway,health
management.endpoint.gateway.access=unrestricted
```
```
GET /actuator/gateway/routes          → all routes
GET /actuator/gateway/routes/{id}     → one route
GET /actuator/gateway/globalfilters   → global filters and their order
POST /actuator/gateway/refresh        → reload routes
```

### Understanding Auto-mapping of Gateway Routes

With **service discovery** (e.g., Eureka), the gateway can **create routes automatically** for every registered service. No manual route config is needed.

```yaml
spring:
  application:
    name: api-gateway
  cloud:
    gateway:
      server:
        webflux:
          discovery:
            locator:
              enabled: true                 # create a route per registered service
              lower-case-service-id: true   # USER-SERVICE → user-service in URLs
eureka:
  client:
    service-url:
      defaultZone: http://discovery-server:8761/eureka/
```

Result: each service in Eureka gets a route `/<service-id>/**`:
```
Eureka registry:  USER-SERVICE, ORDER-SERVICE

GET http://gateway:8080/user-service/users/1
        │              └────┬─────┘
        │           service ID → lb://USER-SERVICE
        └─► forwarded as GET /users/1 to a user-service instance (prefix removed)
```

| ✅ Pros | ❌ Cons |
|---|---|
| Zero config: new services are reachable immediately | URLs expose internal service names |
| Less maintenance | Every registered service is public (maybe unintentionally) |
| Good for development | Less control over paths, filters, security per route |

> Auto-mapping is convenient for learning and development. For production, prefer **manual routes** (or combine: auto-mapping off, explicit routes with `lb://`).

### Understanding Manual Configuration of Gateway Routes

Define each route explicitly: full control over paths, predicates and filters.

#### Option A: YAML / properties
```yaml
spring:
  cloud:
    gateway:
      server:
        webflux:
          routes:
            - id: user-service
              uri: http://user-service:8081          # fixed URL (Docker Compose name)
              predicates:
                - Path=/api/users/**
              filters:
                - StripPrefix=1                       # /api/users/1 → /users/1

            - id: order-service
              uri: lb://order-service                 # via service discovery + load balancer
              predicates:
                - Path=/api/orders/**
                - Method=GET,POST
              filters:
                - StripPrefix=1
                - AddRequestHeader=X-Gateway, spring-cloud-gateway

            - id: legacy-redirect
              uri: https://example.org
              predicates:
                - Path=/old/**
              filters:
                - RedirectTo=302, https://example.org/new
```
Shortcut form (`Name=args`) vs. fully expanded form:
```yaml
predicates:
  - Path=/api/users/**                  # shortcut
  - name: Path                          # expanded
    args:
      patterns: /api/users/**
```

`application.properties` equivalent:
```properties
spring.cloud.gateway.server.webflux.routes[0].id=user-service
spring.cloud.gateway.server.webflux.routes[0].uri=http://user-service:8081
spring.cloud.gateway.server.webflux.routes[0].predicates[0]=Path=/api/users/**
spring.cloud.gateway.server.webflux.routes[0].filters[0]=StripPrefix=1
```

#### Option B: Java DSL (`RouteLocatorBuilder`)
```java
@Configuration
public class GatewayRoutesConfig {

    @Bean
    public RouteLocator customRoutes(RouteLocatorBuilder builder) {
        return builder.routes()
                .route("user-service", r -> r
                        .path("/api/users/**")
                        .filters(f -> f
                                .stripPrefix(1)
                                .addRequestHeader("X-Gateway", "spring-cloud-gateway")
                                .addResponseHeader("X-Response-Time", String.valueOf(System.currentTimeMillis())))
                        .uri("lb://user-service"))
                .route("order-service", r -> r
                        .path("/api/orders/**")
                        .and().method(HttpMethod.GET, HttpMethod.POST)
                        .filters(f -> f
                                .stripPrefix(1)
                                .circuitBreaker(c -> c.setName("orderCB").setFallbackUri("forward:/fallback/orders"))
                                .retry(3))
                        .uri("lb://order-service"))
                .build();
    }
}
```

| | YAML/properties | Java DSL |
|---|---|---|
| Change without recompiling | ✅ (and with Config Server, at runtime) | ❌ |
| Readability for simple routes | ✅ | OK |
| Complex logic / custom predicates | Limited | ✅ Full Java power, type-safe |

#### URI schemes
| URI | Meaning |
|---|---|
| `http://host:port` / `https://…` | Fixed address |
| `lb://service-id` | Resolve via service discovery + **load balancer** |
| `forward:/path` | Forward to a local controller in the gateway (e.g., fallback) |
| `ws://` / `wss://` | WebSocket |

### Understanding API Gateway Predicates

A **predicate** decides **whether a route matches** a request. All predicates of a route must be true (logical **AND**). Spring Cloud Gateway includes many **route predicate factories**:

| Predicate | Matches when | Example |
|---|---|---|
| **`Path`** | URL path matches pattern(s) | `Path=/api/users/**,/api/profiles/{id}` |
| **`Method`** | HTTP method | `Method=GET,POST` |
| **`Header`** | Header exists / matches regex | `Header=X-Request-Id, \d+` |
| **`Query`** | Query parameter exists / matches regex | `Query=version, v2` |
| **`Host`** | Host header matches pattern | `Host=**.lsb.com,api.example.org` |
| **`Cookie`** | Cookie with name matches regex | `Cookie=session, .+` |
| **`After`** | Request after a date-time | `After=2026-12-01T00:00:00+07:00[Asia/Phnom_Penh]` |
| **`Before`** | Request before a date-time | `Before=2027-01-01T00:00:00+07:00[Asia/Phnom_Penh]` |
| **`Between`** | Between two date-times | `Between=2026-12-01T00:00+07:00[Asia/Phnom_Penh], 2026-12-31T23:59+07:00[Asia/Phnom_Penh]` |
| **`RemoteAddr`** | Client IP in CIDR range | `RemoteAddr=192.168.1.0/24` |
| **`XForwardedRemoteAddr`** | Client IP from `X-Forwarded-For` | `XForwardedRemoteAddr=10.0.0.0/8` |
| **`Weight`** | Percentage of traffic within a group | `Weight=group1, 80` |

Examples:
```yaml
routes:
  # Only GET requests to /api/users/** that carry an API version header
  - id: users-v2
    uri: lb://user-service-v2
    predicates:
      - Path=/api/users/**
      - Method=GET
      - Header=X-API-Version, 2

  # Canary release: 90% to v1, 10% to v2
  - id: orders-v1
    uri: lb://order-service-v1
    predicates:
      - Path=/api/orders/**
      - Weight=orders, 90
  - id: orders-v2
    uri: lb://order-service-v2
    predicates:
      - Path=/api/orders/**
      - Weight=orders, 10

  # Feature only available from a launch date
  - id: promo
    uri: lb://promo-service
    predicates:
      - Path=/api/promo/**
      - After=2026-12-12T00:00:00+07:00[Asia/Phnom_Penh]
```

Java DSL with OR / negation / custom logic:
```java
.route("admin", r -> r
        .path("/admin/**")
        .and().remoteAddr("10.0.0.0/8")
        .or().header("X-Admin-Key", "secret-.*")
        .uri("lb://admin-service"))
.route("mobile", r -> r
        .predicate(exchange -> {
            String ua = exchange.getRequest().getHeaders().getFirst("User-Agent");
            return ua != null && ua.contains("Mobile");
        })
        .uri("lb://mobile-bff"))
```

**Route order:** routes are checked in order; the **first match** wins. Put specific routes before general ones (or set `order:`).

### Understanding Web Filters

**Gateway filters** modify the **request** (before the downstream call: "pre") and/or the **response** (after: "post").

Two kinds:

| Kind | Scope | Configured |
|---|---|---|
| **`GatewayFilter`** | **One route** | `filters:` under a route, or `default-filters:` for all routes |
| **`GlobalFilter`** | **All routes** automatically | A Spring bean (see [section 3](#understanding-global-and-custom-filters-in-spring-cloud-api-gateway)) |

#### Built-in GatewayFilter factories

**Request/response headers and parameters**
| Filter | Effect | Example |
|---|---|---|
| `AddRequestHeader` | Add header to the downstream request | `AddRequestHeader=X-Source, gateway` |
| `AddRequestParameter` | Add query param | `AddRequestParameter=lang, en` |
| `AddResponseHeader` | Add header to the response | `AddResponseHeader=X-Powered-By, LSB` |
| `RemoveRequestHeader` | Remove header | `RemoveRequestHeader=Cookie` |
| `RemoveResponseHeader` | Remove header from response | `RemoveResponseHeader=X-Internal` |
| `SetRequestHeader` / `SetResponseHeader` | Replace header value | `SetResponseHeader=Cache-Control, no-store` |
| `DedupeResponseHeader` | Remove duplicate headers (e.g., CORS) | `DedupeResponseHeader=Access-Control-Allow-Origin` |
| `PreserveHostHeader` | Keep original `Host` | `PreserveHostHeader` |

**Path manipulation**
| Filter | Effect | Example (`/api/users/1` →) |
|---|---|---|
| `StripPrefix` | Remove N path segments | `StripPrefix=1` → `/users/1` |
| `PrefixPath` | Add a prefix | `PrefixPath=/v1` → `/v1/api/users/1` |
| `RewritePath` | Regex rewrite | `RewritePath=/api/(?<seg>.*), /$\{seg}` → `/users/1` |
| `SetPath` | Template path | `SetPath=/users/{id}` (with `Path=/api/users/{id}`) |

**Responses**
| Filter | Effect | Example |
|---|---|---|
| `SetStatus` | Change status code | `SetStatus=401` |
| `RedirectTo` | Redirect | `RedirectTo=302, https://new.example.org` |
| `RequestSize` | Reject large bodies (413) | `RequestSize=5MB` |

**Resilience and traffic control**
| Filter | Effect |
|---|---|
| `Retry` | Retry failed requests (`retries`, `statuses`, `methods`, `backoff`) |
| `CircuitBreaker` | Resilience4j circuit breaker with `fallbackUri` |
| `RequestRateLimiter` | Rate limiting (Redis token bucket) per key (user, IP) |

```yaml
spring:
  cloud:
    gateway:
      server:
        webflux:
          default-filters:                          # applied to EVERY route
            - AddResponseHeader=X-Gateway, api-gateway
            - DedupeResponseHeader=Access-Control-Allow-Origin
          routes:
            - id: user-service
              uri: lb://user-service
              predicates:
                - Path=/api/users/**
              filters:
                - StripPrefix=1
                - name: Retry
                  args:
                    retries: 3
                    statuses: BAD_GATEWAY,SERVICE_UNAVAILABLE
                    methods: GET
                    backoff:
                      firstBackoff: 100ms
                      maxBackoff: 1s
                      factor: 2
                - name: CircuitBreaker
                  args:
                    name: userServiceCB
                    fallbackUri: forward:/fallback/users
                - name: RequestRateLimiter
                  args:
                    redis-rate-limiter.replenishRate: 10     # tokens per second
                    redis-rate-limiter.burstCapacity: 20     # max burst
                    key-resolver: "#{@ipKeyResolver}"
```
```java
@Bean
KeyResolver ipKeyResolver() {   // rate limit per client IP
    return exchange -> Mono.just(exchange.getRequest().getRemoteAddress().getAddress().getHostAddress());
}

@RestController
class FallbackController {
    @GetMapping("/fallback/users")
    Mono<Map<String, String>> usersFallback() {
        return Mono.just(Map.of("message", "User service is temporarily unavailable. Please try again later."));
    }
}
```

**CORS** for all routes:
```yaml
spring:
  cloud:
    gateway:
      server:
        webflux:
          globalcors:
            cors-configurations:
              '[/**]':
                allowed-origins: "http://localhost:3000"
                allowed-methods: GET,POST,PUT,DELETE
                allowed-headers: "*"
```

---

## 3. Understanding Load Balancing

### What is Load Balancing?

**Load balancing** distributes incoming requests **across multiple instances** of a service, so that no single instance is overloaded.

```
                           ┌──► user-service #1  (33%)
Requests ──► Load Balancer ┼──► user-service #2  (33%)
                           └──► user-service #3  (33%)
```

Why:
| Benefit | Explanation |
|---|---|
| **Scalability** | Add instances to handle more traffic (horizontal scaling) |
| **High availability** | If one instance dies, traffic goes to the others |
| **Performance** | Lower response times; no hot spots |
| **Zero-downtime deployments** | Update instances one by one (rolling update) |

**Server-side vs. client-side load balancing:**

| | Server-side | Client-side |
|---|---|---|
| Where | Separate component in front of services | Inside the caller (gateway or service) |
| Examples | NGINX, HAProxy, AWS ELB/ALB, Kubernetes Service | **Spring Cloud LoadBalancer**, (old) Netflix Ribbon |
| How instances are known | Configured in the LB | From a **service registry** (Eureka, Consul) |
| Extra hop | Yes | No |

```
Server-side:  client ──► [NGINX] ──► instance
Client-side:  client(+LB, asks Eureka) ──────► instance
```

**Common algorithms:**
| Algorithm | How |
|---|---|
| **Round robin** | 1 → 2 → 3 → 1 → 2 → 3 … (Spring Cloud LoadBalancer default) |
| **Random** | Pick a random instance |
| **Weighted** | More traffic to stronger instances |
| **Least connections** | Instance with fewest active connections |
| **Least response time** | Fastest instance |
| **IP hash / sticky sessions** | Same client → same instance |

### Understanding Spring Cloud API Gateway as a Load Balancer

When a route's URI uses **`lb://<service-id>`**, the gateway acts as a **client-side load balancer**:

```
GET /api/users/1
        │
        ▼
┌──────────────────────────────────────────────────────────────┐
│ API Gateway                                                   │
│  route user-service: uri = lb://user-service                  │
│        │                                                      │
│        ▼                                                      │
│  ReactiveLoadBalancerClientFilter (global filter)             │
│        │ 1. asks DiscoveryClient: instances of "user-service"?│
│        │    → [172.18.0.5:8081, 172.18.0.6:8081]               │
│        │ 2. Spring Cloud LoadBalancer picks one (round robin) │
│        │ 3. rewrites lb://user-service → http://172.18.0.6:8081│
└────────┼──────────────────────────────────────────────────────┘
         ▼
   user-service instance #2
```

Required pieces:
1. **Spring Cloud LoadBalancer**: included with the gateway starter
2. A **source of instances**: **Eureka** (most common), Consul, Kubernetes, or a static list

#### With Eureka
```gradle
implementation 'org.springframework.cloud:spring-cloud-starter-netflix-eureka-client'
```
```yaml
spring:
  cloud:
    gateway:
      server:
        webflux:
          routes:
            - id: user-service
              uri: lb://user-service
              predicates:
                - Path=/api/users/**
              filters:
                - StripPrefix=1
eureka:
  client:
    service-url:
      defaultZone: http://discovery-server:8761/eureka/
```
Each `user-service` instance registers with Eureka (`spring.application.name=user-service`); the gateway sees all of them.

#### Without Eureka: static instance list (good for learning)
```yaml
spring:
  cloud:
    discovery:
      client:
        simple:
          instances:
            user-service:
              - uri: http://user-service-1:8081
              - uri: http://user-service-2:8081
```

#### Choosing the algorithm
Default is **round robin**. Switch to random for a service:
```java
public class UserServiceLoadBalancerConfig {          // no @Configuration
    @Bean
    ReactorLoadBalancer<ServiceInstance> randomLoadBalancer(Environment env,
            LoadBalancerClientFactory factory) {
        String name = env.getProperty(LoadBalancerClientFactory.PROPERTY_NAME);
        return new RandomLoadBalancer(factory.getLazyProvider(name, ServiceInstanceListSupplier.class), name);
    }
}

@Configuration
@LoadBalancerClient(name = "user-service", configuration = UserServiceLoadBalancerConfig.class)
class LoadBalancerConfig {}
```
Other options: health-check-based instance lists, zone preference, sticky sessions (`spring.cloud.loadbalancer.configurations=health-check`, etc.), retries (`spring.cloud.loadbalancer.retry.enabled=true`).

#### Seeing it work
Scale a service with Docker Compose and watch requests spread:
```powershell
docker compose up -d --scale user-service=3     # (remove container_name and host port mapping first)
```
Make each instance return its hostname (e.g., `InetAddress.getLocalHost().getHostName()`), call the gateway several times, and the hostname rotates.

### Understanding Global and Custom Filters in Spring Cloud API Gateway

#### Global filters
A **`GlobalFilter`** runs for **every route**, without configuration. Use it for logging, auth, correlation IDs, metrics.

Built-in global filters (partial list, run by order):
| Global filter | Purpose |
|---|---|
| `RemoveCachedBodyFilter` | Cleanup of cached request bodies |
| `RouteToRequestUrlFilter` | Builds the target URL from the route URI |
| `ReactiveLoadBalancerClientFilter` | Resolves `lb://` URIs to an instance |
| `NettyRoutingFilter` | Sends the proxied HTTP request |
| `NettyWriteResponseFilter` | Writes the downstream response to the client |
| `ForwardRoutingFilter` | Handles `forward:` URIs |
| `WebsocketRoutingFilter` | Handles `ws://` URIs |
| `GatewayMetricsFilter` | Metrics (with Actuator) |

**Custom global filter**: logging and correlation ID:
```java
@Component
public class LoggingGlobalFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(LoggingGlobalFilter.class);

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        // ── PRE: before the downstream call ──
        long start = System.currentTimeMillis();
        String correlationId = Optional
                .ofNullable(exchange.getRequest().getHeaders().getFirst("X-Correlation-Id"))
                .orElse(UUID.randomUUID().toString());

        ServerHttpRequest request = exchange.getRequest().mutate()
                .header("X-Correlation-Id", correlationId)        // pass to services
                .build();

        log.info("→ {} {} [{}]", request.getMethod(), request.getURI(), correlationId);

        return chain.filter(exchange.mutate().request(request).build())
                // ── POST: after the response comes back ──
                .then(Mono.fromRunnable(() -> {
                    exchange.getResponse().getHeaders().add("X-Correlation-Id", correlationId);
                    log.info("← {} in {} ms [{}]",
                            exchange.getResponse().getStatusCode(),
                            System.currentTimeMillis() - start, correlationId);
                }));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;   // lower value = earlier "pre", later "post"
    }
}
```

**Custom global filter**: simple authentication (reject requests without a token):
```java
@Component
public class AuthGlobalFilter implements GlobalFilter, Ordered {

    private static final List<String> OPEN_PATHS = List.of("/api/auth/login", "/actuator/health");

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getPath().value();
        if (OPEN_PATHS.stream().anyMatch(path::startsWith)) {
            return chain.filter(exchange);
        }
        String auth = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (auth == null || !auth.startsWith("Bearer ")) {
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();          // stop: don't call service
        }
        // validate JWT here (or use Spring Security OAuth2 Resource Server instead)
        return chain.filter(exchange);
    }

    @Override
    public int getOrder() { return -1; }
}
```

#### Custom (route) filters: `GatewayFilterFactory`
A **custom gateway filter** is applied **only to routes that list it**, and can take **configuration arguments**.

Naming rule: class `XyzGatewayFilterFactory` → used as `Xyz` in YAML.

```java
@Component
public class RequestTimeGatewayFilterFactory
        extends AbstractGatewayFilterFactory<RequestTimeGatewayFilterFactory.Config> {

    private static final Logger log = LoggerFactory.getLogger(RequestTimeGatewayFilterFactory.class);

    public RequestTimeGatewayFilterFactory() {
        super(Config.class);
    }

    @Override
    public GatewayFilter apply(Config config) {
        return (exchange, chain) -> {
            long start = System.currentTimeMillis();                    // pre
            return chain.filter(exchange).then(Mono.fromRunnable(() -> {  // post
                long ms = System.currentTimeMillis() - start;
                if (config.isAddHeader()) {
                    exchange.getResponse().getHeaders().add(config.getHeaderName(), ms + "ms");
                }
                log.info("{} took {} ms", exchange.getRequest().getURI().getPath(), ms);
            }));
        };
    }

    @Override
    public List<String> shortcutFieldOrder() {        // enables: RequestTime=true, X-Time
        return List.of("addHeader", "headerName");
    }

    public static class Config {
        private boolean addHeader = true;
        private String headerName = "X-Response-Time";
        // getters and setters
        public boolean isAddHeader() { return addHeader; }
        public void setAddHeader(boolean addHeader) { this.addHeader = addHeader; }
        public String getHeaderName() { return headerName; }
        public void setHeaderName(String headerName) { this.headerName = headerName; }
    }
}
```
```yaml
routes:
  - id: user-service
    uri: lb://user-service
    predicates:
      - Path=/api/users/**
    filters:
      - StripPrefix=1
      - RequestTime=true, X-Response-Time        # shortcut form
      # or expanded:
      # - name: RequestTime
      #   args:
      #     addHeader: true
      #     headerName: X-Response-Time
```
Java DSL: `.filters(f -> f.filter(requestTimeFactory.apply(new RequestTimeGatewayFilterFactory.Config())))`

#### Global vs. custom filters
| | `GlobalFilter` | `GatewayFilter` (custom factory) |
|---|---|---|
| Applies to | **All** routes | Only routes that **list** it |
| Configuration per route | ❌ | ✅ Arguments (`Config` class) |
| Registration | `@Component implements GlobalFilter` | `@Component extends AbstractGatewayFilterFactory<Config>` |
| Typical use | Logging, correlation IDs, auth, metrics | Route-specific headers, timing, transformations |
| Ordering | `Ordered` / `@Order` | Position in the route's `filters` list (or `OrderedGatewayFilter`) |

#### Filter execution order
```
Request  ─► [Global HIGHEST_PRECEDENCE pre] ─► [route filter 1 pre] ─► [route filter 2 pre] ─► … ─► routing ─► service
Response ◄─ [Global HIGHEST_PRECEDENCE post] ◄─ [route filter 1 post] ◄─ [route filter 2 post] ◄─ … ◄────────────┘
```
Global filters and route filters are merged into **one chain** sorted by order: lowest order runs its "pre" logic **first** and its "post" logic **last**.

---

## 4. API Gateway in This Project

Current setup:
```
Browser ──► spring-microservice :8080 ──(RestClient in HomeController)──► user-service :8081
```
The root app already acts like a small gateway, but routes are hand-coded in Java.

Target setup with Spring Cloud Gateway:
```
Browser ──► api-gateway :8080 ── Path=/api/users/** , StripPrefix=1 ──► user-service :8081
                (no controllers, only route config)               (only on the Docker network)
```

`build.gradle` (root → api-gateway):
```gradle
dependencies {
    implementation 'org.springframework.cloud:spring-cloud-starter-gateway-server-webflux'
    implementation 'org.springframework.boot:spring-boot-starter-actuator'
    // remove spring-boot-starter-web (WebFlux gateway can't run with Spring MVC)
}
dependencyManagement {
    imports { mavenBom "org.springframework.cloud:spring-cloud-dependencies:${springCloudVersion}" }
}
```

`application.yml`:
```yaml
server:
  port: 8080
spring:
  application:
    name: api-gateway
  cloud:
    gateway:
      server:
        webflux:
          routes:
            - id: user-service
              uri: ${USER_SERVICE_URL:http://localhost:8081}
              predicates:
                - Path=/api/users/**
              filters:
                - StripPrefix=1
management:
  endpoints:
    web:
      exposure:
        include: health,gateway
```

`docker-compose.yml` changes:
```yaml
services:
  api-gateway:                      # renamed from spring-microservice
    build: .
    image: lsb23/api-gateway:0.0.1
    ports:
      - "8080:8080"
    environment:
      USER_SERVICE_URL: http://user-service:8081
    depends_on: [user-service]
    networks: [backend]

  user-service:
    build: "./user service"
    image: lsb23/user-service:0.0.1
    # no "ports:" → only reachable through the gateway
    networks: [backend]
```

Then:
```
GET http://localhost:8080/api/users      → user-service /users
GET http://localhost:8080/api/users/1    → user-service /users/1
GET http://localhost:8080/actuator/gateway/routes
```

Next steps: add a **Eureka discovery server** → switch the URI to `lb://user-service` → scale `user-service` to see **load balancing**.

See also: [Microservices.md](Microservices.md) · [FeignClient.md](FeignClient.md) · [Docker-Compose.md](Docker-Compose.md)
