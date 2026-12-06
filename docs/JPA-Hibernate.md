# JPA / Hibernate

## Table of Contents
> 📚 **Topic 3 of 18** in [Topics (learning path)](../README.md#topics-learning-path) · ← Previous: [Gradle](Gradle.md) · Next: [Spring Data JPA](Spring-Data-JPA.md) →

- **Part 1**
  - [Object Relational Mapping](#object-relational-mapping)
    - [What is Object Relational Mapping?](#what-is-object-relational-mapping)
  - [JPA](#jpa)
    - [What is JPA?](#what-is-jpa)
    - [Brief History of JPA](#brief-history-of-jpa)
    - [Benefits of using JPA](#benefits-of-using-jpa)
    - [What is Hibernate?](#what-is-hibernate)
    - [Differences between JPA and Hibernate](#differences-between-jpa-and-hibernate)
  - [Entity](#entity)
    - [What is an Entity? (@Entity, @Id)](#what-is-an-entity)
    - [Primary Key Generation (@GeneratedValue)](#primary-key-generation)
    - [Column Definition (@Column)](#column-definition)
    - [Table Definition (@Table)](#table-definition)
- **Part 2**
  - [Entity States](#entity-states)
    - [Transient](#transient)
    - [Persistent](#persistent-managed)
    - [Detached](#detached)
    - [Removed](#removed)
  - [EntityManager](#entitymanager)
  - [@PersistenceContext](#persistencecontext)
  - [EntityManagerFactory](#entitymanagerfactory)
  - [@PersistenceUnit](#persistenceunit)
  - [Entity Lifecycle](#entity-lifecycle)
- **Part 3**
  - [Relational Mapping](#relational-mapping)
    - [@OneToOne](#onetoone)
    - [FetchType](#fetchtype)
    - [CascadeType](#cascadetype)
    - [Unidirectional Association](#unidirectional-association)
    - [Bidirectional Association](#bidirectional-association)
    - [Preventing Recursive Calls with Bidirectional Association](#preventing-recursive-calls-with-bidirectional-association)
    - [@ManyToOne](#manytoone)
    - [@OneToMany](#onetomany)
    - [Many-To-Many Extra Columns Relationship Mapping](#many-to-many-extra-columns-relationship-mapping)
    - [N+1 Query Problem](#n1-query-problem)
- [Setup in this project](#setup-in-this-project)

---

# Part 1

## Object Relational Mapping

### What is Object Relational Mapping?

**ORM (Object Relational Mapping)** is a technique that **maps Java objects to database tables** automatically, so you work with objects instead of writing SQL by hand.

| Java (object world) | Database (relational world) |
|---|---|
| Class | Table |
| Object (instance) | Row |
| Field | Column |
| Object reference (`user.getAddress()`) | Foreign key |
| `List<Order>` | One-to-many relationship |

```
   Java                                  Database
┌──────────────────┐                  ┌───────────────────────────┐
│ class User {     │                  │ users                     │
│   Long id;       │ ◄──── ORM ─────► │ id | name  | email        │
│   String name;   │                  │ 1  | Alice | a@mail.com   │
│   String email;  │                  │ 2  | Bob   | b@mail.com   │
│ }                │                  └───────────────────────────┘
└──────────────────┘
```

**Without ORM (plain JDBC)**, you write SQL and map every column by hand:
```java
String sql = "SELECT id, name, email FROM users WHERE id = ?";
try (Connection con = dataSource.getConnection();
     PreparedStatement ps = con.prepareStatement(sql)) {
    ps.setLong(1, id);
    ResultSet rs = ps.executeQuery();
    if (rs.next()) {
        User user = new User();
        user.setId(rs.getLong("id"));
        user.setName(rs.getString("name"));
        user.setEmail(rs.getString("email"));
        return user;
    }
}
```

**With ORM (JPA)**:
```java
User user = entityManager.find(User.class, id);
```

**The problem ORM solves: the "object-relational impedance mismatch".** Objects and tables are different:

| Concept | Objects | Tables |
|---|---|---|
| Identity | `==` / `equals()` | Primary key |
| Relationships | References, collections | Foreign keys, join tables |
| Inheritance | `extends` | Not supported directly |
| Navigation | `order.getUser().getName()` | `JOIN` |
| Data types | `LocalDate`, `enum`, `BigDecimal` | `DATE`, `VARCHAR`, `DECIMAL` |

ORM tools bridge this gap.

---

## JPA

### What is JPA?

**JPA (Jakarta Persistence API, formerly Java Persistence API)** is the **standard specification** for ORM in Java.

- It's a **specification**: a set of interfaces and annotations (`@Entity`, `@Id`, `EntityManager`…) and rules.
- It contains **no implementation**. You need a **provider** (implementation) such as **Hibernate**, EclipseLink or OpenJPA.
- Package: `jakarta.persistence.*` (old: `javax.persistence.*`)

```
     Your code
         │  uses
         ▼
  ┌──────────────┐
  │     JPA      │   (specification: interfaces + annotations)
  └──────┬───────┘
         │  implemented by
         ▼
  ┌──────────────┐
  │  Hibernate   │   (provider)
  └──────┬───────┘
         │  uses
         ▼
  ┌──────────────┐
  │     JDBC     │
  └──────┬───────┘
         ▼
     Database (MySQL, PostgreSQL…)
```

And in Spring Boot, **Spring Data JPA** sits on top:
```
Spring Data JPA (repositories) → JPA (spec) → Hibernate (impl) → JDBC → Database
```

### Brief History of JPA

| Year | Event |
|---|---|
| ~1999 | **EJB entity beans** (EJB 1.x/2.x): the Java EE persistence standard; heavy, complex, hard to test |
| 2001 | **Hibernate** created by Gavin King as a simpler, lightweight alternative with POJOs |
| 2006 | **JPA 1.0** (JSR 220, part of EJB 3.0 / Java EE 5), heavily inspired by Hibernate and TopLink |
| 2009 | **JPA 2.0** (JSR 317): Criteria API, `@ElementCollection`, orphan removal, validation |
| 2013 | **JPA 2.1** (JSR 338): attribute converters, stored procedures, entity graphs, schema generation |
| 2017 | **JPA 2.2**: Java 8 date/time (`LocalDate`), `Stream` results, repeatable annotations |
| 2019 | Java EE moves to the **Eclipse Foundation** as **Jakarta EE**; JPA renamed **Jakarta Persistence** |
| 2020 | **Jakarta Persistence 3.0**: package rename `javax.persistence` → `jakarta.persistence` |
| 2022 | **3.1**: `UUID` support, new JPQL functions. Spring Boot 3 / Hibernate 6 move to `jakarta.*` |
| 2024 | **3.2**: records as embeddables, more JPQL features. Implemented by **Hibernate 7** (used by Spring Boot 4) |

### Benefits of using JPA

| Benefit | Explanation |
|---|---|
| **Less boilerplate** | No manual JDBC, `ResultSet` mapping or connection handling |
| **Work with objects** | Think in Java classes and relationships, not tables and joins |
| **Database independence** | Same code for MySQL, PostgreSQL, Oracle; only the dialect/driver changes |
| **Standard API** | Switch providers (Hibernate ↔ EclipseLink) with little or no code change |
| **Automatic dirty checking** | Change a managed object's field and JPA updates the row automatically |
| **Relationships** | `@OneToMany`, `@ManyToOne`… handled for you |
| **Caching** | First-level cache (persistence context); optional second-level cache |
| **Lazy loading** | Load related data only when needed |
| **JPQL / Criteria API** | Object-oriented queries: `SELECT u FROM User u WHERE u.name = :name` |
| **Schema generation** | Create/update tables from entities (`ddl-auto`), good for development |
| **Transactions** | Integrates with `@Transactional` |
| **Spring Data JPA** | Repositories with zero implementation: `userRepository.findByEmail(...)` |

Drawbacks to know: a learning curve, hidden SQL (watch performance, e.g., **N+1**), and less control for complex queries (you can still use native SQL).

### What is Hibernate?

**Hibernate ORM** is the most popular **implementation (provider) of JPA**, and the **default in Spring Boot**.

- Open source, created in 2001 (Gavin King), now maintained by Red Hat / IBM
- Implements all of JPA **plus extra features** of its own
- Converts entity operations into SQL for the configured **dialect** (MySQL, PostgreSQL…)

Hibernate-specific extras (beyond JPA):

| Feature | Example |
|---|---|
| Native API | `Session`, `SessionFactory` |
| Extra annotations | `@CreationTimestamp`, `@UpdateTimestamp`, `@BatchSize`, `@Formula`, `@NaturalId`, `@SoftDelete` |
| HQL | Superset of JPQL |
| Second-level cache integration | Ehcache, Caffeine, Infinispan |
| Multi-tenancy, filters, envers (auditing) | `@Filter`, Hibernate Envers |
| Statistics / tuning | `hibernate.generate_statistics`, batch inserts |

### Differences between JPA and Hibernate

| | **JPA** | **Hibernate** |
|---|---|---|
| What it is | **Specification** (rules + interfaces) | **Implementation** (actual code / framework) |
| Can it run alone? | ❌ Needs a provider | ✅ Yes (it's a library) |
| Package | `jakarta.persistence` | `org.hibernate` |
| Main interface | `EntityManager` | `Session` (extends `EntityManager`) |
| Factory | `EntityManagerFactory` | `SessionFactory` |
| Query language | JPQL | HQL (superset of JPQL) |
| Features | Standard set | JPA + many extras |
| Portability | Portable across providers | Hibernate-specific features lock you in |
| Maintained by | Eclipse Foundation (Jakarta EE) | Red Hat / Hibernate team |

Analogy: **JPA is like the JDBC API, Hibernate is like the MySQL driver.** Or: JPA is the *interface* `List`, Hibernate is `ArrayList`.

> **Best practice:** code against **JPA** (`jakarta.persistence.*`) and use Hibernate-specific features only when needed.

```java
// From JPA to Hibernate when needed
Session session = entityManager.unwrap(Session.class);
```

---

## Entity

### What is an Entity?

An **entity** is a **Java class mapped to a database table**. Each **instance** represents **one row**.

Requirements:
- Annotated with **`@Entity`**
- Has a **primary key** marked with **`@Id`**
- Has a **public or protected no-argument constructor**
- Must **not be `final`** (and no `final` persistent fields/methods), so Hibernate can create proxies
- Top-level class (not an `enum` or interface)

```java
package com.lsb.user_servicce.entity;

import jakarta.persistence.*;

@Entity                       // ← this class is a JPA entity
public class User {

    @Id                       // ← primary key
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;      // → column "name"
    private String email;     // → column "email"

    protected User() {}       // required by JPA

    public User(String name, String email) {
        this.name = name;
        this.email = email;
    }

    // getters and setters
}
```
Generated table (by default, the table is named after the class: `user`):
```sql
CREATE TABLE user (
    id    BIGINT AUTO_INCREMENT PRIMARY KEY,
    name  VARCHAR(255),
    email VARCHAR(255)
);
```

#### @Entity
- Marks the class as an entity managed by JPA
- `@Entity(name = "AppUser")` changes the **entity name** used in JPQL (`SELECT u FROM AppUser u`), not the table name (use `@Table` for that)

#### @Id
- Marks the **primary key** field (required, exactly one, or a composite key with `@EmbeddedId` / `@IdClass`)
- Prefer wrapper types (`Long`, `Integer`, `UUID`) over primitives: `null` means "not saved yet"

### Primary Key Generation

#### @GeneratedValue
Tells JPA to **generate the primary key automatically**.

```java
@Id
@GeneratedValue(strategy = GenerationType.IDENTITY)
private Long id;
```

| Strategy | How it works | Databases | Notes |
|---|---|---|---|
| `IDENTITY` | Database auto-increment column | MySQL, PostgreSQL, SQL Server | Simple, common with MySQL. Disables JDBC batch inserts (ID known only after INSERT) |
| `SEQUENCE` | Database sequence object | PostgreSQL, Oracle, H2 | Best performance; supports batching and pre-allocation (`allocationSize`) |
| `TABLE` | Separate table simulates a sequence | Any | Slow (locks); rarely used |
| `AUTO` (default) | Provider picks a strategy | Any | Hibernate usually picks `SEQUENCE` (on MySQL it emulates a sequence with a table) |
| `UUID` | Generates a `java.util.UUID` | Any | JPA 3.1+; good for distributed systems |

`SEQUENCE` with a custom generator:
```java
@Id
@GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "user_seq")
@SequenceGenerator(name = "user_seq", sequenceName = "user_sequence", allocationSize = 50)
private Long id;
```

`UUID`:
```java
@Id
@GeneratedValue(strategy = GenerationType.UUID)
private UUID id;
```

> **With MySQL, use `IDENTITY`.** With PostgreSQL, prefer `SEQUENCE`.

### Column Definition

#### @Column
Customizes how a field maps to a column. Optional: without it, every field is mapped to a column with a default name.

```java
@Column(name = "email_address", nullable = false, unique = true, length = 100)
private String email;

@Column(precision = 10, scale = 2)                // DECIMAL(10,2)
private BigDecimal salary;

@Column(name = "created_at", updatable = false)   // never changed by UPDATE
private LocalDateTime createdAt;

@Column(columnDefinition = "TEXT")                // raw SQL type
private String bio;
```

| Attribute | Default | Meaning |
|---|---|---|
| `name` | field name (Spring converts `firstName` → `first_name`) | Column name |
| `nullable` | `true` | `NOT NULL` constraint |
| `unique` | `false` | `UNIQUE` constraint |
| `length` | `255` | `VARCHAR` length (strings only) |
| `precision` / `scale` | – | Total digits / decimal digits (`BigDecimal`) |
| `insertable` / `updatable` | `true` | Include column in INSERT / UPDATE |
| `columnDefinition` | – | Exact SQL type definition |

> `nullable`, `unique`, `length` only affect **schema generation** (DDL). For runtime validation use Bean Validation (`@NotNull`, `@Size`, `@Email`).

Other field-level annotations:

| Annotation | Purpose | Example |
|---|---|---|
| `@Transient` | Don't store this field | `@Transient private int age;` (calculated) |
| `@Enumerated` | Store an enum | `@Enumerated(EnumType.STRING) private Role role;` (always use `STRING`, not `ORDINAL`) |
| `@Lob` | Large object (BLOB/CLOB) | `@Lob private byte[] photo;` |
| `@Temporal` | Old `java.util.Date` types (not needed for `LocalDate`) | – |
| `@Embedded` / `@Embeddable` | Group fields into a value object | `Address` inside `User` |
| `@Version` | Optimistic locking | `@Version private Long version;` |

### Table Definition

#### @Table
Customizes the **table** an entity maps to. Optional: without it, the table name is the entity name.

```java
@Entity
@Table(
    name = "users",                                   // avoid "user": reserved in many DBs
    schema = "user_service",
    uniqueConstraints = @UniqueConstraint(name = "uk_users_email", columnNames = "email"),
    indexes = @Index(name = "idx_users_name", columnList = "name")
)
public class User { ... }
```

| Attribute | Meaning |
|---|---|
| `name` | Table name |
| `schema` / `catalog` | Database schema / catalog |
| `uniqueConstraints` | Multi-column unique constraints |
| `indexes` | Indexes to create (schema generation) |

> Tip: `user` and `order` are **reserved words** in many databases. Use `@Table(name = "users")`, `@Table(name = "orders")`.

#### Complete entity example
```java
@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String name;

    @Column(nullable = false, unique = true, length = 100)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role = Role.USER;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Transient
    private String displayName;

    protected User() {}
    // constructor, getters, setters
}
```

---

# Part 2

## Entity States

Every entity instance is in one of **four states**, depending on its relationship with the **persistence context** (the set of entities an `EntityManager` is currently managing).

```
                       new User()
                           │
                           ▼
                   ┌──────────────┐
                   │  TRANSIENT   │  (new, not tracked, no DB row)
                   └──────┬───────┘
                          │ persist()
                          ▼
  find() / JPQL    ┌──────────────┐    remove()     ┌──────────────┐
  ───────────────► │  PERSISTENT  │ ──────────────► │   REMOVED    │
                   │  (MANAGED)   │ ◄────────────── │              │
                   └──┬───────▲───┘    persist()    └──────┬───────┘
     detach() /       │       │ merge()                    │ commit / flush
     clear() /        │       │                            ▼
     close() /        ▼       │                      DELETE from DB
     tx ends    ┌──────────────┐
                │   DETACHED   │  (has DB row, no longer tracked)
                └──────────────┘
```

| State | In persistence context? | Has DB row? | Changes saved automatically? |
|---|---|---|---|
| **Transient** | ❌ | ❌ | ❌ |
| **Persistent (Managed)** | ✅ | ✅ (or will on flush) | ✅ (dirty checking) |
| **Detached** | ❌ | ✅ | ❌ (need `merge()`) |
| **Removed** | ✅ (scheduled for delete) | ✅ until flush | DELETE on flush |

### Transient
A **new object** created with `new`. JPA knows nothing about it. No ID (if generated), no row in the database.
```java
User user = new User("Alice", "alice@mail.com");   // TRANSIENT
```
If it's garbage-collected, nothing happens in the database.

### Persistent (Managed)
The entity is **tracked by the persistence context** and linked to a database row. Any change to its fields is **detected automatically** (*dirty checking*) and written to the database on **flush / commit**. No `save()` or `update()` call needed.
```java
@Transactional
public void example() {
    User user = new User("Alice", "alice@mail.com");
    entityManager.persist(user);         // TRANSIENT → PERSISTENT (INSERT on flush)

    User bob = entityManager.find(User.class, 2L);   // loaded → PERSISTENT
    bob.setName("Bobby");                // no save() call needed!
}                                        // commit → UPDATE users SET name='Bobby' WHERE id=2
```
The persistence context also acts as a **first-level cache**: calling `find(User.class, 2L)` twice in the same transaction runs only **one** SELECT.

### Detached
The entity **has a database row** but is **no longer tracked**, usually because the transaction/`EntityManager` ended. Changes are **not saved** unless you **`merge()`** it back.
```java
User user = userService.findById(1L);   // transaction ended → DETACHED
user.setName("Changed");                // NOT saved automatically

@Transactional
public User update(User detached) {
    return entityManager.merge(detached);  // copies state into a MANAGED instance → UPDATE
}
```
- `merge()` returns a **new managed instance**; the object you passed stays detached.
- Accessing an uninitialized **lazy** relationship on a detached entity throws **`LazyInitializationException`**.

Ways to detach: `em.detach(entity)`, `em.clear()`, `em.close()`, the transaction ends, or serialization (e.g., sent as JSON).

### Removed
The entity is **scheduled for deletion**. The `DELETE` SQL runs on flush/commit.
```java
@Transactional
public void delete(Long id) {
    User user = entityManager.find(User.class, id);   // PERSISTENT
    entityManager.remove(user);                        // → REMOVED
}                                                      // commit → DELETE FROM users WHERE id=?
```
Only **managed** entities can be removed. For a detached one: `em.remove(em.merge(user))`.

---

## EntityManager

**`EntityManager`** is the **main JPA interface** for working with entities. It manages the **persistence context** and provides CRUD and query methods.

| Method | Purpose | State change |
|---|---|---|
| `persist(entity)` | Insert a new entity | Transient → Persistent |
| `find(Class, id)` | Load by primary key (returns `null` if not found) | → Persistent |
| `getReference(Class, id)` | Lazy proxy, no SELECT until accessed | → Persistent (proxy) |
| `merge(entity)` | Copy a detached entity's state into a managed one | Detached → Persistent |
| `remove(entity)` | Delete | Persistent → Removed |
| `detach(entity)` | Stop tracking one entity | Persistent → Detached |
| `clear()` | Detach all entities | All → Detached |
| `contains(entity)` | Is it managed? | – |
| `refresh(entity)` | Reload state from DB, overwriting changes | – |
| `flush()` | Write pending changes to DB now (still in transaction) | – |
| `createQuery(jpql, Class)` | JPQL query | – |
| `createNativeQuery(sql, Class)` | Native SQL query | – |
| `getTransaction()` | Manual transaction (non-Spring) | – |
| `unwrap(Session.class)` | Access Hibernate's `Session` | – |

```java
@Repository
public class UserDao {

    @PersistenceContext
    private EntityManager em;

    @Transactional
    public User save(User user) {
        if (user.getId() == null) {
            em.persist(user);
            return user;
        }
        return em.merge(user);
    }

    public Optional<User> findById(Long id) {
        return Optional.ofNullable(em.find(User.class, id));
    }

    public List<User> findByName(String name) {
        return em.createQuery("SELECT u FROM User u WHERE u.name = :name", User.class)
                 .setParameter("name", name)
                 .getResultList();
    }

    @Transactional
    public void deleteById(Long id) {
        User user = em.find(User.class, id);
        if (user != null) em.remove(user);
    }
}
```

> `EntityManager` is **not thread-safe** and is meant to be short-lived (one per transaction/request). In Spring, the injected one is a thread-safe **proxy** that delegates to the right `EntityManager` for the current transaction.

**Spring Data JPA** wraps all of this. `JpaRepository.save()` calls `persist()` or `merge()` for you:
```java
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
}
```

## @PersistenceContext

**`@PersistenceContext`** injects an **`EntityManager`** bound to the current transaction.

```java
@PersistenceContext
private EntityManager entityManager;
```

| Attribute | Meaning |
|---|---|
| `unitName` | Which persistence unit (when there are several databases) |
| `type = PersistenceContextType.TRANSACTION` (default) | Context lives as long as the **transaction**; entities detach after commit |
| `type = PersistenceContextType.EXTENDED` | Context survives across transactions (stateful beans; rarely used in Spring) |

- In Spring, the injected `EntityManager` is a **shared, thread-safe proxy**: each transaction/thread gets its own real `EntityManager` behind it.
- In Spring Boot you can also use constructor injection: `public UserDao(EntityManager em)`. Spring provides the same proxy.

## EntityManagerFactory

**`EntityManagerFactory`** is the **factory that creates `EntityManager` instances**.

| | EntityManagerFactory | EntityManager |
|---|---|---|
| Count | **One per database** (persistence unit) | Many (one per transaction/request) |
| Lifetime | Whole application | Short |
| Cost to create | **Expensive** (reads mappings, builds metadata, connection pool) | Cheap |
| Thread-safe | ✅ | ❌ |

```
             ┌─────────────────────────┐
             │  EntityManagerFactory   │   (one, created at startup)
             └──────┬─────────┬────────┘
       createEntityManager()  │
              ▼               ▼
      ┌──────────────┐ ┌──────────────┐
      │EntityManager │ │EntityManager │   (one per transaction)
      │ persistence  │ │ persistence  │
      │   context    │ │   context    │
      └──────────────┘ └──────────────┘
```

Plain JPA (without Spring):
```java
EntityManagerFactory emf = Persistence.createEntityManagerFactory("my-unit");  // from persistence.xml
EntityManager em = emf.createEntityManager();
try {
    em.getTransaction().begin();
    em.persist(new User("Alice", "alice@mail.com"));
    em.getTransaction().commit();
} catch (Exception e) {
    em.getTransaction().rollback();
} finally {
    em.close();
}
emf.close();
```

In **Spring Boot** the factory is created automatically from `application.properties` (no `persistence.xml` needed). In Hibernate, its equivalent is `SessionFactory`.

## @PersistenceUnit

**`@PersistenceUnit`** injects the **`EntityManagerFactory`** (whereas `@PersistenceContext` injects an `EntityManager`).

```java
@Service
public class ReportService {

    @PersistenceUnit
    private EntityManagerFactory emf;

    public void generateReport() {
        try (EntityManager em = emf.createEntityManager()) {   // you manage it yourself
            em.getTransaction().begin();
            // ... heavy batch work
            em.getTransaction().commit();
        }
    }
}
```

| | `@PersistenceContext` | `@PersistenceUnit` |
|---|---|---|
| Injects | `EntityManager` | `EntityManagerFactory` |
| Transactions | Managed by Spring (`@Transactional`) | You manage them |
| Lifecycle | Managed by container | You create/close `EntityManager`s |
| Use | **Almost always** | Special cases: batch jobs, manual control, multiple tenants |

A **persistence unit** = a named configuration: which entities, which data source, which provider. Spring Boot creates one default unit automatically.

## Entity Lifecycle

### Lifecycle events and callbacks
JPA fires **events** at key points in an entity's lifecycle. You can run code on them with **callback annotations**:

| Annotation | When |
|---|---|
| `@PrePersist` | Before `persist()` (INSERT) |
| `@PostPersist` | After INSERT (ID now available) |
| `@PreUpdate` | Before UPDATE (only when something changed) |
| `@PostUpdate` | After UPDATE |
| `@PreRemove` | Before `remove()` (DELETE) |
| `@PostRemove` | After DELETE |
| `@PostLoad` | After an entity is loaded from the DB (or refreshed) |

```
 new ──persist()──► @PrePersist ──INSERT──► @PostPersist ──► MANAGED
                                                               │
                         find()/query ──► @PostLoad ──────────►│
                                                               │ field changed + flush
                                            @PreUpdate ──UPDATE──► @PostUpdate
                                                               │
                         remove() ──► @PreRemove ──DELETE──► @PostRemove
```

Inside the entity:
```java
@Entity
@Table(name = "users")
public class User {
    ...
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    @PostLoad
    protected void onLoad() {
        displayName = name + " <" + email + ">";
    }
}
```

In a separate **entity listener** (reusable across entities):
```java
public class AuditListener {
    @PrePersist
    public void beforeSave(Object entity) { System.out.println("Saving " + entity); }

    @PostRemove
    public void afterDelete(Object entity) { System.out.println("Deleted " + entity); }
}

@Entity
@EntityListeners(AuditListener.class)
public class User { ... }
```

Alternatives:
- Hibernate: `@CreationTimestamp`, `@UpdateTimestamp`
- Spring Data: `@CreatedDate`, `@LastModifiedDate`, `@CreatedBy` with `@EnableJpaAuditing` + `@EntityListeners(AuditingEntityListener.class)`

### Full lifecycle example
```java
@Transactional
public void lifecycle() {
    User u = new User("Alice", "a@mail.com");  // TRANSIENT
    em.persist(u);                             // PERSISTENT  (@PrePersist)
    em.flush();                                // INSERT      (@PostPersist)

    u.setName("Alicia");                       // dirty
    em.flush();                                // UPDATE      (@PreUpdate, @PostUpdate)

    em.detach(u);                              // DETACHED
    u.setName("Ignored");                      // not saved

    User managed = em.merge(u);                // PERSISTENT again (copy)
    em.remove(managed);                        // REMOVED     (@PreRemove)
}                                              // commit → DELETE (@PostRemove)
```

---

# Part 3

## Relational Mapping

Example domain used below:
```
User ──1:1── Profile
User ──1:N── Order          (Order ──N:1── User)
Student ──N:M── Course      (via Enrollment, with extra columns)
```

| Annotation | Relationship | Example | Default fetch |
|---|---|---|---|
| `@OneToOne` | 1 ↔ 1 | User ↔ Profile | **EAGER** |
| `@ManyToOne` | N → 1 | Order → User | **EAGER** |
| `@OneToMany` | 1 → N | User → Orders | **LAZY** |
| `@ManyToMany` | N ↔ M | Student ↔ Course | **LAZY** |

Rule to remember: **"to-One" = EAGER, "to-Many" = LAZY** by default.

### @OneToOne

One row in table A relates to **exactly one** row in table B.

```
users                         profiles
┌────┬───────┬────────────┐   ┌────┬──────────┬─────────┐
│ id │ name  │ profile_id │──►│ id │ phone    │ address │
├────┼───────┼────────────┤   ├────┼──────────┼─────────┤
│ 1  │ Alice │ 10         │   │ 10 │ 012-3456 │ Phnom P │
└────┴───────┴────────────┘   └────┴──────────┴─────────┘
```

```java
@Entity
@Table(name = "users")
public class User {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;

    @OneToOne(cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @JoinColumn(name = "profile_id", unique = true)    // FK column in users table
    private Profile profile;
}

@Entity
@Table(name = "profiles")
public class Profile {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String phone;
    private String address;
}
```

- **`@JoinColumn`** names the **foreign key column**. The entity with `@JoinColumn` is the **owning side** (its table holds the FK).
- `@OneToOne` attributes: `fetch`, `cascade`, `optional`, `mappedBy`, `orphanRemoval`.

Sharing the primary key (the profile's PK is also the FK to user) with `@MapsId`:
```java
@Entity
public class Profile {
    @Id
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @MapsId                       // profile.id = user.id
    @JoinColumn(name = "user_id")
    private User user;
}
```

### FetchType

**FetchType** decides **when** related data is loaded.

| FetchType | Behavior | SQL |
|---|---|---|
| **`EAGER`** | Load related entity **immediately**, together with the parent | JOIN or extra SELECT right away |
| **`LAZY`** | Load **only when accessed** (Hibernate returns a proxy) | Extra SELECT on first access |

```java
@ManyToOne(fetch = FetchType.LAZY)
private User user;
```

```java
Order order = orderRepository.findById(1L).get();
// LAZY: SELECT * FROM orders WHERE id=1           (user not loaded yet)
order.getUser().getName();
// LAZY: SELECT * FROM users WHERE id=?            (loaded now)
```

| | EAGER | LAZY |
|---|---|---|
| ✅ | Data always available; no `LazyInitializationException` | Loads only what you need; faster, less memory |
| ❌ | Loads data you may not need; can cause N+1 and huge queries | Access outside a transaction → `LazyInitializationException` |

> **Best practice: make every association `LAZY`** (including `@ManyToOne` and `@OneToOne`, which default to EAGER), then load what you need per query with `JOIN FETCH` or `@EntityGraph`.

`LazyInitializationException` happens when you access a lazy association **after** the persistence context is closed (detached entity):
```java
User user = userService.findById(1L);   // transaction finished
user.getOrders().size();                // 💥 LazyInitializationException
```
Fixes: access it inside `@Transactional`, use `JOIN FETCH` / `@EntityGraph`, or return DTOs. (Avoid `spring.jpa.open-in-view=true` and `enable_lazy_load_no_trans` as "fixes".)

### CascadeType

**Cascade** = when you perform an operation on the **parent**, apply it to the **children** automatically.

```java
@OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
private List<Order> orders = new ArrayList<>();
```

| CascadeType | Operation propagated |
|---|---|
| `PERSIST` | `persist(parent)` also persists new children |
| `MERGE` | `merge(parent)` also merges children |
| `REMOVE` | `remove(parent)` also deletes children |
| `REFRESH` | `refresh(parent)` also refreshes children |
| `DETACH` | `detach(parent)` also detaches children |
| `ALL` | All of the above |

```java
User user = new User("Alice");
user.addOrder(new Order("Laptop"));
user.addOrder(new Order("Mouse"));
userRepository.save(user);   // with PERSIST/ALL: inserts user AND both orders
```

**`orphanRemoval = true`**: when a child is **removed from the parent's collection**, it is **deleted** from the database.
```java
user.getOrders().remove(0);  // with orphanRemoval → DELETE FROM orders WHERE id=?
```

| | `CascadeType.REMOVE` | `orphanRemoval = true` |
|---|---|---|
| Deletes children when parent is deleted | ✅ | ✅ |
| Deletes child when removed from collection | ❌ | ✅ |

> Use cascade **from parent to child** (`@OneToMany`, `@OneToOne`) when the child's lifecycle depends on the parent. **Never** cascade `REMOVE` on `@ManyToOne` or `@ManyToMany`: deleting one order would delete the user, or deleting one student would delete shared courses.

### Unidirectional Association

Only **one side knows** about the relationship. You can navigate in **one direction**.

```java
@Entity
public class Order {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String product;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")       // FK in orders table
    private User user;                  // Order → User ✅
}

@Entity
public class User {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    // no orders field             User → Order ❌
}
```
```java
order.getUser();       // ✅
user.getOrders();      // ❌ doesn't exist; query instead:
orderRepository.findByUserId(userId);
```
- ✅ Simple, no sync problems, no recursion
- ❌ Can only navigate one way

> **Unidirectional `@ManyToOne` is the simplest and most efficient mapping.** Avoid **unidirectional `@OneToMany`** without `@JoinColumn`: Hibernate creates an extra join table and runs inefficient SQL.

### Bidirectional Association

**Both sides know** about each other. You can navigate **both ways**.

```java
@Entity
@Table(name = "users")
public class User {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Order> orders = new ArrayList<>();      // inverse side

    // helper methods keep BOTH sides in sync
    public void addOrder(Order order) {
        orders.add(order);
        order.setUser(this);
    }
    public void removeOrder(Order order) {
        orders.remove(order);
        order.setUser(null);
    }
}

@Entity
@Table(name = "orders")
public class Order {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String product;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")                         // owning side (has FK)
    private User user;
}
```

**Owning side vs inverse side:**

| | Owning side | Inverse side |
|---|---|---|
| Annotation | `@JoinColumn` (or `@JoinTable`) | `mappedBy = "fieldName"` |
| Holds the FK | ✅ | ❌ |
| Controls the DB | ✅ Changes here are saved | ❌ Changes here alone are **ignored** |
| In one-to-many | The `@ManyToOne` side (`Order.user`) | The `@OneToMany` side (`User.orders`) |

`mappedBy = "user"` means: "this relationship is already mapped by the `user` field in `Order`; don't create another FK or join table."

> ⚠️ Always keep **both sides in sync** (use `addOrder()`/`removeOrder()` helpers). Setting only `user.getOrders().add(order)` without `order.setUser(user)` saves **no FK**.

### Preventing Recursive Calls with Bidirectional Association

**Problem:** `User` has `orders`, each `Order` has `user`, which has `orders`… Serializing to JSON (Jackson), `toString()`, or `equals()/hashCode()` goes around in circles → **infinite recursion** → `StackOverflowError`.

```
User → orders → Order → user → User → orders → Order → user → ... 💥
```
```
com.fasterxml.jackson.databind.JsonMappingException: Infinite recursion (StackOverflowError)
```

#### Solution 1: `@JsonManagedReference` / `@JsonBackReference`
```java
public class User {
    @OneToMany(mappedBy = "user")
    @JsonManagedReference           // serialized normally (forward part)
    private List<Order> orders;
}

public class Order {
    @ManyToOne(fetch = FetchType.LAZY)
    @JsonBackReference              // NOT serialized (back part)
    private User user;
}
```
Output: `{"id":1,"name":"Alice","orders":[{"id":10,"product":"Laptop"}]}`

#### Solution 2: `@JsonIgnore`
```java
@ManyToOne(fetch = FetchType.LAZY)
@JsonIgnore
private User user;
```
Or `@JsonIgnoreProperties("orders")` on the `user` field to skip only the back-reference.

#### Solution 3: `@JsonIdentityInfo`
Serializes the object fully the first time, then only its ID:
```java
@JsonIdentityInfo(generator = ObjectIdGenerators.PropertyGenerator.class, property = "id")
public class User { ... }
```

#### Solution 4: Use DTOs (✅ best practice)
Don't return entities from controllers. Map them to **DTOs** that contain only what the client needs:
```java
public record OrderDto(Long id, String product) {}
public record UserDto(Long id, String name, List<OrderDto> orders) {}

public UserDto toDto(User u) {
    return new UserDto(u.getId(), u.getName(),
        u.getOrders().stream().map(o -> new OrderDto(o.getId(), o.getProduct())).toList());
}
```
- ✅ No recursion, no lazy-loading surprises, stable API, entities stay hidden

#### Also fix `toString()`, `equals()` and `hashCode()`
- Don't include association fields in `toString()`, `equals()` and `hashCode()`.
- With **Lombok**, avoid `@Data` on entities; use `@Getter @Setter` and exclude associations:
```java
@Getter @Setter
@ToString(exclude = "orders")          // or @ToString.Exclude on the field
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@Entity
public class User {
    @Id @EqualsAndHashCode.Include
    private Long id;
    ...
}
```

### @ManyToOne

**Many** rows in this table refer to **one** row in another table. It's the **most common** association, and it is always the **owning side** (its table holds the FK).

```
orders                                  users
┌────┬─────────┬─────────┐              ┌────┬───────┐
│ id │ product │ user_id │─────────────►│ id │ name  │
├────┼─────────┼─────────┤              ├────┼───────┤
│ 10 │ Laptop  │ 1       │              │ 1  │ Alice │
│ 11 │ Mouse   │ 1       │              │ 2  │ Bob   │
│ 12 │ Phone   │ 2       │              └────┴───────┘
└────┴─────────┴─────────┘
```

```java
@Entity
@Table(name = "orders")
public class Order {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)   // default is EAGER → override
    @JoinColumn(name = "user_id", nullable = false,
                foreignKey = @ForeignKey(name = "fk_orders_user"))
    private User user;
}
```

| Attribute | Meaning |
|---|---|
| `fetch` | Default `EAGER`; set `LAZY` |
| `optional` | `false` → relationship required (inner join, NOT NULL) |
| `cascade` | Usually **none** (child shouldn't control parent) |

Creating an order for an existing user without loading the user:
```java
User userRef = entityManager.getReference(User.class, 1L);   // proxy, no SELECT
order.setUser(userRef);                                       // or userRepository.getReferenceById(1L)
```

### @OneToMany

**One** row relates to **many** rows in another table. Usually the **inverse side** of a `@ManyToOne` (with `mappedBy`).

```java
@Entity
@Table(name = "users")
public class User {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<Order> orders = new ArrayList<>();   // always initialize collections

    public void addOrder(Order o) { orders.add(o); o.setUser(this); }
    public void removeOrder(Order o) { orders.remove(o); o.setUser(null); }
}
```

Three ways to map one-to-many:

| Mapping | Tables | SQL efficiency | Recommended |
|---|---|---|---|
| Bidirectional (`mappedBy` + `@ManyToOne`) | `users`, `orders(user_id)` | ✅ Best | ✅ |
| Unidirectional `@OneToMany` + `@JoinColumn` | `users`, `orders(user_id)` | ⚠️ Extra UPDATE statements to set FK | OK |
| Unidirectional `@OneToMany` (no `@JoinColumn`) | `users`, `orders`, **`users_orders`** join table | ❌ Worst | ❌ |

`List` vs `Set`:
- `Set` → no duplicates; requires good `equals()`/`hashCode()`; can fetch several `Set`s together
- `List` → keeps order; Hibernate throws `MultipleBagFetchException` if you `JOIN FETCH` two `List`s at once

> For **large** collections (thousands of children), don't map `@OneToMany` at all: query the children with paging instead (`orderRepository.findByUserId(id, pageable)`).

### Many-To-Many Extra Columns Relationship Mapping

#### Simple @ManyToMany (no extra columns)
```java
@Entity
public class Student {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;

    @ManyToMany
    @JoinTable(name = "student_course",
        joinColumns = @JoinColumn(name = "student_id"),
        inverseJoinColumns = @JoinColumn(name = "course_id"))
    private Set<Course> courses = new HashSet<>();
}

@Entity
public class Course {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String title;

    @ManyToMany(mappedBy = "courses")
    private Set<Student> students = new HashSet<>();
}
```
```
students            student_course              courses
┌────┬──────┐       ┌────────────┬───────────┐  ┌────┬────────┐
│ id │ name │◄──────│ student_id │ course_id │─►│ id │ title  │
└────┴──────┘       └────────────┴───────────┘  └────┴────────┘
```

**Problem:** the join table can only hold the two FKs. What if you need **extra data** about the relationship, such as **enrollment date** or **grade**? `@ManyToMany` can't map extra columns.

#### Solution: turn the join table into an entity
Replace `@ManyToMany` with **two `@OneToMany` / `@ManyToOne`** relationships through an **association entity** (`Enrollment`).

```
students          enrollments                                        courses
┌────┬──────┐     ┌────────────┬───────────┬─────────────┬───────┐   ┌────┬────────┐
│ id │ name │◄────│ student_id │ course_id │ enrolled_on │ grade │──►│ id │ title  │
├────┼──────┤     ├────────────┼───────────┼─────────────┼───────┤   ├────┼────────┤
│ 1  │ Sok  │     │ 1          │ 100       │ 2026-01-10  │ A     │   │100 │ Java   │
│ 2  │ Dara │     │ 1          │ 200       │ 2026-02-01  │ B     │   │200 │ Docker │
└────┴──────┘     │ 2          │ 100       │ 2026-01-15  │ null  │   └────┴────────┘
                  └────────────┴───────────┴─────────────┴───────┘
                     PK = (student_id, course_id)
```

**Option A: composite key (`@EmbeddedId` + `@MapsId`)**
```java
@Embeddable
public class EnrollmentId implements Serializable {
    private Long studentId;
    private Long courseId;

    protected EnrollmentId() {}
    public EnrollmentId(Long studentId, Long courseId) {
        this.studentId = studentId;
        this.courseId = courseId;
    }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof EnrollmentId that)) return false;
        return Objects.equals(studentId, that.studentId) && Objects.equals(courseId, that.courseId);
    }
    @Override public int hashCode() { return Objects.hash(studentId, courseId); }
}
```
```java
@Entity
@Table(name = "enrollments")
public class Enrollment {

    @EmbeddedId
    private EnrollmentId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("studentId")                 // fills id.studentId from student.id
    @JoinColumn(name = "student_id")
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("courseId")                  // fills id.courseId from course.id
    @JoinColumn(name = "course_id")
    private Course course;

    // ── extra columns ──
    @Column(name = "enrolled_on", nullable = false)
    private LocalDate enrolledOn;

    @Column(length = 2)
    private String grade;

    protected Enrollment() {}

    public Enrollment(Student student, Course course) {
        this.student = student;
        this.course = course;
        this.id = new EnrollmentId(student.getId(), course.getId());
        this.enrolledOn = LocalDate.now();
    }
    // getters / setters
}
```
```java
@Entity
@Table(name = "students")
public class Student {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;

    @OneToMany(mappedBy = "student", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<Enrollment> enrollments = new HashSet<>();

    public void enroll(Course course) {
        Enrollment e = new Enrollment(this, course);
        enrollments.add(e);
        course.getEnrollments().add(e);
    }

    public void drop(Course course) {
        enrollments.removeIf(e -> {
            if (e.getCourse().equals(course)) {
                course.getEnrollments().remove(e);
                return true;
            }
            return false;
        });
    }
}

@Entity
@Table(name = "courses")
public class Course {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String title;

    @OneToMany(mappedBy = "course")
    private Set<Enrollment> enrollments = new HashSet<>();
}
```

**Option B: surrogate key (simpler)**
Give the join entity its own `id` and add a unique constraint on the pair:
```java
@Entity
@Table(name = "enrollments",
       uniqueConstraints = @UniqueConstraint(columnNames = {"student_id", "course_id"}))
public class Enrollment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    private LocalDate enrolledOn;
    private String grade;
}
```

Usage:
```java
@Transactional
public void enroll(Long studentId, Long courseId) {
    Student s = studentRepository.findById(studentId).orElseThrow();
    Course c = courseRepository.findById(courseId).orElseThrow();
    s.enroll(c);                                         // cascade saves Enrollment
}

@Transactional
public void setGrade(Long studentId, Long courseId, String grade) {
    Enrollment e = enrollmentRepository.findById(new EnrollmentId(studentId, courseId)).orElseThrow();
    e.setGrade(grade);                                   // dirty checking → UPDATE
}
```

> Even without extra columns today, many teams prefer the **association entity** over `@ManyToMany`: it's easier to add columns later and gives better control over SQL.

### N+1 Query Problem

**What:** Loading a list of **N** parent entities runs **1** query, then accessing a lazy (or eager) association runs **one more query per parent**, so **N + 1** queries in total.

```java
List<User> users = userRepository.findAll();          // 1 query
for (User u : users) {
    System.out.println(u.getOrders().size());         // +1 query PER user
}
```
SQL log (100 users → 101 queries):
```sql
SELECT * FROM users;                          -- 1
SELECT * FROM orders WHERE user_id = 1;       -- +1
SELECT * FROM orders WHERE user_id = 2;       -- +1
SELECT * FROM orders WHERE user_id = 3;       -- +1
...                                           -- ×100
```
It also happens with **EAGER** `@ManyToOne` in JPQL queries: `SELECT o FROM Order o` loads orders, then one SELECT per distinct user.

**Why it's bad:** each query is a database round-trip. 1,000 users → 1,001 queries → very slow pages.

**How to detect:**
```properties
spring.jpa.show-sql=true
spring.jpa.properties.hibernate.format_sql=true
spring.jpa.properties.hibernate.generate_statistics=true
logging.level.org.hibernate.SQL=debug
```
Look for the same SELECT repeated with different IDs.

#### Solutions

**1. `JOIN FETCH` (JPQL)**: load parents and children in **one** query
```java
public interface UserRepository extends JpaRepository<User, Long> {
    @Query("SELECT DISTINCT u FROM User u LEFT JOIN FETCH u.orders")
    List<User> findAllWithOrders();
}
```
```sql
SELECT u.*, o.* FROM users u LEFT JOIN orders o ON o.user_id = u.id;   -- 1 query
```

**2. `@EntityGraph`**: same result, declared with annotations
```java
@EntityGraph(attributePaths = {"orders"})
List<User> findAll();

@EntityGraph(attributePaths = {"user"})
List<Order> findByProductContaining(String text);
```

**3. Batch fetching**: load children for many parents at once with `IN (...)`
```properties
spring.jpa.properties.hibernate.default_batch_fetch_size=50
```
or per association:
```java
@OneToMany(mappedBy = "user")
@BatchSize(size = 50)
private List<Order> orders;
```
```sql
SELECT * FROM users;                                          -- 1
SELECT * FROM orders WHERE user_id IN (1,2,3,...,50);         -- 1
SELECT * FROM orders WHERE user_id IN (51,...,100);           -- 1   → 3 queries, not 101
```
Works well with **paging**, where `JOIN FETCH` on collections is problematic.

**4. DTO projections**: select only the needed columns
```java
public record UserOrderCount(String name, long orderCount) {}

@Query("SELECT new com.lsb.user_servicce.dto.UserOrderCount(u.name, COUNT(o)) " +
       "FROM User u LEFT JOIN u.orders o GROUP BY u.name")
List<UserOrderCount> findOrderCounts();
```

| Solution | Queries | Best for | Caveats |
|---|---|---|---|
| `JOIN FETCH` | 1 | Small/medium result, need full entities | Paging with collection fetch is done in memory (warning `HHH90003004`); can't fetch two `List`s |
| `@EntityGraph` | 1 | Same, without writing JPQL | Same as JOIN FETCH |
| Batch fetching | 1 + N/batch | Paging, many associations | Not a single query |
| DTO projection | 1 | Read-only views, reports | No managed entities |

> ⚠️ Switching to `FetchType.EAGER` does **not** fix N+1. It usually makes it worse because the extra queries then run every time.

---

## Setup in this project

To add JPA to `user service`:

`build.gradle`:
```gradle
dependencies {
    implementation 'org.springframework.boot:spring-boot-starter-web'
    implementation 'org.springframework.boot:spring-boot-starter-data-jpa'   // JPA + Hibernate
    runtimeOnly 'com.mysql:mysql-connector-j'                                // MySQL driver
    // runtimeOnly 'com.h2database:h2'                                       // or in-memory DB for learning
}
```

`application.properties`:
```properties
spring.datasource.url=jdbc:mysql://localhost:3306/userdb
spring.datasource.username=root
spring.datasource.password=root

spring.jpa.hibernate.ddl-auto=update          # none | validate | update | create | create-drop
spring.jpa.show-sql=true
spring.jpa.properties.hibernate.format_sql=true
spring.jpa.open-in-view=false
```

| `ddl-auto` | Behavior | Use |
|---|---|---|
| `none` | Do nothing | Production (use Flyway/Liquibase) |
| `validate` | Check that the schema matches the entities | Production |
| `update` | Add missing tables/columns (never drops) | Development |
| `create` | Drop and recreate on startup | Testing |
| `create-drop` | Create on startup, drop on shutdown | Tests (H2 default) |

`docker-compose.yml` (MySQL service with a volume):
```yaml
  mysql:
    image: mysql:8.0
    environment:
      MYSQL_ROOT_PASSWORD: root
      MYSQL_DATABASE: userdb
    volumes:
      - mysql-data:/var/lib/mysql
    networks: [backend]

  user-service:
    environment:
      SPRING_DATASOURCE_URL: jdbc:mysql://mysql:3306/userdb
    depends_on: [mysql]

volumes:
  mysql-data:
```

See also: [Microservices.md](Microservices.md) · [Docker.md](Docker.md) · [Docker-Compose.md](Docker-Compose.md) · [Gradle.md](Gradle.md)
