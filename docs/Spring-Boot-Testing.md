# Spring Boot Testing

## Table of Contents
> 📚 **Topic 5 of 18** in [Topics (learning path)](../README.md#topics-learning-path) · ← Previous: [Spring Data JPA](Spring-Data-JPA.md) · Next: [Docker Deployment](Docker.md) →

1. [Understand Testing](#1-understand-testing)
2. [Understand JUnit 5](#2-understand-junit-5)
3. [Understand Mockito](#3-understand-mockito)
4. [Understand Spring MVC Testing](#4-understand-spring-mvc-testing)
5. [Understand Spring MVC RestController](#5-understand-spring-mvc-restcontroller)
6. [Testing in This Project](#6-testing-in-this-project)

> **Versions in this project:** Spring Boot 4.2 → Spring Framework 7, **JUnit Jupiter 6** (same API as JUnit 5: `org.junit.jupiter.api.*`), Mockito 5, AssertJ.
> Spring Boot 4 changes to know: `@MockBean` → **`@MockitoBean`**; `@WebMvcTest` moved to the `spring-boot-starter-webmvc-test` module (package `org.springframework.boot.webmvc.test.autoconfigure`).

---

## 1. Understand Testing

### What is software testing?
**Testing** = checking automatically that code **does what it should**, by running it with known inputs and **asserting** the expected outputs.

```java
@Test
void addsTwoNumbers() {
    Calculator calc = new Calculator();
    int result = calc.add(2, 3);
    assertEquals(5, result);       // ✅ pass or ❌ fail
}
```

### Why test?
| Benefit | Explanation |
|---|---|
| **Catch bugs early** | Cheaper to fix during development than in production |
| **Safe refactoring** | Change code confidently; tests tell you if something broke |
| **Living documentation** | Tests show how code is meant to be used |
| **Better design** | Testable code is usually loosely coupled (dependency injection) |
| **Confidence to deploy** | CI runs tests on every push; only green builds are deployed |
| **Regression prevention** | Once fixed, a bug stays fixed (a test guards it) |

### Types of tests
| Type | Tests | Speed | Dependencies | Spring tools |
|---|---|---|---|---|
| **Unit test** | One class/method in isolation | ⚡ Milliseconds | Mocked (Mockito) | JUnit + Mockito, **no Spring context** |
| **Slice test** | One layer (web, JPA…) | Fast (seconds) | Partial Spring context | `@WebMvcTest`, `@DataJpaTest` |
| **Integration test** | Several components together (real DB, real context) | Slower | Real Spring context, DB (H2/Testcontainers) | `@SpringBootTest` |
| **End-to-end (E2E)** | Whole system via HTTP/UI | Slowest | Everything running | `RANDOM_PORT`, Selenium/Playwright |

Other kinds: contract tests (between microservices), performance/load tests (JMeter, Gatling), security tests.

### The testing pyramid
```
                ▲
               ╱ ╲          E2E tests          few, slow, expensive
              ╱───╲
             ╱     ╲        Integration tests  some
            ╱───────╲
           ╱         ╲      Slice tests        more
          ╱───────────╲
         ╱             ╲    Unit tests         many, fast, cheap
        ╱───────────────╲
```
Write **many unit tests**, fewer integration tests, and only a few E2E tests.

### Structure of a good test: Arrange–Act–Assert (Given–When–Then)
```java
@Test
void findById_returnsUser_whenUserExists() {
    // Arrange (Given): set up data and mocks
    User alice = new User(1L, "Alice");
    when(userRepository.findById(1L)).thenReturn(Optional.of(alice));

    // Act (When): call the method under test
    User result = userService.findById(1L);

    // Assert (Then): check the outcome
    assertThat(result.getName()).isEqualTo("Alice");
}
```

### Good test principles: F.I.R.S.T.
| | Meaning |
|---|---|
| **F**ast | Run in milliseconds so you run them often |
| **I**ndependent | No test depends on another or on execution order |
| **R**epeatable | Same result every time, on any machine (no real time/network/random without control) |
| **S**elf-validating | Pass/fail automatically via assertions (no manual log reading) |
| **T**imely | Written together with (or before, in TDD) the code |

Naming: `methodName_expectedBehavior_whenCondition`, e.g. `findById_throwsNotFound_whenUserMissing`, or use `@DisplayName("…")`.

### Test project structure
```
user service/
├── src/main/java/com/lsb/user_servicce/
│   ├── UserController.java
│   └── UserService.java
└── src/test/java/com/lsb/user_servicce/      ← same package as main code
    ├── UserControllerTest.java
    └── UserServiceTest.java
```

### `spring-boot-starter-test`
Already in `build.gradle`:
```gradle
testImplementation 'org.springframework.boot:spring-boot-starter-test'
testRuntimeOnly 'org.junit.platform:junit-platform-launcher'
```
It includes:

| Library | Purpose |
|---|---|
| **JUnit Jupiter** | Test framework (`@Test`, assertions) |
| **Spring Test / Spring Boot Test** | Spring context in tests, `MockMvc`, `@SpringBootTest` |
| **AssertJ** | Fluent assertions: `assertThat(x).isEqualTo(y)` |
| **Hamcrest** | Matchers: `is()`, `hasSize()` (used by MockMvc `jsonPath`) |
| **Mockito** | Mocking |
| **JSONassert** | Compare JSON |
| **JsonPath** | Query JSON: `$.name`, `$[0].id` |
| **Awaitility** | Test asynchronous code |

For web-layer slice tests in Spring Boot 4, add:
```gradle
testImplementation 'org.springframework.boot:spring-boot-starter-webmvc-test'     // @WebMvcTest, MockMvc
// testImplementation 'org.springframework.boot:spring-boot-starter-data-jpa-test' // @DataJpaTest
```

Run tests:
```powershell
.\gradlew test                                   # all tests
.\gradlew test --tests "*UserControllerTest"     # one class
.\gradlew test --tests "*UserServiceTest.findById*"
# report: build\reports\tests\test\index.html
```

---

## 2. Understand JUnit 5

### What is JUnit 5?
**JUnit** is the standard **testing framework for Java**. JUnit 5 (2017) was a complete rewrite of JUnit 4. **JUnit 6** (used by Spring Boot 4) keeps the same Jupiter programming model, with a Java 17 baseline. Everything below applies to both.

JUnit 5 = **three sub-projects**:
```
┌───────────────────────────────────────────────────────────┐
│                     JUnit Platform                         │  launches tests (IDE, Gradle, Maven)
├───────────────────────────────┬───────────────────────────┤
│        JUnit Jupiter          │      JUnit Vintage         │
│ new API: @Test, assertions,   │ runs old JUnit 3/4 tests   │
│ extensions (what you write)   │ (deprecated)               │
└───────────────────────────────┴───────────────────────────┘
```

| | JUnit 4 | JUnit 5/6 (Jupiter) |
|---|---|---|
| Package | `org.junit` | `org.junit.jupiter.api` |
| Setup per test | `@Before` | `@BeforeEach` |
| Setup once | `@BeforeClass` | `@BeforeAll` |
| Teardown | `@After` / `@AfterClass` | `@AfterEach` / `@AfterAll` |
| Ignore | `@Ignore` | `@Disabled` |
| Extensions | `@RunWith(...)` | `@ExtendWith(...)` |
| Expected exception | `@Test(expected = ...)` | `assertThrows(...)` |
| Class/method visibility | `public` required | package-private OK |

### Core annotations
| Annotation | Purpose |
|---|---|
| `@Test` | Marks a test method |
| `@BeforeEach` / `@AfterEach` | Run before/after **each** test |
| `@BeforeAll` / `@AfterAll` | Run **once** before/after all tests in the class (`static`) |
| `@DisplayName("…")` | Readable name in reports |
| `@Disabled("reason")` | Skip a test |
| `@Nested` | Group related tests in an inner class |
| `@Tag("slow")` | Categorize; filter in Gradle |
| `@ParameterizedTest` | Run the same test with different inputs |
| `@RepeatedTest(5)` | Repeat a test |
| `@Timeout(2)` | Fail if slower than 2 seconds |
| `@TempDir` | Inject a temporary directory |
| `@ExtendWith(...)` | Register an extension (Mockito, Spring) |
| `@TestMethodOrder` / `@Order` | Control order (avoid; tests should be independent) |

### Lifecycle
```java
class LifecycleTest {

    @BeforeAll
    static void beforeAll() { System.out.println("1. once before all"); }

    @BeforeEach
    void beforeEach() { System.out.println("2. before each test"); }

    @Test
    void testA() { System.out.println("3. test A"); }

    @Test
    void testB() { System.out.println("3. test B"); }

    @AfterEach
    void afterEach() { System.out.println("4. after each test"); }

    @AfterAll
    static void afterAll() { System.out.println("5. once after all"); }
}
```
```
1 → (2 → 3 A → 4) → (2 → 3 B → 4) → 5
```
JUnit creates a **new instance of the test class for every test method**, so fields are fresh for each test (`@TestInstance(Lifecycle.PER_CLASS)` changes this).

### Assertions (`org.junit.jupiter.api.Assertions`)
```java
import static org.junit.jupiter.api.Assertions.*;

assertEquals(5, calc.add(2, 3));
assertEquals(0.3, 0.1 + 0.2, 0.0001);                // with delta for doubles
assertNotEquals(0, result);
assertTrue(list.isEmpty());
assertFalse(user.isActive(), "user should be inactive");   // message on failure
assertNull(value);
assertNotNull(user);
assertSame(expected, actual);                        // same reference
assertArrayEquals(new int[]{1, 2}, arr);
assertIterableEquals(List.of(1, 2), list);

// Exceptions
IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
        () -> calc.divide(1, 0));
assertEquals("Cannot divide by zero", ex.getMessage());
assertDoesNotThrow(() -> calc.divide(4, 2));

// Group: reports ALL failures, not just the first
assertAll("user",
    () -> assertEquals("Alice", user.getName()),
    () -> assertEquals(25, user.getAge()));

// Timeout
assertTimeout(Duration.ofMillis(500), () -> service.slowMethod());
```

### AssertJ (fluent assertions, recommended)
More readable, with better failure messages and auto-completion:
```java
import static org.assertj.core.api.Assertions.*;

assertThat(result).isEqualTo(5);
assertThat(user.getName()).startsWith("Al").endsWith("ce").hasSize(5);
assertThat(users).hasSize(2)
                 .extracting(User::getName)
                 .containsExactly("Alice", "Bob");
assertThat(optional).isPresent().get().extracting(User::getAge).isEqualTo(25);
assertThatThrownBy(() -> calc.divide(1, 0))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("Cannot divide by zero");
assertThatExceptionOfType(UserNotFoundException.class)
        .isThrownBy(() -> service.findById(99L));
```

### Assumptions
Skip a test (not fail) when a condition isn't met:
```java
@Test
void onlyOnCi() {
    assumeTrue("true".equals(System.getenv("CI")));
    // runs only on CI
}
```
Conditional annotations: `@EnabledOnOs(OS.LINUX)`, `@DisabledOnOs(OS.WINDOWS)`, `@EnabledIfEnvironmentVariable(named = "CI", matches = "true")`, `@EnabledOnJre(JRE.JAVA_17)`.

### Parameterized tests
```java
@ParameterizedTest
@ValueSource(strings = {"alice@mail.com", "bob@gmail.com"})
void validEmails(String email) {
    assertTrue(validator.isValid(email));
}

@ParameterizedTest(name = "{0} + {1} = {2}")
@CsvSource({
    "1, 2, 3",
    "5, 5, 10",
    "-1, 1, 0"
})
void add(int a, int b, int expected) {
    assertEquals(expected, calc.add(a, b));
}

@ParameterizedTest
@NullAndEmptySource
@ValueSource(strings = {"  "})
void blankNames_areInvalid(String name) {
    assertFalse(validator.isValidName(name));
}

@ParameterizedTest
@EnumSource(Role.class)
void allRolesHaveDescription(Role role) {
    assertNotNull(role.getDescription());
}

@ParameterizedTest
@MethodSource("userProvider")
void usersAreValid(User user) { assertTrue(user.getAge() > 0); }

static Stream<User> userProvider() {
    return Stream.of(new User("Alice", 25), new User("Bob", 30));
}
```
Sources: `@ValueSource`, `@CsvSource`, `@CsvFileSource`, `@MethodSource`, `@EnumSource`, `@NullSource`, `@EmptySource`, `@ArgumentsSource`.

### Nested tests and display names
```java
@DisplayName("Calculator")
class CalculatorTest {

    Calculator calc = new Calculator();

    @Nested
    @DisplayName("divide()")
    class Divide {
        @Test
        @DisplayName("returns the quotient for valid numbers")
        void valid() { assertEquals(2, calc.divide(4, 2)); }

        @Test
        @DisplayName("throws when dividing by zero")
        void byZero() { assertThrows(ArithmeticException.class, () -> calc.divide(1, 0)); }
    }
}
```
Report:
```
Calculator
 └─ divide()
     ├─ ✔ returns the quotient for valid numbers
     └─ ✔ throws when dividing by zero
```

### Tags
```java
@Tag("slow")
@Test
void bigImport() { ... }
```
```gradle
tasks.named('test') {
    useJUnitPlatform {
        excludeTags 'slow'
    }
}
```

---

## 3. Understand Mockito

### What is mocking?
A **unit test** should test **one class in isolation**. But classes have **dependencies** (repositories, other services, HTTP clients). Real dependencies make tests **slow, fragile and hard to set up** (real DB, network…).

A **mock** is a **fake object** that replaces a real dependency. You decide what it returns, and you can check how it was called.

```
Real:   UserService ──► UserRepository ──► MySQL   (slow, needs DB)
Test:   UserService ──► mock(UserRepository)       (fast, controlled)
```

**Mockito** is the most popular mocking framework for Java (included in `spring-boot-starter-test`).

### Test doubles
| Type | Description |
|---|---|
| **Dummy** | Passed but never used |
| **Stub** | Returns predefined answers (`when(...).thenReturn(...)`) |
| **Mock** | Stub + records calls so you can **verify** interactions |
| **Spy** | Wraps a **real** object; real methods run unless stubbed |
| **Fake** | Simplified working implementation (e.g., in-memory repository) |

### Example class under test
```java
@Service
public class UserService {
    private final UserRepository userRepository;
    private final EmailService emailService;

    public UserService(UserRepository userRepository, EmailService emailService) {
        this.userRepository = userRepository;
        this.emailService = emailService;
    }

    public User findById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException(id));
    }

    public User register(User user) {
        if (userRepository.existsByEmail(user.getEmail())) {
            throw new IllegalArgumentException("Email already exists");
        }
        User saved = userRepository.save(user);
        emailService.sendWelcome(saved.getEmail());
        return saved;
    }
}
```

### Setup: `@ExtendWith(MockitoExtension.class)`, `@Mock`, `@InjectMocks`
```java
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)         // enables Mockito annotations (no Spring!)
class UserServiceTest {

    @Mock
    UserRepository userRepository;           // fake

    @Mock
    EmailService emailService;               // fake

    @InjectMocks
    UserService userService;                 // real object, mocks injected via constructor

    @Test
    void findById_returnsUser_whenExists() {
        // given
        User alice = new User(1L, "Alice", "alice@mail.com");
        when(userRepository.findById(1L)).thenReturn(Optional.of(alice));

        // when
        User result = userService.findById(1L);

        // then
        assertThat(result.getName()).isEqualTo("Alice");
        verify(userRepository).findById(1L);
    }

    @Test
    void findById_throws_whenMissing() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.findById(99L))
                .isInstanceOf(UserNotFoundException.class);
    }

    @Test
    void register_savesUserAndSendsEmail() {
        User input = new User(null, "Bob", "bob@mail.com");
        User saved = new User(2L, "Bob", "bob@mail.com");
        when(userRepository.existsByEmail("bob@mail.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenReturn(saved);

        User result = userService.register(input);

        assertThat(result.getId()).isEqualTo(2L);
        verify(emailService).sendWelcome("bob@mail.com");
    }

    @Test
    void register_throws_whenEmailExists() {
        User input = new User(null, "Bob", "bob@mail.com");
        when(userRepository.existsByEmail("bob@mail.com")).thenReturn(true);

        assertThatThrownBy(() -> userService.register(input))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Email already exists");

        verify(userRepository, never()).save(any());
        verifyNoInteractions(emailService);
    }
}
```
Without annotations: `UserRepository repo = mock(UserRepository.class);` and `new UserService(repo, email)`.

### Stubbing: defining behavior
```java
when(repo.findById(1L)).thenReturn(Optional.of(alice));     // return a value
when(repo.findById(-1L)).thenThrow(new IllegalArgumentException());   // throw
when(repo.count()).thenReturn(1L, 2L, 3L);                    // consecutive calls
when(repo.save(any(User.class))).thenAnswer(inv -> {          // dynamic answer
    User u = inv.getArgument(0);
    u.setId(10L);
    return u;
});
```
**Void methods** use the `do…().when()` form:
```java
doNothing().when(emailService).sendWelcome(anyString());
doThrow(new RuntimeException("SMTP down")).when(emailService).sendWelcome("x@mail.com");
```
Unstubbed methods return defaults: `null`, `0`, `false`, empty collections, `Optional.empty()`.

### Argument matchers
```java
when(repo.findById(anyLong())).thenReturn(Optional.of(alice));
when(repo.findByName(eq("Alice"))).thenReturn(List.of(alice));
when(repo.findByNameContaining(startsWith("Al"))).thenReturn(List.of(alice));
when(repo.save(argThat(u -> u.getEmail().endsWith("@mail.com")))).thenReturn(alice);
```
| Matcher | Matches |
|---|---|
| `any()`, `any(User.class)` | Anything / any of type |
| `anyString()`, `anyLong()`, `anyInt()`, `anyList()` | Any value of type (not null) |
| `eq(value)` | Equal value |
| `isNull()`, `notNull()` | null / not null |
| `startsWith()`, `endsWith()`, `contains()` | Strings |
| `argThat(lambda)` | Custom condition |

> ⚠️ If you use a matcher for **one** argument, use matchers for **all** arguments: `method(eq("a"), anyInt())`, not `method("a", anyInt())`.

### Verification: checking interactions
```java
verify(repo).save(any(User.class));              // called exactly once
verify(repo, times(2)).findById(1L);
verify(repo, never()).deleteById(anyLong());
verify(repo, atLeastOnce()).findAll();
verify(repo, atMost(3)).count();
verifyNoInteractions(emailService);              // never touched
verifyNoMoreInteractions(repo);                  // nothing else was called

InOrder inOrder = inOrder(repo, emailService);   // order of calls
inOrder.verify(repo).save(any());
inOrder.verify(emailService).sendWelcome(anyString());
```

### ArgumentCaptor: inspect what was passed
```java
@Captor
ArgumentCaptor<User> userCaptor;

@Test
void register_savesTrimmedName() {
    when(repo.save(any())).thenAnswer(inv -> inv.getArgument(0));

    userService.register(new User(null, "  Bob  ", "bob@mail.com"));

    verify(repo).save(userCaptor.capture());
    assertThat(userCaptor.getValue().getName()).isEqualTo("Bob");
}
```

### Spy
```java
@Spy
List<String> list = new ArrayList<>();

@Test
void spyExample() {
    list.add("a");                          // real method runs
    doReturn(100).when(list).size();        // stub one method (use doReturn with spies)
    assertThat(list.size()).isEqualTo(100);
    verify(list).add("a");
}
```

### BDD style (`BDDMockito`)
Reads like Given–When–Then:
```java
import static org.mockito.BDDMockito.*;

given(repo.findById(1L)).willReturn(Optional.of(alice));     // instead of when(...)
User result = userService.findById(1L);
then(repo).should().findById(1L);                             // instead of verify(...)
then(emailService).shouldHaveNoInteractions();
```

### Strict stubs
`MockitoExtension` uses **strict stubs**: if you stub something that is **never used**, the test fails with `UnnecessaryStubbingException`. This keeps tests clean. Use `lenient().when(...)` only when you really need to.

### What not to mock
- Value objects / DTOs / entities: just create them
- The class under test
- Types you don't own in complex ways (e.g., `RestClient` chains); wrap them in your own class, or use a test server (WireMock / `MockRestServiceServer`)
- Static and final methods are possible (`mockStatic`), but usually a design smell

---

## 4. Understand Spring MVC Testing

### Spring TestContext Framework
Spring's test support loads an **`ApplicationContext`** for tests, injects beans with `@Autowired`, manages transactions, and **caches the context** between test classes with the same configuration (so it's only started once).

### Choosing the right test type
| Annotation | Loads | Use for | Speed |
|---|---|---|---|
| *(none)* + `@ExtendWith(MockitoExtension.class)` | Nothing from Spring | Services, utilities (unit tests) | ⚡⚡⚡ |
| **`@WebMvcTest`** | Web layer only: controllers, `@ControllerAdvice`, filters, Jackson, validation | Controllers (request/response, status, JSON, validation) | ⚡⚡ |
| **`@DataJpaTest`** | JPA only: entities, repositories, embedded DB; each test rolled back | Repositories / custom queries | ⚡⚡ |
| `@JsonTest` | Jackson only | JSON serialization | ⚡⚡ |
| `@RestClientTest` | `RestClient`/`RestTemplate` + mock server | HTTP clients | ⚡⚡ |
| **`@SpringBootTest`** | **Full** application context | Integration tests | ⚡ |
| `@SpringBootTest(webEnvironment = RANDOM_PORT)` | Full context + **real server** on a random port | End-to-end HTTP tests | 🐢 |

```
                 @SpringBootTest  (everything)
   ┌──────────────────────────────────────────────────┐
   │  Controller   →   Service   →   Repository → DB   │
   └──────────────────────────────────────────────────┘
     @WebMvcTest                     @DataJpaTest
   ┌────────────┐                  ┌────────────────┐
   │ Controller │ + @MockitoBean   │ Repository→ DB │
   └────────────┘   Service        └────────────────┘
```

### MockMvc
**`MockMvc`** sends **simulated HTTP requests** to your controllers **without starting a real server**. The full Spring MVC pipeline runs (`DispatcherServlet`, request mapping, argument binding, validation, JSON conversion, exception handlers), but no network or Tomcat is involved.

```java
mockMvc.perform(get("/users/1").accept(MediaType.APPLICATION_JSON))   // request
       .andDo(print())                                                 // log request/response
       .andExpect(status().isOk())                                     // assertions
       .andExpect(content().contentType(MediaType.APPLICATION_JSON))
       .andExpect(jsonPath("$.name").value("Alice"));
```

Static imports:
```java
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;   // get, post, put, delete
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;    // status, jsonPath, content, header
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.*;    // print
```

Request builders:
```java
get("/users")
get("/users/{id}", 1)
get("/users").param("page", "0").param("size", "10")
post("/users").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Alice\"}")
put("/users/{id}", 1).contentType(MediaType.APPLICATION_JSON).content(json)
delete("/users/{id}", 1)
get("/users").header("Authorization", "Bearer token")
```

Result matchers:
| Matcher | Example |
|---|---|
| Status | `status().isOk()`, `isCreated()`, `isNoContent()`, `isBadRequest()`, `isNotFound()`, `is(418)` |
| JSON path | `jsonPath("$.name").value("Alice")`, `jsonPath("$", hasSize(2))`, `jsonPath("$[0].id").value(1)`, `jsonPath("$.email").doesNotExist()` |
| Content | `content().contentType(MediaType.APPLICATION_JSON)`, `content().json("{\"id\":1}")`, `content().string("ok")` |
| Header | `header().string("Location", "/users/1")`, `header().exists("Location")` |

JsonPath cheat sheet:
| Expression | Meaning |
|---|---|
| `$` | Root |
| `$.name` | Field `name` |
| `$.address.city` | Nested field |
| `$[0]` | First array element |
| `$[0].name` | Field of first element |
| `$.length()` / `hasSize(n)` | Array size |
| `$[*].name` | All names |

### `@WebMvcTest` + `@MockitoBean`
```java
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;   // Spring Boot 4 package
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@WebMvcTest(UserController.class)          // load only this controller
class UserControllerTest {

    @Autowired
    MockMvc mockMvc;                        // auto-configured

    @MockitoBean
    UserService userService;                // mock bean put into the Spring context

    @Test
    void getUser_returns200() throws Exception {
        given(userService.findById(1L)).willReturn(new User(1L, "Alice", "alice@mail.com"));

        mockMvc.perform(get("/users/1"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.name").value("Alice"));
    }
}
```

| | `@Mock` (Mockito) | `@MockitoBean` (Spring) |
|---|---|---|
| Used in | Plain unit tests (`MockitoExtension`) | Spring tests (`@WebMvcTest`, `@SpringBootTest`) |
| Effect | Creates a mock object | Creates a mock **and registers it as a bean** in the context (replacing the real one) |
| Package | `org.mockito` | `org.springframework.test.context.bean.override.mockito` |

> `@MockBean` / `@SpyBean` (Spring Boot) were **deprecated in 3.4 and removed in 4.0**. Use `@MockitoBean` / `@MockitoSpyBean`.

### MockMvcTester (AssertJ style, Spring Framework 6.2+)
A newer, fluent alternative to `MockMvc` (no checked exceptions, no static imports):
```java
@WebMvcTest(UserController.class)
class UserControllerAssertJTest {

    @Autowired
    MockMvcTester mvc;

    @MockitoBean
    UserService userService;

    @Test
    void getUser() {
        given(userService.findById(1L)).willReturn(new User(1L, "Alice", "alice@mail.com"));

        assertThat(mvc.get().uri("/users/1"))
                .hasStatusOk()
                .bodyJson().extractingPath("$.name").isEqualTo("Alice");
    }
}
```

### `@SpringBootTest` (integration tests)
Loads the **whole application**.

```java
@SpringBootTest                       // webEnvironment = MOCK (default): no real server
@AutoConfigureMockMvc                 // provides MockMvc for the full context
class UserIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired UserRepository userRepository;

    @Test
    void createAndFetchUser() throws Exception {
        mockMvc.perform(post("/users")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"name":"Alice","email":"alice@mail.com"}
                        """))
               .andExpect(status().isCreated());

        assertThat(userRepository.findByEmail("alice@mail.com")).isPresent();
    }
}
```

Real server on a random port:
```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class UserE2ETest {

    @LocalServerPort
    int port;

    @Test
    void getUsers() {
        String body = RestClient.create("http://localhost:" + port)
                .get().uri("/users")
                .retrieve()
                .body(String.class);
        assertThat(body).contains("Alice");
    }
}
```

| `webEnvironment` | Server | Use |
|---|---|---|
| `MOCK` (default) | No real server; use MockMvc | Integration tests |
| `RANDOM_PORT` | Real embedded server, random port | E2E HTTP tests |
| `DEFINED_PORT` | Real server on `server.port` | Rarely |
| `NONE` | No web environment | Non-web tests |

Useful extras:
- `@ActiveProfiles("test")` → loads `application-test.properties`
- `@TestPropertySource(properties = "feature.x=true")` / `@SpringBootTest(properties = "...")`
- `@Transactional` on a test → rolled back after each test
- **Testcontainers** (`@ServiceConnection`) → real MySQL in Docker for tests
- `@Sql("/data.sql")` → run SQL before a test

### `@DataJpaTest` (repository tests)
```java
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;   // Spring Boot 4 package

@DataJpaTest                                 // JPA beans only, embedded DB, rollback after each test
class UserRepositoryTest {

    @Autowired UserRepository userRepository;

    @Test
    void findByEmail_returnsUser() {
        userRepository.save(new User(null, "Alice", "alice@mail.com"));

        assertThat(userRepository.findByEmail("alice@mail.com"))
                .isPresent()
                .get().extracting(User::getName).isEqualTo("Alice");
    }
}
```
Needs `testImplementation 'org.springframework.boot:spring-boot-starter-data-jpa-test'` and an embedded DB (`testRuntimeOnly 'com.h2database:h2'`) or Testcontainers.

---

## 5. Understand Spring MVC RestController

### Spring MVC request flow
```
HTTP request
     │
     ▼
┌──────────────────┐   finds handler   ┌──────────────────┐
│ DispatcherServlet│ ────────────────► │ HandlerMapping   │
└────────┬─────────┘                   └──────────────────┘
         │ calls
         ▼
┌──────────────────┐  JSON ↔ Java (Jackson HttpMessageConverter)
│ @RestController  │  @RequestBody in, return value out
│   method         │
└────────┬─────────┘
         │ exception?
         ▼
┌──────────────────────┐
│ @RestControllerAdvice│ → error response (e.g., 404 JSON)
└──────────────────────┘
         │
         ▼
HTTP response (JSON)
```

### `@Controller` vs `@RestController`
| | `@Controller` | `@RestController` |
|---|---|---|
| Returns | View name (HTML template: Thymeleaf…) | **Data** written to response body (JSON) |
| Equals | – | `@Controller` + `@ResponseBody` |
| Use for | Server-rendered web pages | **REST APIs** / microservices |

### Mapping annotations
| Annotation | HTTP method | Typical use |
|---|---|---|
| `@RequestMapping("/users")` | Any (class-level base path) | Prefix for all methods |
| `@GetMapping` | GET | Read |
| `@PostMapping` | POST | Create |
| `@PutMapping` | PUT | Replace/update |
| `@PatchMapping` | PATCH | Partial update |
| `@DeleteMapping` | DELETE | Delete |

### Method parameters
| Annotation | Reads from | Example |
|---|---|---|
| `@PathVariable` | URL path `/users/{id}` | `@PathVariable Long id` |
| `@RequestParam` | Query string `?page=0` | `@RequestParam(defaultValue = "0") int page` |
| `@RequestBody` | JSON body → Java object | `@RequestBody CreateUserRequest req` |
| `@RequestHeader` | HTTP header | `@RequestHeader("Authorization") String token` |
| `@Valid` | Triggers Bean Validation | `@Valid @RequestBody CreateUserRequest req` |
| `@CookieValue` | Cookie | `@CookieValue("session") String s` |

### Responses: `ResponseEntity` and status codes
```java
return ResponseEntity.ok(user);                                   // 200 + body
return ResponseEntity.created(URI.create("/users/" + id)).body(user);   // 201 + Location
return ResponseEntity.noContent().build();                        // 204
return ResponseEntity.notFound().build();                         // 404
return ResponseEntity.status(HttpStatus.CONFLICT).body(error);    // 409
```
Or return the object directly and use `@ResponseStatus(HttpStatus.CREATED)`.

| Code | Meaning | When |
|---|---|---|
| 200 OK | Success | GET, PUT |
| 201 Created | Resource created | POST |
| 204 No Content | Success, no body | DELETE |
| 400 Bad Request | Invalid input / validation failed | POST/PUT with bad data |
| 401 / 403 | Not authenticated / not allowed | Security |
| 404 Not Found | Resource doesn't exist | GET/PUT/DELETE unknown id |
| 409 Conflict | Duplicate / state conflict | Email already exists |
| 500 Internal Server Error | Unexpected error | Bugs |

### Complete REST controller
DTOs with validation (needs `implementation 'org.springframework.boot:spring-boot-starter-validation'`):
```java
public record CreateUserRequest(
        @NotBlank @Size(max = 50) String name,
        @NotBlank @Email String email) {}

public record UserResponse(Long id, String name, String email) {}
```

Exception and global handler:
```java
public class UserNotFoundException extends RuntimeException {
    public UserNotFoundException(Long id) { super("User " + id + " not found"); }
}

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(UserNotFoundException.class)
    public ProblemDetail handleNotFound(UserNotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Validation failed");
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getFieldErrors()
          .forEach(e -> errors.put(e.getField(), e.getDefaultMessage()));
        pd.setProperty("errors", errors);
        return pd;
    }
}
```
`ProblemDetail` produces the standard RFC 9457 error JSON:
```json
{ "type": "about:blank", "title": "Not Found", "status": 404, "detail": "User 99 not found", "instance": "/users/99" }
```

Controller:
```java
@RestController
@RequestMapping("/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {   // constructor injection
        this.userService = userService;
    }

    @GetMapping
    public List<UserResponse> findAll() {
        return userService.findAll();
    }

    @GetMapping("/{id}")
    public UserResponse findById(@PathVariable Long id) {
        return userService.findById(id);                 // throws UserNotFoundException → 404
    }

    @PostMapping
    public ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest request) {
        UserResponse created = userService.create(request);
        return ResponseEntity.created(URI.create("/users/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    public UserResponse update(@PathVariable Long id, @Valid @RequestBody CreateUserRequest request) {
        return userService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        userService.delete(id);
    }
}
```

### Testing the RestController
```java
@WebMvcTest(UserController.class)
class UserControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean UserService userService;

    @Test
    void findAll_returnsList() throws Exception {
        given(userService.findAll()).willReturn(List.of(
                new UserResponse(1L, "Alice", "alice@mail.com"),
                new UserResponse(2L, "Bob", "bob@mail.com")));

        mockMvc.perform(get("/users"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$", hasSize(2)))
               .andExpect(jsonPath("$[0].name").value("Alice"))
               .andExpect(jsonPath("$[1].email").value("bob@mail.com"));
    }

    @Test
    void findById_returns404_whenMissing() throws Exception {
        given(userService.findById(99L)).willThrow(new UserNotFoundException(99L));

        mockMvc.perform(get("/users/{id}", 99))
               .andExpect(status().isNotFound())
               .andExpect(jsonPath("$.detail").value("User 99 not found"));
    }

    @Test
    void create_returns201_withLocation() throws Exception {
        given(userService.create(any())).willReturn(new UserResponse(3L, "Carol", "carol@mail.com"));

        mockMvc.perform(post("/users")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"name":"Carol","email":"carol@mail.com"}
                        """))
               .andExpect(status().isCreated())
               .andExpect(header().string("Location", "/users/3"))
               .andExpect(jsonPath("$.id").value(3));
    }

    @Test
    void create_returns400_whenInvalid() throws Exception {
        mockMvc.perform(post("/users")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"name":"","email":"not-an-email"}
                        """))
               .andExpect(status().isBadRequest())
               .andExpect(jsonPath("$.errors.name").exists())
               .andExpect(jsonPath("$.errors.email").exists());

        then(userService).shouldHaveNoInteractions();      // service never called
    }

    @Test
    void delete_returns204() throws Exception {
        mockMvc.perform(delete("/users/{id}", 1))
               .andExpect(status().isNoContent());

        then(userService).should().delete(1L);
    }
}
```

What each layer's test should check:
| Layer | Test type | Check |
|---|---|---|
| Controller | `@WebMvcTest` + `@MockitoBean` service | URL mapping, HTTP status, JSON shape, headers, validation, error handling |
| Service | Unit test + `@Mock` repository | Business rules, exceptions, calls to dependencies |
| Repository | `@DataJpaTest` | Custom queries, mappings |
| Whole app | `@SpringBootTest` | Everything wired together |

---

## 6. Testing in This Project

`user service/build.gradle`:
```gradle
dependencies {
    implementation 'org.springframework.boot:spring-boot-starter'
    implementation 'org.springframework.boot:spring-boot-starter-web'
    testImplementation 'org.springframework.boot:spring-boot-starter-test'
    testImplementation 'org.springframework.boot:spring-boot-starter-webmvc-test'
    testRuntimeOnly 'org.junit.platform:junit-platform-launcher'
}
```

Test: `user service/src/test/java/com/lsb/user_servicce/UserControllerTest.java`. It tests the existing `UserController` (`/`, `/users`, `/users/{id}`) with `@WebMvcTest` + `MockMvc`.

```powershell
cd "user service"
.\gradlew test
# report: user service\build\reports\tests\test\index.html
```

See also: [Spring-Data-JPA.md](Spring-Data-JPA.md) · [JPA-Hibernate.md](JPA-Hibernate.md)
