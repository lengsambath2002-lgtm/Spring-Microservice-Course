# Circuit Breaker + Distributed Tracing

## Table of Contents
> 📚 **Topic 12 of 18** in [Topics (learning path)](../README.md#topics-learning-path) · ← Previous: [Spring Cloud Config Server](Spring-Cloud-Config.md) · Next: [Message Broker](Message-Broker.md) →

1. [Understanding Circuit Breakers](#1-understanding-circuit-breakers)
   - [What is a Circuit Breaker?](#what-is-a-circuit-breaker)
   - [Understanding Failures in Microservices](#understanding-failures-in-microservices)
   - [How does a Circuit Breaker operate?](#how-does-a-circuit-breaker-operate)
   - [Popular circuit breakers for Spring Boot](#popular-circuit-breakers-for-spring-boot)
2. [Understanding Resilience4j + Spring Boot](#2-understanding-resilience4j--spring-boot)
   - [Understanding how Resilience4j works](#understanding-how-resilience4j-works)
   - [Configuring and enabling Resilience4j](#configuring-and-enabling-resilience4j)
   - [Understanding @CircuitBreaker](#understanding-circuitbreaker)
   - [Other Resilience4j patterns: Retry, TimeLimiter, Bulkhead, RateLimiter](#other-resilience4j-patterns)
   - [Monitoring circuit breakers](#monitoring-circuit-breakers)
3. [Understanding Distributed Tracing](#3-understanding-distributed-tracing)
   - [What is Distributed Tracing?](#what-is-distributed-tracing)
   - [Benefits of Distributed Tracing](#benefits-of-distributed-tracing)
   - [Understanding Sleuth and Zipkin](#understanding-sleuth-and-zipkin)
   - [Deploying Zipkin with Docker Compose](#deploying-zipkin-with-docker-compose)
   - [Configuring Spring Boot with Zipkin](#configuring-spring-boot-with-zipkin)
   - [Viewing traces in Zipkin](#viewing-sleuth-traces-in-zipkin)
4. [Applying Both to This Project](#4-applying-both-to-this-project)

> **Versions (verified for Spring Boot 4.2):**
> - Circuit breaker: `io.github.resilience4j:resilience4j-spring-boot4:2.4.0` + `spring-boot-starter-aspectj` (renamed from `spring-boot-starter-aop`)
> - Tracing: **Spring Cloud Sleuth no longer exists** for Spring Boot 3+. It was replaced by **Micrometer Tracing**. Spring Boot 4 starter: `spring-boot-starter-zipkin`. Property: `management.tracing.export.zipkin.endpoint`

---

## 1. Understanding Circuit Breakers

### What is a Circuit Breaker?

A **circuit breaker** is a design pattern that **stops calling a failing service** for a while, instead of trying again and again, and **fails fast** (often with a **fallback** response).

The name comes from the **electrical circuit breaker** in your house: when there's a short circuit, it **trips** and cuts the power to protect the wiring. After the problem is fixed, you switch it back on.

```
Electrical:   too much current → breaker trips → no power → fix → reset
Software:     too many failures → circuit OPENS → calls blocked (fallback) → wait → test → CLOSE
```

```java
// without a circuit breaker: every request waits for the timeout when user-service is down
List<UserDto> users = userClient.getAllUsers();            // ⏳ 10 s timeout ... ❌

// with a circuit breaker: after a few failures, return immediately
@CircuitBreaker(name = "userService", fallbackMethod = "usersFallback")
public List<UserDto> getUsers() { return userClient.getAllUsers(); }

List<UserDto> usersFallback(Throwable t) { return List.of(); }   // ⚡ instant, safe default
```

Made popular by Michael Nygard's book *Release It!* (2007) and Martin Fowler's article *CircuitBreaker* (2014), then by **Netflix Hystrix**.

### Understanding Failures in Microservices

In a monolith, a method call either works or throws. In microservices, every call goes **over the network**, and many things can go wrong:

| Failure | Example |
|---|---|
| **Service down** | Container crashed, deployment in progress |
| **Slow response** | DB overloaded, garbage collection pause, heavy load |
| **Network problems** | Packet loss, DNS failure, connection refused |
| **Timeouts** | Downstream takes longer than the caller waits |
| **Resource exhaustion** | No free threads/connections in a pool |
| **Errors** | 500 Internal Server Error, 503 Service Unavailable |

#### Cascading failure
The biggest danger: **one slow service can bring down the whole system**.

```
 Users ──► api-gateway ──► order-service ──► user-service  (🐢 slow / ❌ down)

 1. user-service becomes slow (10 s per request)
 2. order-service threads wait 10 s each → its thread pool fills up
 3. order-service can't serve ANY request (even ones not needing user-service)
 4. api-gateway threads wait on order-service → gateway fills up
 5. 💥 entire system unavailable, caused by one service
```

#### Resilience patterns
| Pattern | Purpose |
|---|---|
| **Timeout** | Don't wait forever; give up after N seconds |
| **Retry** | Try again for short, temporary failures |
| **Circuit breaker** | Stop calling a failing service; fail fast |
| **Fallback** | Return a default/cached response instead of an error |
| **Bulkhead** | Isolate resources (separate thread pools) so one failure doesn't consume everything (like watertight compartments in a ship) |
| **Rate limiter** | Limit how many calls are made/accepted per time period |

A circuit breaker **prevents cascading failures**: callers stop waiting, threads are freed, and the failing service gets **time to recover** instead of being flooded with requests.

### How does a Circuit Breaker operate?

A circuit breaker is a **state machine** with three main states:

```
                    failure rate ≥ threshold
          ┌────────────────────────────────────────┐
          │                                        ▼
   ┌─────────────┐                          ┌─────────────┐
   │   CLOSED    │                          │    OPEN     │
   │ calls pass  │                          │ calls       │
   │ through;    │                          │ BLOCKED →   │
   │ failures    │                          │ fallback    │
   │ counted     │                          │ immediately │
   └─────────────┘                          └──────┬──────┘
          ▲                                        │ wait duration
          │ test calls succeed                     │ expires
          │                                        ▼
          │                                 ┌─────────────┐
          └─────────────────────────────────│  HALF_OPEN  │
                                            │ allow a few │
              test calls fail ──────────────│ test calls  │
              (back to OPEN)                └─────────────┘
```

| State | Behavior |
|---|---|
| **CLOSED** (normal) | All calls go to the service. Results are recorded in a **sliding window**. If the **failure rate** (or slow-call rate) exceeds the **threshold**, switch to OPEN |
| **OPEN** (tripped) | Calls are **not** sent; they fail immediately with `CallNotPermittedException` → **fallback**. After the **wait duration**, switch to HALF_OPEN |
| **HALF_OPEN** (testing) | A **limited number of test calls** are allowed. If they succeed (failure rate below threshold) → CLOSED. If they fail → OPEN again |
| DISABLED / FORCED_OPEN | Special states (always allow / always deny), set manually |

Example with threshold 50%, window of 10 calls:
```
Calls:  ✅ ✅ ❌ ✅ ❌ ❌ ✅ ❌ ❌ ❌      → 6/10 failed = 60% ≥ 50%  → OPEN
OPEN for 10 s: every call → fallback (no network call at all)
After 10 s → HALF_OPEN: allow 3 test calls
   ✅ ✅ ✅  → CLOSED (service recovered)
   ❌ ✅ ❌  → OPEN again for 10 s
```

What counts as a failure (configurable): exceptions (e.g., `IOException`, `TimeoutException`, `FeignException.ServiceUnavailable`) and **slow calls** (slower than a threshold). Business exceptions (e.g., `UserNotFoundException`) can be **ignored**: a 404 doesn't mean the service is broken.

### Popular circuit breakers for Spring Boot

| Library | Status | Notes |
|---|---|---|
| **Netflix Hystrix** | ❌ **Maintenance mode since 2018**, removed from Spring Cloud | The pioneer (`@HystrixCommand`, Hystrix dashboard). Don't use in new projects |
| **Resilience4j** | ✅ **Recommended**, actively maintained | Lightweight, functional, Java 8+ inspired by Hystrix. Modules: CircuitBreaker, Retry, RateLimiter, Bulkhead, TimeLimiter, Cache. Annotations + Micrometer metrics |
| **Spring Cloud Circuit Breaker** | ✅ Abstraction | A common API (`CircuitBreakerFactory`) with implementations: **Resilience4j** (main), Spring Retry. Used by OpenFeign fallbacks and Spring Cloud Gateway `CircuitBreaker` filter |
| **Spring Retry** | ✅ | Retry + simple circuit breaker (`@Retryable`, `@CircuitBreaker`); fewer features |
| **Spring Framework 7 core resilience** | ✅ New | Built-in `@Retryable` and `@ConcurrencyLimit` (enable with `@EnableResilientMethods`); retries/concurrency limits, **no circuit breaker** |
| **Sentinel** (Alibaba) | ✅ | Flow control + circuit breaking, with dashboard; popular with Spring Cloud Alibaba |
| Failsafe | ✅ | General-purpose Java resilience library |

---

## 2. Understanding Resilience4j + Spring Boot

### Understanding how Resilience4j works

Resilience4j **decorates** a function call with resilience behavior. Each module is a separate decorator, so you combine only what you need.

```
           your call: userClient.getAllUsers()
                      │
   ┌──────────────────▼────────────────────────────────────────────┐
   │ Retry ( CircuitBreaker ( RateLimiter ( TimeLimiter (          │
   │                Bulkhead ( your function ) ) ) ) )             │
   └───────────────────────────────────────────────────────────────┘
     default aspect order in Spring Boot: Retry is the outermost
```

| Module | Purpose | Annotation |
|---|---|---|
| **CircuitBreaker** | Stop calling a failing service | `@CircuitBreaker` |
| **Retry** | Retry failed calls with backoff | `@Retry` |
| **TimeLimiter** | Limit execution time (async) | `@TimeLimiter` |
| **Bulkhead** | Limit concurrent calls (semaphore or thread pool) | `@Bulkhead` |
| **RateLimiter** | Limit calls per time period | `@RateLimiter` |
| Cache | Cache results | – |

**Core API (without Spring):**
```java
CircuitBreakerConfig config = CircuitBreakerConfig.custom()
        .failureRateThreshold(50)
        .slidingWindowSize(10)
        .waitDurationInOpenState(Duration.ofSeconds(10))
        .build();

CircuitBreaker cb = CircuitBreaker.of("userService", config);

Supplier<List<UserDto>> decorated =
        CircuitBreaker.decorateSupplier(cb, () -> userClient.getAllUsers());

List<UserDto> users = Try.ofSupplier(decorated)
        .recover(t -> List.of())          // fallback
        .get();
```

**How the CircuitBreaker measures failures: sliding windows.**
| Type | Window | Example |
|---|---|---|
| `COUNT_BASED` | Last **N calls** | Last 10 calls |
| `TIME_BASED` | Calls in the last **N seconds** | Last 10 seconds |

Rates are calculated only after `minimumNumberOfCalls` (e.g., 5) have been recorded, so 1 failure out of 1 call doesn't open the circuit.

**In Spring Boot**, the annotations (`@CircuitBreaker`…) are processed by **Spring AOP**: Spring wraps your bean in a **proxy** that applies the decorators around the annotated method.

### Configuring and enabling Resilience4j

**1. Dependencies** (Spring Boot 4):
```gradle
dependencies {
    implementation 'org.springframework.boot:spring-boot-starter-web'
    implementation 'org.springframework.boot:spring-boot-starter-actuator'     // health + metrics endpoints
    implementation 'org.springframework.boot:spring-boot-starter-aspectj'      // AOP for the annotations
    implementation 'io.github.resilience4j:resilience4j-spring-boot4:2.4.0'
}
```
| Spring Boot | Resilience4j artifact | AOP starter |
|---|---|---|
| 2.x | `resilience4j-spring-boot2` | `spring-boot-starter-aop` |
| 3.x | `resilience4j-spring-boot3` | `spring-boot-starter-aop` |
| **4.x** | **`resilience4j-spring-boot4`** | **`spring-boot-starter-aspectj`** |

Alternative via Spring Cloud: `spring-cloud-starter-circuitbreaker-resilience4j` (Spring Cloud Circuit Breaker API; used by Feign/Gateway integration).

**2. Configure** in `application.yml` (no code needed):
```yaml
resilience4j:
  circuitbreaker:
    configs:
      default:                                          # shared defaults
        register-health-indicator: true                 # show in /actuator/health
        sliding-window-type: COUNT_BASED
        sliding-window-size: 10                         # look at the last 10 calls
        minimum-number-of-calls: 5                      # need ≥5 calls before calculating
        failure-rate-threshold: 50                      # open when ≥50% fail
        slow-call-duration-threshold: 2s                # a call slower than 2s is "slow"
        slow-call-rate-threshold: 80                    # open when ≥80% are slow
        wait-duration-in-open-state: 10s                # stay OPEN 10s
        permitted-number-of-calls-in-half-open-state: 3 # test calls in HALF_OPEN
        automatic-transition-from-open-to-half-open-enabled: true
        record-exceptions:                              # these count as failures
          - java.io.IOException
          - java.util.concurrent.TimeoutException
          - org.springframework.web.client.ResourceAccessException
          - org.springframework.web.client.HttpServerErrorException
        ignore-exceptions:                              # these don't count
          - com.lsb.spring_microservice.exception.UserNotFoundException
    instances:
      userService:                                      # name used in @CircuitBreaker(name = "userService")
        base-config: default
        wait-duration-in-open-state: 5s                 # override per instance

management:
  endpoints:
    web:
      exposure:
        include: health,circuitbreakers,circuitbreakerevents,metrics,retries
  endpoint:
    health:
      show-details: always
  health:
    circuitbreakers:
      enabled: true
```

| Property | Default | Meaning |
|---|---|---|
| `sliding-window-type` | `COUNT_BASED` | Count-based or time-based window |
| `sliding-window-size` | 100 | Calls (or seconds) in the window |
| `minimum-number-of-calls` | 100 | Calls needed before rates are calculated |
| `failure-rate-threshold` | 50 | % of failures that opens the circuit |
| `slow-call-duration-threshold` | 60s | Duration above which a call is "slow" |
| `slow-call-rate-threshold` | 100 | % of slow calls that opens the circuit |
| `wait-duration-in-open-state` | 60s | Time in OPEN before HALF_OPEN |
| `permitted-number-of-calls-in-half-open-state` | 10 | Test calls allowed in HALF_OPEN |
| `automatic-transition-from-open-to-half-open-enabled` | false | Move to HALF_OPEN automatically (no call needed) |
| `record-exceptions` / `ignore-exceptions` | all / none | What counts as failure |

### Understanding @CircuitBreaker

```java
@CircuitBreaker(name = "userService", fallbackMethod = "getUsersFallback")
```
| Attribute | Meaning |
|---|---|
| `name` | Instance name → matches `resilience4j.circuitbreaker.instances.<name>` |
| `fallbackMethod` | Method called when the call fails **or** the circuit is OPEN |

**Example**: protect the call from `spring-microservice` to `user-service`:
```java
@Service
public class UserGatewayService {

    private static final Logger log = LoggerFactory.getLogger(UserGatewayService.class);
    private final RestClient restClient;

    public UserGatewayService(RestClient.Builder builder,
                              @Value("${USER_SERVICE_URL:http://localhost:8081}") String url) {
        this.restClient = builder.baseUrl(url).build();
    }

    @CircuitBreaker(name = "userService", fallbackMethod = "getUsersFallback")
    public List<Map<String, Object>> getUsers() {
        return restClient.get().uri("/users")
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
    }

    // Fallback: same return type, same parameters + a Throwable at the end
    private List<Map<String, Object>> getUsersFallback(Throwable t) {
        log.warn("user-service unavailable ({}), returning fallback", t.toString());
        return List.of(Map.of("message", "User service is temporarily unavailable"));
    }
}
```
```java
@RestController
public class HomeController {
    private final UserGatewayService userGatewayService;
    public HomeController(UserGatewayService s) { this.userGatewayService = s; }

    @GetMapping("/users")
    public List<Map<String, Object>> users() { return userGatewayService.getUsers(); }
}
```

**Fallback method rules:**
- Same **return type** as the protected method
- Same **parameters**, plus **one extra exception parameter** at the end
- In the **same class**
- Can be overloaded by exception type: the most specific one is chosen
```java
private List<UserDto> fallback(CallNotPermittedException e) { /* circuit OPEN */ return cached(); }
private List<UserDto> fallback(Throwable t)                 { /* other failure */ return List.of(); }
```

**Fallback strategies:**
| Strategy | Example |
|---|---|
| Default / empty value | `List.of()`, `"Unknown"` |
| Cached data | Last successful response from a cache |
| Alternative service | Call a backup service |
| Friendly error | `503` with a message |
| Queue for later | Save the request and process it when the service is back |

**⚠️ AOP proxy pitfalls:**
- The annotated method must be called **from another bean**. **Self-invocation** (`this.getUsers()` inside the same class) bypasses the proxy, so no circuit breaker runs.
- The method must be `public` and the class a Spring bean (`@Service`, `@Component`).

**Seeing it work:**
```powershell
docker compose stop user-service
1..8 | ForEach-Object { Invoke-RestMethod http://localhost:8080/users }
# first calls: fail slowly → fallback
# after minimum-number-of-calls with ≥50% failures → OPEN → fallback instantly
Invoke-RestMethod http://localhost:8080/actuator/circuitbreakers
docker compose start user-service
# after wait-duration → HALF_OPEN → test calls succeed → CLOSED
```

**Programmatic use** (no annotation):
```java
@Service
class UserGatewayService {
    private final CircuitBreakerRegistry registry;
    ...
    List<UserDto> getUsers() {
        CircuitBreaker cb = registry.circuitBreaker("userService");
        return Try.ofSupplier(CircuitBreaker.decorateSupplier(cb, userClient::getAllUsers))
                  .recover(t -> List.of())
                  .get();
    }
}
```

### Other Resilience4j patterns

```yaml
resilience4j:
  retry:
    instances:
      userService:
        max-attempts: 3                  # 1 call + 2 retries
        wait-duration: 500ms
        enable-exponential-backoff: true # 500ms, 1s, 2s...
        exponential-backoff-multiplier: 2
        retry-exceptions:
          - java.io.IOException
          - org.springframework.web.client.ResourceAccessException
  timelimiter:
    instances:
      userService:
        timeout-duration: 2s
        cancel-running-future: true
  bulkhead:
    instances:
      userService:
        max-concurrent-calls: 10         # at most 10 parallel calls
        max-wait-duration: 0
  ratelimiter:
    instances:
      userService:
        limit-for-period: 5              # 5 calls...
        limit-refresh-period: 1s         # ...per second
        timeout-duration: 0
```
```java
@Retry(name = "userService")
@CircuitBreaker(name = "userService", fallbackMethod = "fallback")
@Bulkhead(name = "userService")
@RateLimiter(name = "userService")
public List<UserDto> getUsers() { ... }

// TimeLimiter needs an async return type
@TimeLimiter(name = "userService", fallbackMethod = "asyncFallback")
@CircuitBreaker(name = "userService")
public CompletableFuture<List<UserDto>> getUsersAsync() {
    return CompletableFuture.supplyAsync(() -> userClient.getAllUsers());
}
```
> Combine **Retry + CircuitBreaker** carefully: retries count as calls, so too many retries can keep a failing service overloaded. Retry only on temporary errors and only on **idempotent** operations (GET, PUT, DELETE, not POST).

**With OpenFeign** (Spring Cloud Circuit Breaker):
```properties
spring.cloud.openfeign.circuitbreaker.enabled=true
```
```java
@FeignClient(name = "user-service", fallbackFactory = UserClientFallbackFactory.class)
```

**With Spring Cloud Gateway**: filter `CircuitBreaker` with `fallbackUri: forward:/fallback/users` (see [API-Gateway.md](API-Gateway.md)).

### Monitoring circuit breakers

| Endpoint | Shows |
|---|---|
| `/actuator/health` | `circuitBreakers` component: state per instance (CLOSED = UP, OPEN = DOWN/UNKNOWN) |
| `/actuator/circuitbreakers` | All circuit breakers and their states |
| `/actuator/circuitbreakerevents` | Recent events: SUCCESS, ERROR, STATE_TRANSITION, NOT_PERMITTED |
| `/actuator/metrics/resilience4j.circuitbreaker.state` | Micrometer metrics (export to Prometheus + Grafana) |

```json
"circuitBreakers": {
  "status": "UP",
  "details": {
    "userService": {
      "status": "UP",
      "details": { "state": "CLOSED", "failureRate": "20.0%", "bufferedCalls": 5, "failedCalls": 1 }
    }
  }
}
```

Listen to state changes in code:
```java
@Bean
ApplicationRunner cbListener(CircuitBreakerRegistry registry) {
    return args -> registry.circuitBreaker("userService").getEventPublisher()
            .onStateTransition(e -> log.warn("Circuit {}: {}", e.getCircuitBreakerName(), e.getStateTransition()));
}
```

---

## 3. Understanding Distributed Tracing

### What is Distributed Tracing?

In a microservice system, **one user request travels through many services**. When something is slow or fails, **which service caused it?** Each service has its own logs, on its own container.

**Distributed tracing** follows a request **across all services** by giving it a unique **trace ID** that is passed along with every call.

```
User request: GET /users     traceId = 6f1a2b3c4d5e6f70
│
├─ api-gateway        span A  [====================================]  120 ms
│   └─ spring-microservice span B   [==============================]  100 ms
│        └─ user-service   span C          [================]          60 ms
│             └─ MySQL query span D              [=======]             25 ms
```

**Key concepts:**
| Term | Meaning |
|---|---|
| **Trace** | The whole journey of one request through the system; identified by a **trace ID** |
| **Span** | One unit of work inside a trace (an HTTP call, a DB query, a method); has a **span ID**, a **parent span ID**, start time, duration, tags |
| **Root span** | The first span (no parent), usually at the gateway |
| **Tags / attributes** | Key-value data on a span: `http.method=GET`, `http.status_code=200`, `error=…` |
| **Context propagation** | Passing the trace ID and span ID to the next service in **HTTP headers** |
| **Sampling** | Deciding which requests to trace (e.g., 10%) to limit overhead |
| **Baggage** | Custom key-values propagated along the trace (e.g., `userId`) |

**How propagation works** (W3C Trace Context standard, default in Spring Boot 3+):
```
api-gateway ──► spring-microservice
   HTTP header:  traceparent: 00-6f1a2b3c4d5e6f708192a3b4c5d6e7f8-a1b2c3d4e5f60718-01
                               │  └──────── trace ID ────────────┘ └─ parent span ─┘ └ sampled
                               version
```
Older format (Zipkin B3): `X-B3-TraceId`, `X-B3-SpanId`, `X-B3-ParentSpanId`, `X-B3-Sampled`.

**Logs get the trace ID too**, so you can search all services' logs for one request:
```
2026-12-05T10:15:01 INFO [spring-microservice,6f1a2b3c4d5e6f70,a1b2c3d4e5f60718] c.l.s.HomeController : Fetching users
2026-12-05T10:15:01 INFO [user-service,6f1a2b3c4d5e6f70,b2c3d4e5f6071829]        c.l.u.UserController : Returning 2 users
                                       └───── same trace ID in both services ─────┘
```

### Benefits of Distributed Tracing

| Benefit | Explanation |
|---|---|
| **Find bottlenecks** | See exactly which service/span is slow (timeline view) |
| **Root cause analysis** | Follow a failed request to the service that actually threw the error |
| **Understand dependencies** | Automatic **service dependency graph**: who calls whom |
| **Correlate logs** | Same trace ID in every service's logs → search across services |
| **Measure latency** | Per-service and end-to-end response times, network overhead |
| **Debug production issues** | Without reproducing locally |
| **Validate architecture** | Detect unexpected calls, N+1 HTTP calls, retries, chatty services |
| **Works with circuit breakers** | See retries, fallbacks and failed calls in the trace |

The three pillars of **observability**:
| Pillar | Answers | Tools |
|---|---|---|
| **Logs** | What happened? | Logback, ELK, Loki |
| **Metrics** | How much / how often? | Micrometer, Prometheus, Grafana |
| **Traces** | Where and how long? | Micrometer Tracing, Zipkin, Jaeger, Tempo |

### Understanding Sleuth and Zipkin

#### Spring Cloud Sleuth (legacy)
**Spring Cloud Sleuth** was the Spring Cloud library for distributed tracing (Spring Boot **1.x / 2.x**):
- Automatically created **trace and span IDs** for incoming and outgoing requests (RestTemplate, Feign, WebClient, messaging…)
- **Propagated** them via HTTP headers (B3)
- Added them to **logs**: `[app-name,traceId,spanId]`
- Sent spans to **Zipkin**
- Based on Brave (OpenZipkin's tracer)

> ⚠️ **Sleuth is discontinued.** Its last version (3.1.x) supports only **Spring Boot 2.x**. Since **Spring Boot 3**, its functionality moved into **Micrometer Tracing**, which is built into Spring Boot through the **Observation API**.

| | Spring Cloud Sleuth | **Micrometer Tracing** |
|---|---|---|
| Spring Boot | 2.x | **3.x / 4.x** |
| Part of | Spring Cloud | **Micrometer** (integrated in Spring Boot) |
| Tracer | Brave | **Brave** or **OpenTelemetry** (bridge) |
| Exporters | Zipkin | **Zipkin**, OTLP (Jaeger, Tempo, …), Wavefront |
| Propagation default | B3 | **W3C** `traceparent` (B3 configurable) |
| Log pattern | `[app,traceId,spanId]` | `[app,traceId,spanId]` (`logging.pattern.correlation`) |
| API | `Tracer` (Sleuth) | `Observation` API + `Tracer` |

Concepts are the same, so "Sleuth traces" today means **Micrometer Tracing traces**.

#### Zipkin
**Zipkin** (originally by Twitter, now OpenZipkin) is a **distributed tracing system** that **collects, stores and visualizes** spans.

```
┌──────────────────┐   spans (HTTP POST /api/v2/spans)    ┌─────────────────────────────┐
│ api-gateway      │ ───────────────────────────────────► │          ZIPKIN             │
├──────────────────┤                                      │  Collector → Storage → API  │
│ spring-micro...  │ ───────────────────────────────────► │      (in-memory, MySQL,     │
├──────────────────┤                                      │   Cassandra, Elasticsearch) │
│ user-service     │ ───────────────────────────────────► │        → Web UI :9411       │
└──────────────────┘                                      └─────────────────────────────┘
   Micrometer Tracing (instrument + propagate + report)
```

| Zipkin component | Role |
|---|---|
| **Collector** | Receives spans (HTTP, Kafka, RabbitMQ) |
| **Storage** | In-memory (default, lost on restart), MySQL, Cassandra, Elasticsearch |
| **Query API** | Search traces |
| **Web UI** | Timeline view, dependency graph |

Alternatives: **Jaeger**, **Grafana Tempo**, Elastic APM, Datadog, New Relic (many accept **OTLP**, the OpenTelemetry protocol).

### Deploying Zipkin with Docker Compose

Add to `docker-compose.yml`:
```yaml
services:
  zipkin:
    image: openzipkin/zipkin:latest
    container_name: zipkin
    ports:
      - "9411:9411"             # UI + API
    networks:
      - backend
```
```powershell
docker compose up -d zipkin
# open http://localhost:9411
```

Standalone (without Compose):
```powershell
docker run -d --name zipkin -p 9411:9411 openzipkin/zipkin
```

Persistent storage (optional; default is in-memory):
```yaml
  zipkin:
    image: openzipkin/zipkin:latest
    environment:
      STORAGE_TYPE: mysql
      MYSQL_HOST: mysql
      MYSQL_USER: zipkin
      MYSQL_PASS: zipkin
```

### Configuring Spring Boot with Zipkin

Do this in **every service** that should appear in traces (`spring-microservice` and `user service`).

**1. Dependencies** (Spring Boot 4):
```gradle
dependencies {
    implementation 'org.springframework.boot:spring-boot-starter-web'
    implementation 'org.springframework.boot:spring-boot-starter-actuator'
    implementation 'org.springframework.boot:spring-boot-starter-zipkin'   // Micrometer Tracing + Brave + Zipkin reporter
}
```
| Spring Boot | Dependencies |
|---|---|
| 2.x | `spring-cloud-starter-sleuth` + `spring-cloud-sleuth-zipkin` |
| 3.x | `spring-boot-starter-actuator` + `io.micrometer:micrometer-tracing-bridge-brave` + `io.zipkin.reporter2:zipkin-reporter-brave` |
| **4.x** | **`spring-boot-starter-zipkin`** (+ actuator) |
| 4.x with OpenTelemetry | `spring-boot-starter-opentelemetry` (export via OTLP) |

**2. Configuration** `application.properties`:
```properties
spring.application.name=user-service          # name shown in Zipkin

# Trace 100% of requests (default 0.1 = 10%). Use 1.0 for learning, lower in production
management.tracing.sampling.probability=1.0

# Where to send spans (Spring Boot 4 property; default http://localhost:9411/api/v2/spans)
management.tracing.export.zipkin.endpoint=${ZIPKIN_URL:http://localhost:9411/api/v2/spans}
```
| Property | Default | Meaning |
|---|---|---|
| `management.tracing.sampling.probability` | `0.1` | Fraction of requests traced |
| `management.tracing.export.zipkin.endpoint` | `http://localhost:9411/api/v2/spans` | Zipkin collector URL |
| `management.tracing.enabled` | `true` | Turn tracing on/off |
| `management.tracing.propagation.type` | `W3C` | `W3C` and/or `B3` |
| `logging.pattern.correlation` | `[app,traceId,spanId]` | Log correlation format |

> In Spring Boot 3 the endpoint property was `management.zipkin.tracing.endpoint`; in Spring Boot 4 it's `management.tracing.export.zipkin.endpoint`.

In Docker Compose:
```yaml
  user-service:
    environment:
      ZIPKIN_URL: http://zipkin:9411/api/v2/spans
  spring-microservice:
    environment:
      ZIPKIN_URL: http://zipkin:9411/api/v2/spans
```

**3. Use instrumented HTTP clients.** ⚠️ This is the most common mistake: trace context is only propagated by clients built from **Spring's auto-configured builders**:
```java
// ❌ NOT traced: static factory skips instrumentation; user-service starts a NEW trace
RestClient client = RestClient.create("http://user-service:8081");

// ✅ traced: inject the auto-configured builder
public HomeController(RestClient.Builder builder) {
    this.client = builder.baseUrl("http://user-service:8081").build();
}
```
| Client | Traced automatically when… |
|---|---|
| `RestClient` | Built from the injected `RestClient.Builder` |
| `RestTemplate` | Built from the injected `RestTemplateBuilder` |
| `WebClient` | Built from the injected `WebClient.Builder` |
| OpenFeign | `io.github.openfeign:feign-micrometer` on the classpath |
| Spring Cloud Gateway | Automatically |
| JDBC / JPA queries | With `datasource-micrometer` (optional) |
| Kafka / RabbitMQ | Enable observation on the template/listener |

**4. Custom spans** (optional): trace your own business methods:
```java
@Service
public class UserService {

    @Observed(name = "user.find", contextualName = "find-user-by-id")   // creates a span
    public User findById(Long id) { ... }
}
```
(`@Observed` needs AOP: `spring-boot-starter-aspectj`.) Or manually:
```java
Observation.createNotStarted("user.import", observationRegistry)
        .lowCardinalityKeyValue("source", "csv")
        .observe(() -> importUsers());
```
Add info to the current span:
```java
@Autowired Tracer tracer;
tracer.currentSpan().tag("user.id", String.valueOf(id));
```

### Viewing Sleuth traces in Zipkin

1. Start everything: `docker compose up -d --build`
2. Send some requests: `Invoke-RestMethod http://localhost:8080/users` (a few times)
3. Open **http://localhost:9411**
4. Click **"Run Query"** (or filter by `serviceName=spring-microservice`, duration, tags)

**Search results:**
```
┌───────────────────────────────────────────────────────────────────────────┐
│ Root                         Start time      Spans   Duration             │
│ spring-microservice: get /users  10:15:01     2      58.3ms  ████████     │
│ spring-microservice: get /users  10:15:03     2      12.1ms  ██           │
└───────────────────────────────────────────────────────────────────────────┘
```

**Trace detail (timeline):** click a trace:
```
Trace ID: 6f1a2b3c4d5e6f708192a3b4c5d6e7f8          Duration: 58.3ms   Services: 2   Spans: 3

spring-microservice   http get /users              [██████████████████████████████] 58.3ms
spring-microservice   ├─ http get (client)              [████████████████████]      41.0ms
user-service          │  └─ http get /users                [███████████████]        35.2ms
```
Click a span to see **tags**: `http.method=GET`, `http.url=/users`, `status=200`, `exception=…`, the service's IP, and timing annotations (client send, server receive, server send, client receive).

**Error traces** appear **red**. With a circuit breaker, you can see failed calls, and fallbacks that return instantly with no downstream span.

**Dependencies tab:** an automatic graph of service calls:
```
 spring-microservice ──(120 calls)──► user-service
```

**Find a trace from a log line:** copy the trace ID from a log (`[spring-microservice,6f1a2b3c…,…]`) → paste into the Zipkin search box ("Search by trace ID").

**Zipkin API:**
```
GET http://localhost:9411/api/v2/services
GET http://localhost:9411/api/v2/traces?serviceName=user-service&limit=10
GET http://localhost:9411/api/v2/trace/{traceId}
```

---

## 4. Applying Both to This Project

```
                       ┌──────────────┐
                       │   Zipkin     │ :9411  (traces UI)
                       └──────▲───────┘
                 spans        │        spans
          ┌───────────────────┴──────────────────┐
┌─────────┴────────────┐   traceparent   ┌───────┴────────┐
│ spring-microservice  │ ──────────────► │  user-service  │
│ :8080                │                 │  :8081         │
│ @CircuitBreaker      │                 └────────────────┘
│  "userService"       │
│  → fallback if down  │
└──────────────────────┘
```

| Step | Change |
|---|---|
| 1 | `docker-compose.yml`: add `zipkin` service (port 9411); set `ZIPKIN_URL` for both services |
| 2 | Both services: add `spring-boot-starter-actuator` + `spring-boot-starter-zipkin`; set `management.tracing.sampling.probability=1.0` and `management.tracing.export.zipkin.endpoint=${ZIPKIN_URL:...}` |
| 3 | `spring-microservice`: change `HomeController` to use the injected `RestClient.Builder` (instead of `RestClient.create`) so the trace propagates to `user-service` |
| 4 | `spring-microservice`: add `resilience4j-spring-boot4` + `spring-boot-starter-aspectj`; move the call into a `UserGatewayService` with `@CircuitBreaker(name = "userService", fallbackMethod = ...)`; configure `resilience4j.circuitbreaker.instances.userService` |
| 5 | Test: `docker compose stop user-service` → `/users` returns the fallback; `/actuator/circuitbreakers` shows OPEN; Zipkin shows the traces |

These need **no Spring Cloud BOM**: Resilience4j and Micrometer Tracing work with plain Spring Boot 4.2.

See also: [API-Gateway.md](API-Gateway.md) · [FeignClient.md](FeignClient.md) · [Service-Discovery.md](Service-Discovery.md) · [Docker-Compose.md](Docker-Compose.md)
