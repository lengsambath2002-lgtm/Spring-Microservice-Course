# FeignClient

## Table of Contents
> 📚 **Topic 8 of 18** in [Topics (learning path)](../README.md#topics-learning-path) · ← Previous: [Docker Compose](Docker-Compose.md) · Next: [Service Discovery](Service-Discovery.md) →

1. [What is FeignClient?](#1-what-is-feignclient)
2. [Calling REST Services in Spring Boot](#2-calling-rest-services-in-spring-boot)
3. [RestTemplate vs. FeignClient vs. WebClient](#3-understanding-resttemplate-vs-feignclient-vs-webclient)
4. [Understanding Spring Boot FeignClient](#4-understanding-spring-boot-feignclient)
   - [Setup](#setup)
   - [Creating a FeignClient Instance](#creating-a-feignclient-instance)
   - [Sending HTTP requests](#sending-http-requests)
   - [Reading the response](#reading-the-response)
   - [Error handling](#error-handling)
   - [Configuration: timeouts, logging, headers](#configuration-timeouts-logging-headers)
   - [Feign with Eureka and Circuit Breaker](#feign-with-eureka-and-circuit-breaker)
   - [Testing a FeignClient](#testing-a-feignclient)
5. [Using Feign in This Project](#5-using-feign-in-this-project)

---

## 1. What is FeignClient?

**Feign** is a **declarative HTTP client**. Instead of writing code that builds URLs, sends requests and parses responses, you **write a Java interface with annotations**, and Feign **generates the implementation** at runtime.

- Originally created by **Netflix** (Netflix OSS), now the open-source **OpenFeign** project
- **Spring Cloud OpenFeign** integrates it with Spring Boot: you use familiar **Spring MVC annotations** (`@GetMapping`, `@PathVariable`, `@RequestBody`…)
- Mostly used for **service-to-service communication** in microservices

Same idea as Spring Data JPA: **interface in, implementation generated.**

```java
@FeignClient(name = "user-service", url = "http://user-service:8081")
public interface UserClient {

    @GetMapping("/users/{id}")
    UserDto getUser(@PathVariable Long id);
}
```
```java
UserDto user = userClient.getUser(1L);    // looks like a normal method call, but is an HTTP GET
```

How it works:
```
  userClient.getUser(1L)
          │
          ▼
┌──────────────────────────────┐
│ Feign proxy (generated)      │  1. reads annotations: GET /users/{id}
│                              │  2. builds URL: http://user-service:8081/users/1
│  Encoder  ─ Java → JSON      │  3. sends HTTP request
│  Decoder  ─ JSON → Java      │  4. converts JSON response → UserDto
│  ErrorDecoder, Interceptors  │
└──────────────┬───────────────┘
               ▼  HTTP
        user-service :8081
```

Why use Feign?

| Benefit | Explanation |
|---|---|
| **Less code** | No `RestTemplate`/`RestClient` boilerplate: one interface per remote service |
| **Readable** | Remote API looks like a local Java interface |
| **Spring MVC annotations** | Same annotations as your controllers |
| **Spring Cloud integration** | Service discovery (**Eureka**) + client-side load balancing by service name, circuit breaker (**Resilience4j**) |
| **Pluggable** | Custom encoders, decoders, error decoders, interceptors, logging |
| **Easy to mock** | It's just an interface; mock it in unit tests |

---

## 2. Calling REST Services in Spring Boot

In a microservice architecture, services call each other over HTTP:
```
Browser ──► spring-microservice :8080 ──HTTP──► user-service :8081
             (needs user data)                  GET /users/1 → {"id":1,"name":"Alice"}
```

Spring offers several HTTP clients:

| Client | Since | Style | Blocking? | Status |
|---|---|---|---|---|
| **`RestTemplate`** | Spring 3 (2009) | Template methods (`getForObject`) | Blocking | **Maintenance mode**; Spring recommends `RestClient` for new code |
| **`WebClient`** | Spring 5 (2017) | Fluent, reactive (`Mono`/`Flux`) | **Non-blocking** | Active (needs WebFlux) |
| **`RestClient`** | Spring 6.1 (2023) | Fluent, like WebClient | Blocking | ✅ Recommended for blocking code |
| **HTTP Interface** (`@HttpExchange`) | Spring 6 (2022) | **Declarative** interface | Either (on RestClient or WebClient) | ✅ Built into Spring Framework |
| **OpenFeign** (`@FeignClient`) | Spring Cloud | **Declarative** interface | Blocking | Mature; Spring Cloud considers it feature-complete and suggests HTTP Interfaces for new projects |

The same call with each client:

**RestTemplate**
```java
RestTemplate restTemplate = new RestTemplate();
UserDto user = restTemplate.getForObject("http://user-service:8081/users/{id}", UserDto.class, 1);
```

**WebClient**
```java
WebClient webClient = WebClient.create("http://user-service:8081");
UserDto user = webClient.get().uri("/users/{id}", 1)
        .retrieve()
        .bodyToMono(UserDto.class)
        .block();                     // block() only if you aren't in a reactive app
```

**RestClient** (used in this project's `HomeController`)
```java
RestClient restClient = RestClient.create("http://user-service:8081");
UserDto user = restClient.get().uri("/users/{id}", 1)
        .retrieve()
        .body(UserDto.class);
```

**FeignClient**
```java
@FeignClient(name = "user-service", url = "http://user-service:8081")
interface UserClient {
    @GetMapping("/users/{id}")
    UserDto getUser(@PathVariable Long id);
}

UserDto user = userClient.getUser(1L);
```

**HTTP Interface** (Spring's built-in declarative alternative)
```java
@HttpExchange("/users")
interface UserClient {
    @GetExchange("/{id}")
    UserDto getUser(@PathVariable Long id);
}

// create the proxy on top of RestClient
RestClient restClient = RestClient.create("http://user-service:8081");
UserClient userClient = HttpServiceProxyFactory
        .builderFor(RestClientAdapter.create(restClient))
        .build()
        .createClient(UserClient.class);
```

---

## 3. Understanding RestTemplate vs. FeignClient vs. WebClient

| | **RestTemplate** | **FeignClient** | **WebClient** |
|---|---|---|---|
| Style | Imperative (template methods) | **Declarative** (annotated interface) | Fluent / functional, reactive |
| Code amount | Medium–high | **Lowest** | Medium |
| Blocking | ✅ Blocking (one thread per request) | ✅ Blocking | ❌ **Non-blocking** (also usable blocking with `.block()`) |
| Reactive (`Mono`/`Flux`) | ❌ | ❌ | ✅ |
| Dependency | `spring-web` (built in) | `spring-cloud-starter-openfeign` + Spring Cloud BOM | `spring-boot-starter-webflux` |
| Service discovery / load balancing | `@LoadBalanced RestTemplate` | ✅ Built in (`@FeignClient(name = "user-service")`) | `@LoadBalanced WebClient.Builder` |
| Circuit breaker | Manual (Resilience4j) | ✅ `fallback` / `fallbackFactory` | Manual / Resilience4j reactor |
| Error handling | `ResponseErrorHandler` / try-catch | `ErrorDecoder`, `FeignException` | `onStatus(...)`, `WebClientResponseException` |
| Streaming / high concurrency | ❌ | ❌ | ✅ Best |
| Testing | `MockRestServiceServer` | Mock the interface / WireMock | `MockWebServer` / WireMock |
| Status | Maintenance mode | Mature, feature-complete | Active |
| Best for | Legacy code | **Microservice-to-microservice calls** in Spring Cloud apps | Reactive apps, many parallel calls, streaming |

**When to use which:**
```
Building a reactive (WebFlux) app or need many concurrent/streaming calls?
   └─ yes → WebClient
   └─ no  → Want a declarative interface?
              ├─ yes → Using Spring Cloud (Eureka, LoadBalancer, circuit breaker)?
              │          ├─ yes → FeignClient  (or HTTP Interface + @LoadBalanced RestClient)
              │          └─ no  → HTTP Interface (@HttpExchange)
              └─ no  → RestClient
                       (RestTemplate only for existing code)
```

---

## 4. Understanding Spring Boot FeignClient

### Setup

**1. Dependencies**: Feign is part of **Spring Cloud**, so you need the Spring Cloud BOM.
```gradle
ext {
    // must match your Spring Boot version: 2026.0.x ↔ Spring Boot 4.2 (this project)
    // check: https://spring.io/projects/spring-cloud#overview (Supported Boot versions)
    set('springCloudVersion', "2026.0.0")
}

dependencies {
    implementation 'org.springframework.boot:spring-boot-starter-web'
    implementation 'org.springframework.cloud:spring-cloud-starter-openfeign'
}

dependencyManagement {
    imports {
        mavenBom "org.springframework.cloud:spring-cloud-dependencies:${springCloudVersion}"
    }
}
```
> ⚠️ The Spring Cloud version must match the Spring Boot version (e.g., Spring Cloud 2025.0.x ↔ Boot 3.5, 2025.1.x ↔ Boot 4.0). A mismatch fails at startup with a compatibility error.

**2. Enable Feign** on the application class:
```java
@SpringBootApplication
@EnableFeignClients                 // scans for @FeignClient interfaces
public class SpringMicroserviceApplication {
    public static void main(String[] args) {
        SpringApplication.run(SpringMicroserviceApplication.class, args);
    }
}
```
`@EnableFeignClients(basePackages = "com.lsb.spring_microservice.client")` if clients are outside the main package.

### Creating a FeignClient Instance

**1. DTO** matching the remote JSON:
```java
public record UserDto(Long id, String name, String email) {}
```
Unknown JSON fields are ignored by Spring Boot's default Jackson settings.

**2. Feign interface:**
```java
package com.lsb.spring_microservice.client;

@FeignClient(
    name = "user-service",                    // client name (also the service ID with Eureka)
    url  = "${user-service.url}",             // base URL from configuration
    path = "/users"                           // common prefix for all methods
)
public interface UserClient {

    @GetMapping
    List<UserDto> getAllUsers();

    @GetMapping("/{id}")
    UserDto getUserById(@PathVariable("id") Long id);
}
```
```properties
# application.properties
user-service.url=http://localhost:8081
```
```yaml
# docker-compose.yml → override per environment
environment:
  USER_SERVICE_URL: http://user-service:8081     # maps to user-service.url
```

**`@FeignClient` attributes:**

| Attribute | Purpose |
|---|---|
| `name` / `value` | Client name; with service discovery it's the **service ID** (e.g., `user-service`) |
| `url` | Fixed base URL (skip service discovery). Supports `${...}` placeholders |
| `path` | Common path prefix for all methods |
| `configuration` | Custom config class (encoder, decoder, interceptors, logger level) |
| `fallback` | Class implementing the interface, used when calls fail (circuit breaker) |
| `fallbackFactory` | Like `fallback`, but receives the exception |
| `contextId` | Unique bean name when two clients share the same `name` |
| `dismiss404` | Return `null`/empty instead of throwing on 404 |

**3. Inject and use it** like any Spring bean:
```java
@Service
public class UserGatewayService {

    private final UserClient userClient;

    public UserGatewayService(UserClient userClient) {   // Spring injects the generated proxy
        this.userClient = userClient;
    }

    public List<UserDto> users() {
        return userClient.getAllUsers();                  // HTTP GET http://.../users
    }
}
```

### Sending HTTP requests

Feign uses the **same annotations as Spring MVC controllers**: the client interface often mirrors the remote controller.

```java
@FeignClient(name = "user-service", url = "${user-service.url}", path = "/users")
public interface UserClient {

    // GET /users
    @GetMapping
    List<UserDto> getAllUsers();

    // GET /users/1
    @GetMapping("/{id}")
    UserDto getUserById(@PathVariable("id") Long id);

    // GET /users/search?name=Al&page=0&size=10
    @GetMapping("/search")
    List<UserDto> search(@RequestParam("name") String name,
                         @RequestParam(value = "page", defaultValue = "0") int page,
                         @RequestParam(value = "size", defaultValue = "10") int size);

    // POST /users   body: {"name":"...","email":"..."}
    @PostMapping
    UserDto createUser(@RequestBody CreateUserRequest request);

    // PUT /users/1
    @PutMapping("/{id}")
    UserDto updateUser(@PathVariable("id") Long id, @RequestBody CreateUserRequest request);

    // PATCH /users/1/status?active=false
    @PatchMapping("/{id}/status")
    void changeStatus(@PathVariable("id") Long id, @RequestParam("active") boolean active);

    // DELETE /users/1
    @DeleteMapping("/{id}")
    void deleteUser(@PathVariable("id") Long id);

    // Header per call
    @GetMapping("/me")
    UserDto me(@RequestHeader("Authorization") String bearerToken);

    // Query params from a map or object
    @GetMapping("/filter")
    List<UserDto> filter(@SpringQueryMap UserFilter filter);   // ?name=..&minAge=..
}
```

| Annotation | Sends as |
|---|---|
| `@GetMapping`, `@PostMapping`, `@PutMapping`, `@PatchMapping`, `@DeleteMapping` | HTTP method + path |
| `@PathVariable("id")` | Path segment `/users/{id}` |
| `@RequestParam("name")` | Query parameter `?name=` |
| `@RequestBody` | JSON body (Jackson encoder) |
| `@RequestHeader("X-Name")` | HTTP header |
| `@SpringQueryMap` | Object/map fields as query parameters |
| `consumes` / `produces` | `Content-Type` / `Accept` headers |

> Always give the **name** in `@PathVariable("id")` / `@RequestParam("name")`. Feign needs it unless the `-parameters` compiler flag is set (Spring Boot's Gradle plugin sets it, but being explicit avoids surprises).

Usage:
```java
UserDto created = userClient.createUser(new CreateUserRequest("Carol", "carol@mail.com"));
userClient.updateUser(created.id(), new CreateUserRequest("Caroline", "carol@mail.com"));
userClient.deleteUser(created.id());
```

### Reading the response

Feign converts the response body using the **return type** of the method.

| Return type | What you get |
|---|---|
| `UserDto` | Body converted to an object (throws `FeignException` on 4xx/5xx) |
| `List<UserDto>` | JSON array converted to a list |
| `String` | Raw body text |
| `void` | Body ignored (only success/failure matters) |
| `ResponseEntity<UserDto>` | **Status code + headers + body** |
| `Optional<UserDto>` | Empty on 404 when `dismiss404 = true` |
| `feign.Response` | Low-level raw response (status, headers, body stream) |

#### Body as object
```java
UserDto user = userClient.getUserById(1L);
System.out.println(user.name());          // Alice
```

#### Status and headers with `ResponseEntity`
```java
@PostMapping
ResponseEntity<UserDto> createUser(@RequestBody CreateUserRequest request);
```
```java
ResponseEntity<UserDto> response = userClient.createUser(request);

HttpStatusCode status = response.getStatusCode();          // 201 CREATED
URI location = response.getHeaders().getLocation();        // /users/3
UserDto body = response.getBody();                         // {"id":3,...}

if (response.getStatusCode().is2xxSuccessful()) { ... }
```

#### Raw `feign.Response`
```java
@GetMapping("/{id}")
feign.Response getRaw(@PathVariable("id") Long id);
```
```java
try (feign.Response r = userClient.getRaw(1L)) {
    int status = r.status();
    Map<String, Collection<String>> headers = r.headers();
    String body = new String(r.body().asInputStream().readAllBytes(), StandardCharsets.UTF_8);
}
```

#### Generic / wrapped responses
```java
public record PageResponse<T>(List<T> content, PageMeta page) {}
public record PageMeta(int size, int number, long totalElements, int totalPages) {}

@GetMapping
PageResponse<UserDto> getPage(@RequestParam("page") int page, @RequestParam("size") int size);
```
Feign keeps generic type information, so `PageResponse<UserDto>` is decoded correctly.

### Error handling

By default, any **non-2xx** response throws a **`FeignException`** subclass:

| Status | Exception |
|---|---|
| 400 | `FeignException.BadRequest` |
| 401 | `FeignException.Unauthorized` |
| 403 | `FeignException.Forbidden` |
| 404 | `FeignException.NotFound` |
| 409 | `FeignException.Conflict` |
| 500 | `FeignException.InternalServerError` |
| 503 | `FeignException.ServiceUnavailable` |
| Connection refused / timeout | `RetryableException` |

```java
try {
    return userClient.getUserById(id);
} catch (FeignException.NotFound e) {
    throw new UserNotFoundException(id);
} catch (FeignException e) {
    log.error("user-service failed: status={} body={}", e.status(), e.contentUTF8());
    throw e;
}
```

**Custom `ErrorDecoder`**: translate errors centrally into your own exceptions:
```java
public class UserClientErrorDecoder implements ErrorDecoder {

    private final ErrorDecoder defaultDecoder = new ErrorDecoder.Default();

    @Override
    public Exception decode(String methodKey, Response response) {
        return switch (response.status()) {
            case 404 -> new UserNotFoundException("User not found (" + methodKey + ")");
            case 400 -> new IllegalArgumentException("Bad request to user-service");
            default  -> defaultDecoder.decode(methodKey, response);
        };
    }
}
```
Register it as a `@Bean` in the client's configuration class (see below).

### Configuration: timeouts, logging, headers

#### Properties
```properties
# all clients
spring.cloud.openfeign.client.config.default.connect-timeout=2000
spring.cloud.openfeign.client.config.default.read-timeout=5000
spring.cloud.openfeign.client.config.default.logger-level=basic

# one client (by name)
spring.cloud.openfeign.client.config.user-service.read-timeout=3000
spring.cloud.openfeign.client.config.user-service.logger-level=full

# Feign logs at DEBUG → enable for the client package
logging.level.com.lsb.spring_microservice.client=DEBUG
```
> Older tutorials use `feign.client.config.*`; current Spring Cloud uses `spring.cloud.openfeign.client.config.*`.

| Logger level | Logs |
|---|---|
| `NONE` | Nothing (default) |
| `BASIC` | Method, URL, status, time |
| `HEADERS` | BASIC + headers |
| `FULL` | Headers + bodies + metadata |

#### Java configuration class
```java
public class UserClientConfig {       // no @Configuration, so it applies only to this client

    @Bean
    Logger.Level feignLoggerLevel() {
        return Logger.Level.FULL;
    }

    @Bean
    ErrorDecoder errorDecoder() {
        return new UserClientErrorDecoder();
    }

    @Bean
    RequestInterceptor authInterceptor() {      // add headers to every request
        return template -> template.header("X-Request-Source", "spring-microservice");
    }
}

@FeignClient(name = "user-service", url = "${user-service.url}", configuration = UserClientConfig.class)
public interface UserClient { ... }
```
> ⚠️ If the config class has `@Configuration` and is in a scanned package, its beans apply to **all** Feign clients.

`RequestInterceptor` uses: auth tokens (`Authorization: Bearer …`), correlation/trace IDs, API keys.

### Feign with Eureka and Circuit Breaker

**With service discovery (Eureka):** remove `url`, and Feign looks up `name` in Eureka and load-balances between instances.
```gradle
implementation 'org.springframework.cloud:spring-cloud-starter-netflix-eureka-client'
implementation 'org.springframework.cloud:spring-cloud-starter-loadbalancer'
```
```java
@FeignClient(name = "user-service", path = "/users")   // no url → resolved via Eureka
public interface UserClient { ... }
```
```
spring-microservice ──► Eureka: "where is user-service?" ──► [10.0.0.5:8081, 10.0.0.6:8081]
                    ──► LoadBalancer picks one ──► GET /users/1
```

**With a circuit breaker (Resilience4j) + fallback:**
```gradle
implementation 'org.springframework.cloud:spring-cloud-starter-circuitbreaker-resilience4j'
```
```properties
spring.cloud.openfeign.circuitbreaker.enabled=true
```
```java
@FeignClient(name = "user-service", url = "${user-service.url}",
             fallbackFactory = UserClientFallbackFactory.class)
public interface UserClient {
    @GetMapping("/users")
    List<UserDto> getAllUsers();
}

@Component
public class UserClientFallbackFactory implements FallbackFactory<UserClient> {
    @Override
    public UserClient create(Throwable cause) {
        return () -> {
            // user-service is down or slow → return a safe default
            return List.of();
        };
    }
}
```
```
spring-microservice ──► user-service ❌ (down / timeout)
                    └─► fallback → [] (app keeps working)
```

### Testing a FeignClient

**Unit test the caller**: the client is just an interface, so mock it:
```java
@ExtendWith(MockitoExtension.class)
class UserGatewayServiceTest {

    @Mock UserClient userClient;
    @InjectMocks UserGatewayService service;

    @Test
    void returnsUsersFromClient() {
        given(userClient.getAllUsers()).willReturn(List.of(new UserDto(1L, "Alice", "a@mail.com")));

        assertThat(service.users()).extracting(UserDto::name).containsExactly("Alice");
    }
}
```

**Integration test the client itself** against a fake HTTP server (WireMock):
```java
@SpringBootTest(properties = "user-service.url=http://localhost:${wiremock.server.port}")
@EnableWireMock
class UserClientIT {

    @Autowired UserClient userClient;

    @Test
    void getUserById() {
        stubFor(get("/users/1").willReturn(okJson("""
            {"id":1,"name":"Alice","email":"a@mail.com"}
            """)));

        assertThat(userClient.getUserById(1L).name()).isEqualTo("Alice");
    }
}
```

---

## 5. Using Feign in This Project

Today, `spring-microservice` (port 8080) calls `user-service` (port 8081) with **RestClient** in `HomeController`:
```java
RestClient userServiceClient = RestClient.create(userServiceUrl);
List<?> users = userServiceClient.get().uri("/users").retrieve().body(List.class);
```

With Feign, it becomes:
```java
// client/UserClient.java
@FeignClient(name = "user-service", url = "${USER_SERVICE_URL:http://localhost:8081}")
public interface UserClient {
    @GetMapping("/users")
    List<UserDto> getAllUsers();

    @GetMapping("/users/{id}")
    UserDto getUserById(@PathVariable("id") Long id);
}

// HomeController.java
@RestController
public class HomeController {
    private final UserClient userClient;

    public HomeController(UserClient userClient) { this.userClient = userClient; }

    @GetMapping("/users")
    public List<UserDto> users() { return userClient.getAllUsers(); }

    @GetMapping("/users/{id}")
    public UserDto user(@PathVariable Long id) { return userClient.getUserById(id); }
}
```
`USER_SERVICE_URL=http://user-service:8081` is already set in `docker-compose.yml`, so the same code works locally and in Docker.

Steps:
1. Add the Spring Cloud BOM (version compatible with Spring Boot 4.2) and `spring-cloud-starter-openfeign` to the root `build.gradle`
2. Add `@EnableFeignClients` to `SpringMicroserviceApplication`
3. Create `UserDto` and `UserClient`
4. Replace `RestClient` in `HomeController` with `UserClient`
5. `docker compose up -d --build` → `http://localhost:8080/users`

See also: [Microservices.md](Microservices.md) · [Spring-Boot-Testing.md](Spring-Boot-Testing.md)
