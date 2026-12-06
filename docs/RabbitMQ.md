# RabbitMQ

## Table of Contents
> 📚 **Topic 14 of 18** in [Topics (learning path)](../README.md#topics-learning-path) · ← Previous: [Message Broker](Message-Broker.md) · Next: [Apache Kafka](Kafka.md) →

1. [What is RabbitMQ?](#1-what-is-rabbitmq)
2. [What is AMQP?](#2-what-is-amqp)
3. [Four Exchange Types of AMQP](#3-four-exchange-types-of-amqp)
4. [Deploying RabbitMQ with Docker Compose](#4-deploying-rabbitmq-with-docker-compose)
5. [Spring Boot Configuration with RabbitMQ](#5-spring-boot-configuration-with-rabbitmq)
6. [Creating a Publisher in RabbitMQ](#6-creating-a-publisher-in-rabbitmq)
7. [Subscribing to RabbitMQ](#7-subscribing-to-rabbitmq)
8. [RabbitMQ in This Project](#8-rabbitmq-in-this-project)

> **Versions (Spring Boot 4.2):**
> - Broker: RabbitMQ **4.3** (`rabbitmq:4.3-management` image).
> - Spring: `spring-boot-starter-amqp`, which brings Spring AMQP **4.2**.
> - JSON converter: use **`JacksonJsonMessageConverter`** (Jackson 3). The older `Jackson2JsonMessageConverter` is deprecated.
>
> For the general ideas (sync vs. async, queues vs. pub/sub, choosing a broker), see [Message-Broker.md](Message-Broker.md).

---

## 1. What is RabbitMQ?

**RabbitMQ** is an open-source **message broker**. Applications send messages to it, it stores them safely, and it delivers them to the applications that should receive them.

| Fact | Detail |
|---|---|
| Written in | **Erlang/OTP**, a platform built for telecom systems that must stay up |
| Main protocol | **AMQP 0-9-1**; also AMQP 1.0 (native since 4.0), MQTT, STOMP and RabbitMQ Streams |
| License | Open source (MPL 2.0), maintained by Broadcom (VMware Tanzu) |
| Current version | **4.x**. Classic mirrored queues were removed; **quorum queues** are now used for replication |
| Clients | Java, Spring, .NET, Python, Node.js, Go, Ruby, PHP and many more |
| UI | **Management plugin**: a web UI and HTTP API on port 15672 |

**How it works:** a message goes from a producer to an exchange, which routes it to queues, which deliver it to consumers.
```
┌──────────┐ publish  ┌─────────────────────── RabbitMQ broker ───────────────────────┐ consume ┌──────────┐
│ Producer │ ───────► │  [ Exchange ] ──binding (routing key)──► [ Queue ] ──────────►│ ──────► │ Consumer │
└──────────┘          │                                         [ Queue ] ──────────► │ ──────► │ Consumer │
                      └───────────────────────────────────────────────────────────────┘         └──────────┘
```
A producer **never sends directly to a queue**. It always publishes to an **exchange**, and the exchange decides which queue(s) get the message.

**Main features:**
| Feature | Meaning |
|---|---|
| Flexible routing | Four exchange types plus bindings with patterns |
| Reliability | Durable queues, persistent messages, consumer **acks**, publisher **confirms** |
| Dead letter exchanges | Failed, rejected or expired messages are moved aside instead of lost |
| TTL, max length, priority | Limits and ordering you can set per queue or per message |
| Clustering + quorum queues | Copies of the data on several nodes for high availability |
| Streams | Append-only log you can replay (similar to Kafka) |
| Management UI | See queues, rates and connections; publish test messages by hand |

**Common uses:** background jobs, sending emails or notifications, passing commands between microservices, RPC over a broker, and spreading work across many workers.

---

## 2. What is AMQP?

**AMQP (Advanced Message Queuing Protocol)** is an **open standard wire protocol** for messaging. It defines exactly **how bytes go over the network** between a client and a broker. Because of that, any AMQP client (Java, Python, Go…) can talk to any AMQP broker.

> Compare with **JMS**: JMS is a **Java API** (an interface). AMQP is a **network protocol**, so it works across languages.

| Version | Notes |
|---|---|
| **AMQP 0-9-1** | Defines the broker model: **exchanges, queues and bindings**. This is RabbitMQ's classic protocol and what Spring AMQP uses |
| **AMQP 1.0** | OASIS/ISO standard. A different, more general protocol with no exchange model built in. Supported natively by RabbitMQ 4, Artemis, Azure Service Bus and Qpid |

### The AMQP 0-9-1 model
```
           Connection (one TCP connection per app)
          ┌──────────────────────────────────────────────────┐
 App ════ │  Channel 1  │  Channel 2  │  Channel 3  ...      │ ════ Broker
          └──────────────────────────────────────────────────┘
                 lightweight virtual connections inside one TCP connection

Broker:   Virtual host "/"
            ├── Exchanges ── Bindings ──► Queues
            └── users / permissions
```

| Concept | Meaning |
|---|---|
| **Connection** | Long-lived TCP connection between the app and the broker (port **5672**, or 5671 with TLS) |
| **Channel** | Lightweight virtual connection inside a connection; almost every operation happens on a channel |
| **Virtual host (vhost)** | Isolated namespace (like a database schema) with its own exchanges, queues and permissions; default is `/` |
| **Exchange** | Receives messages from producers and routes them |
| **Queue** | Stores messages until a consumer takes them |
| **Binding** | Rule that links an exchange to a queue, usually with a **binding key** |
| **Routing key** | Label the producer sets on each message; the exchange compares it with binding keys |
| **Message** | **Properties** (content-type, delivery-mode, headers, correlation-id, reply-to, expiration, priority…) plus a **body** (bytes, e.g. JSON) |

### Message flow and reliability
```
Producer ─(1) publish──► Exchange ─(2) route──► Queue ─(3) deliver──► Consumer
    ▲                                                                    │
    └─(confirm) broker has stored it          (4) ack: broker deletes it ┘
```
| Mechanism | Purpose |
|---|---|
| **Durable** queue/exchange | Still exists after the broker restarts |
| **Persistent** message (`delivery-mode=2`) | Written to disk |
| **Publisher confirm** | Broker tells the producer "I've stored it" |
| **Mandatory flag + return** | Broker sends the message back if no queue matched |
| **Consumer ack / nack / reject** | Consumer says "done" (delete it) or "failed" (requeue it or dead-letter it) |
| **Prefetch (QoS)** | Maximum number of unacked messages a consumer holds at once |

---

## 3. Four Exchange Types of AMQP

| Type | Routes by | Pattern |
|---|---|---|
| **Direct** | Routing key **equals** binding key | Point-to-point, sending to a specific target |
| **Fanout** | **Ignores** the key; copies to **all** bound queues | Pub/sub broadcast |
| **Topic** | Routing key **matches a pattern** (`*`, `#`) | Pub/sub with filtering |
| **Headers** | Message **headers** match binding arguments | Routing on several attributes |

### 1) Direct exchange
The message goes to queues whose **binding key exactly equals** the routing key.
```
                           binding "pdf"   ┌────────────┐
 routing key "pdf"   ┌────────────────────►│ pdf.queue  │──► pdf worker
 ───────────────────►│  DIRECT  │          └────────────┘
                     │ exchange │ binding "image" ┌─────────────┐
                     └──────────┴────────────────►│ image.queue │──► image worker
```
- Several queues can use the same binding key; each of them gets a copy.
- **Default exchange** (`""`): a built-in direct exchange that every queue is bound to automatically, using **its own name** as the key. That's why `convertAndSend("my-queue", msg)` lands in `my-queue`.

### 2) Fanout exchange
**Broadcasts** every message to **all** bound queues. The routing key is ignored.
```
                     ┌──────────┐ ──► [email.queue]     ──► email-service
 "UserCreated" ────► │  FANOUT  │ ──► [analytics.queue] ──► analytics-service
                     └──────────┘ ──► [audit.queue]     ──► audit-service
```
Use it for events that **every** subscriber needs, such as cache invalidation or `UserCreated`.

### 3) Topic exchange
Routing keys are **dot-separated words** (`order.created.eu`). Binding keys can use wildcards:
- `*` matches **exactly one** word
- `#` matches **zero or more** words

```
 routing key                 binding "order.created.*"   binding "order.#"   binding "*.*.eu"
 order.created.eu                    ✅                         ✅                  ✅
 order.created.us                    ✅                         ✅                  ❌
 order.cancelled.eu                  ❌                         ✅                  ✅
 order                               ❌                         ✅ (# = zero words)  ❌
```
```
                    ┌─"order.created.*"──► [new-orders.queue]
 "order.created.eu"─► TOPIC ─"order.#"─────────► [order-audit.queue]
                    └─"*.*.eu"───────────► [eu-orders.queue]
```
A topic exchange acts like **direct** when you bind with exact keys, and like **fanout** when you bind with `#`. It is the most flexible type and the most common choice for events.

### 4) Headers exchange
Routes on **message headers** instead of the routing key. The binding sets `x-match`:
- `x-match = all`: **every** listed header must match (AND)
- `x-match = any`: **at least one** must match (OR)

```
 headers {format: pdf, type: report}
            │
            ▼            binding {x-match: all, format: pdf, type: report} ──► [pdf-report.queue] ✅
       ┌─────────┐       binding {x-match: any, format: zip, type: report} ──► [archive.queue]    ✅
       │ HEADERS │       binding {x-match: all, format: zip}               ──► [zip.queue]        ❌
       └─────────┘
```
Use it when routing depends on several attributes that don't fit neatly into one key. It's used less often and is slightly slower.

### Declaring them in Spring
```java
@Bean DirectExchange  directExchange()  { return new DirectExchange("docs.direct"); }
@Bean FanoutExchange  fanoutExchange()  { return new FanoutExchange("user.fanout"); }
@Bean TopicExchange   topicExchange()   { return new TopicExchange("order.topic"); }
@Bean HeadersExchange headersExchange() { return new HeadersExchange("docs.headers"); }

@Bean Binding pdfBinding(Queue pdfQueue, DirectExchange directExchange) {
    return BindingBuilder.bind(pdfQueue).to(directExchange).with("pdf");
}
@Bean Binding emailBinding(Queue emailQueue, FanoutExchange fanoutExchange) {
    return BindingBuilder.bind(emailQueue).to(fanoutExchange);                    // no key
}
@Bean Binding euBinding(Queue euQueue, TopicExchange topicExchange) {
    return BindingBuilder.bind(euQueue).to(topicExchange).with("*.*.eu");
}
@Bean Binding reportBinding(Queue reportQueue, HeadersExchange headersExchange) {
    return BindingBuilder.bind(reportQueue).to(headersExchange)
            .whereAll(Map.of("format", "pdf", "type", "report")).match();       // x-match=all
}
```

---

## 4. Deploying RabbitMQ with Docker Compose

Use an image tag ending in **`-management`**: it includes the web UI.

```yaml
services:
  rabbitmq:
    image: rabbitmq:4.3-management
    container_name: rabbitmq
    hostname: rabbitmq                  # RabbitMQ stores its data under the node name (rabbit@<hostname>), so keep it fixed
    ports:
      - "5672:5672"                     # AMQP (applications)
      - "15672:15672"                   # Management UI / HTTP API
    environment:
      RABBITMQ_DEFAULT_USER: admin
      RABBITMQ_DEFAULT_PASS: admin123
      RABBITMQ_DEFAULT_VHOST: /
    volumes:
      - rabbitmq-data:/var/lib/rabbitmq # keeps queues and messages after restarts
    healthcheck:
      test: ["CMD", "rabbitmq-diagnostics", "-q", "ping"]
      interval: 10s
      timeout: 5s
      retries: 5
    networks:
      - backend

  user-service:
    # ...
    environment:
      SPRING_RABBITMQ_HOST: rabbitmq    # service name on the Docker network
      SPRING_RABBITMQ_USERNAME: admin
      SPRING_RABBITMQ_PASSWORD: admin123
    depends_on:
      rabbitmq:
        condition: service_healthy      # wait until the broker is ready
    networks:
      - backend

volumes:
  rabbitmq-data:

networks:
  backend:
    driver: bridge
```

| Port | Use |
|---|---|
| **5672** | AMQP: Spring apps connect here |
| **15672** | Management UI: http://localhost:15672 |
| 5671 | AMQP over TLS |
| 15692 | Prometheus metrics (`rabbitmq_prometheus` plugin) |
| 1883 / 61613 | MQTT / STOMP (when those plugins are enabled) |

**Commands:**
```powershell
docker compose up -d rabbitmq
docker compose ps                                   # wait for (healthy)
docker logs -f rabbitmq

docker exec rabbitmq rabbitmq-diagnostics status
docker exec rabbitmq rabbitmqctl list_queues name messages consumers
docker exec rabbitmq rabbitmqctl list_exchanges name type
docker exec rabbitmq rabbitmqctl list_bindings
docker exec rabbitmq rabbitmq-plugins list
```

**Management UI** (http://localhost:15672, log in as admin / admin123):
| Tab | What you see |
|---|---|
| Overview | Message rates, nodes, ports |
| Connections / Channels | Which apps are connected |
| Exchanges | Every exchange and its bindings; **publish a test message** |
| Queues | Ready/unacked counts, consumers; **Get messages** to look at one, **Purge** to empty |
| Admin | Users, vhosts, policies |

**Optional: load definitions at startup.** Create users, queues and exchanges from a file:
```yaml
    volumes:
      - ./rabbitmq/definitions.json:/etc/rabbitmq/definitions.json:ro
      - ./rabbitmq/rabbitmq.conf:/etc/rabbitmq/conf.d/20-definitions.conf:ro
```
```ini
# rabbitmq/rabbitmq.conf
load_definitions = /etc/rabbitmq/definitions.json
```
You can export the definitions file from the UI (Overview → Export definitions). In Spring apps you usually don't need it, because `@Bean` declarations create queues and exchanges automatically (see below).

> ⚠️ `guest`/`guest` only works from **localhost**. For other containers, set `RABBITMQ_DEFAULT_USER`/`PASS` as shown above. Don't commit real passwords; use an `.env` file or secrets.

---

## 5. Spring Boot Configuration with RabbitMQ

### Dependency
```gradle
dependencies {
    implementation 'org.springframework.boot:spring-boot-starter-amqp'
    testImplementation 'org.springframework.boot:spring-boot-starter-amqp-test'   // optional: @RabbitListenerTest, test harness
}
```
The starter brings Spring AMQP and Spring Rabbit (`RabbitTemplate`, `@RabbitListener`, `RabbitAdmin`), plus the RabbitMQ Java client.

### What Spring Boot auto-configures
| Bean | Role |
|---|---|
| `CachingConnectionFactory` | One shared connection with cached channels |
| `RabbitTemplate` | Sends and receives messages |
| `AmqpAdmin` (`RabbitAdmin`) | **Declares** every `Queue`, `Exchange` and `Binding` bean on the broker when the app connects |
| `SimpleRabbitListenerContainerFactory` | Runs the `@RabbitListener` methods |
| Health indicator | `/actuator/health` shows `rabbit: UP` |
| `MessageConverter` | If you define one as a bean, it's used by both the template and the listeners |

### application.yml
```yaml
spring:
  application:
    name: user-service
  rabbitmq:
    host: ${SPRING_RABBITMQ_HOST:localhost}
    port: 5672
    username: ${SPRING_RABBITMQ_USERNAME:admin}
    password: ${SPRING_RABBITMQ_PASSWORD:admin123}
    virtual-host: /
    # Producer reliability
    publisher-confirm-type: correlated     # broker confirms each message (ConfirmCallback)
    publisher-returns: true                # get unroutable messages back (ReturnsCallback)
    template:
      mandatory: true                      # required for returns to work
      retry:
        enabled: true                      # retry connecting/sending if the broker is briefly down
        max-attempts: 3
    # Consumer
    listener:
      simple:
        acknowledge-mode: auto             # ack on success, nack on exception
        prefetch: 10
        concurrency: 1
        max-concurrency: 5
        default-requeue-rejected: false    # failed messages go to the DLQ instead of looping forever
        retry:
          enabled: true
          max-attempts: 3
          initial-interval: 1s
          multiplier: 2
```
You can also connect with a URI: `spring.rabbitmq.addresses: amqp://admin:admin123@rabbitmq:5672/`.

### Topology and converter configuration
Keep the names in one place so the publisher and the subscriber use the same ones:
```java
package com.lsb.user_servicce.messaging;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String USER_EXCHANGE   = "user.exchange";
    public static final String USER_CREATED_RK = "user.created";
    public static final String EMAIL_QUEUE     = "notification.user-created";
    public static final String DLX             = "user.exchange.dlx";
    public static final String EMAIL_DLQ       = EMAIL_QUEUE + ".dlq";

    @Bean
    TopicExchange userExchange() {
        return ExchangeBuilder.topicExchange(USER_EXCHANGE).durable(true).build();
    }

    @Bean
    Queue emailQueue() {
        return QueueBuilder.durable(EMAIL_QUEUE)
                .quorum()                              // replicated queue type, recommended in 4.x
                .deadLetterExchange(DLX)               // failed messages go here
                .deadLetterRoutingKey(EMAIL_DLQ)
                .build();
    }

    @Bean
    Binding emailBinding() {
        return BindingBuilder.bind(emailQueue()).to(userExchange()).with("user.*");
    }

    // ---- dead letter setup ----
    @Bean DirectExchange deadLetterExchange() { return new DirectExchange(DLX); }
    @Bean Queue emailDlq() { return QueueBuilder.durable(EMAIL_DLQ).build(); }
    @Bean Binding emailDlqBinding() {
        return BindingBuilder.bind(emailDlq()).to(deadLetterExchange()).with(EMAIL_DLQ);
    }

    // ---- send and receive JSON instead of Java serialization ----
    @Bean
    MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
```
When the app starts and connects, `RabbitAdmin` creates these on the broker if they don't already exist. You can see them in the Management UI.

> ⚠️ If a queue already exists with **different arguments** (for example classic vs. quorum, or a different DLX), declaring it fails with `PRECONDITION_FAILED`. Delete the queue or use a new name.

**Why JSON?** The default `SimpleMessageConverter` uses Java serialization for objects. That only works between Java apps, ties both sides to the same class, and is unsafe. With `JacksonJsonMessageConverter` the body is `{"id":3,"name":"Carol",...}` with `content_type: application/json`, so any language can read it.

### Shared message (event) class
Use a Java `record`. Each service has its own copy of the class, with the same fields:
```java
public record UserCreatedEvent(Long id, String name, String email, Instant createdAt) {}
```
By default the converter adds a `__TypeId__` header with the sender's full class name. If the consumer's class is in **a different package**, map the type IDs or let the listener method's parameter type decide (see §7).

---

## 6. Creating a Publisher in RabbitMQ

### Basic publisher
```java
package com.lsb.user_servicce.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
public class UserEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(UserEventPublisher.class);
    private final RabbitTemplate rabbitTemplate;

    public UserEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publishUserCreated(UserCreatedEvent event) {
        rabbitTemplate.convertAndSend(
                RabbitConfig.USER_EXCHANGE,        // exchange
                RabbitConfig.USER_CREATED_RK,      // routing key
                event);                            // payload → JSON (via the MessageConverter)
        log.info("📤 Published UserCreated id={}", event.id());
    }
}
```

### Using it from a controller
```java
@PostMapping("/users")
@ResponseStatus(HttpStatus.CREATED)
public Map<String, Object> create(@RequestBody Map<String, String> body) {
    long id = users.size() + 1;
    Map<String, Object> user = Map.of("id", id, "name", body.get("name"), "email", body.get("email"));
    users.add(user);

    publisher.publishUserCreated(new UserCreatedEvent(id, body.get("name"), body.get("email"), Instant.now()));
    return user;                                   // responds right away; the email is sent later
}
```

### `RabbitTemplate` send methods
| Method | Use |
|---|---|
| `convertAndSend(exchange, routingKey, object)` | Most common: converts the object with the MessageConverter and sends it |
| `convertAndSend(routingKey, object)` | Sends to the template's default exchange (`""`), so the routing key is the queue name |
| `convertAndSend(ex, rk, obj, MessagePostProcessor)` | Change headers or properties before sending |
| `convertAndSend(ex, rk, obj, CorrelationData)` | Track the publisher confirm for this message |
| `send(exchange, routingKey, Message)` | Send a raw `Message` (bytes plus properties) |
| `convertSendAndReceive(ex, rk, obj)` | **RPC**: waits for a reply (see [Message-Broker.md](Message-Broker.md#understanding-requestresponse)) |

### Setting headers and properties
```java
rabbitTemplate.convertAndSend(RabbitConfig.USER_EXCHANGE, "user.created", event, message -> {
    MessageProperties p = message.getMessageProperties();
    p.setHeader("event-type", "UserCreated");
    p.setHeader("event-version", 1);
    p.setMessageId(UUID.randomUUID().toString());   // lets consumers detect duplicates
    p.setExpiration("60000");                       // TTL in ms (a string)
    p.setPriority(5);                               // only works on queues created with x-max-priority
    return message;
});
```
Messages are **persistent** by default in Spring AMQP (`delivery-mode=2`).

### Publisher confirms and returns
These need `publisher-confirm-type: correlated`, `publisher-returns: true` and `template.mandatory: true`.
```java
@Configuration
class RabbitTemplateCallbacks {

    private static final Logger log = LoggerFactory.getLogger(RabbitTemplateCallbacks.class);

    RabbitTemplateCallbacks(RabbitTemplate rabbitTemplate) {
        // Did the broker store the message?
        rabbitTemplate.setConfirmCallback((correlation, ack, cause) -> {
            if (ack) log.debug("✅ Broker confirmed {}", correlation != null ? correlation.getId() : "");
            else     log.error("❌ Broker NACK {}: {}", correlation, cause);
        });
        // The message reached the exchange, but no queue matched the routing key
        rabbitTemplate.setReturnsCallback(returned ->
            log.warn("↩️ Unroutable: exchange={} key={} reply={}",
                    returned.getExchange(), returned.getRoutingKey(), returned.getReplyText()));
    }
}
```
```java
// Wait for the confirm of one particular message
CorrelationData cd = new CorrelationData(UUID.randomUUID().toString());
rabbitTemplate.convertAndSend(RabbitConfig.USER_EXCHANGE, "user.created", event, cd);
boolean ack = cd.getFuture().get(5, TimeUnit.SECONDS).ack();
```

| Delivery problem | Fix |
|---|---|
| Broker is down | `template.retry`, plus handling the exception in your code |
| Broker didn't store the message | Publisher **confirms** |
| Wrong routing key / no queue bound | `mandatory` plus a **returns** callback |
| DB commit succeeded but the publish failed (or the other way round) | **Transactional Outbox** pattern |

---

## 7. Subscribing to RabbitMQ

### Basic `@RabbitListener`
```java
package com.lsb.notification_service.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class UserCreatedListener {

    private static final Logger log = LoggerFactory.getLogger(UserCreatedListener.class);

    @RabbitListener(queues = "notification.user-created")
    public void onUserCreated(UserCreatedEvent event) {          // JSON → record, using the parameter type
        log.info("📧 Sending welcome email to {} <{}>", event.name(), event.email());
    }
}
```
The subscriber needs the same `JacksonJsonMessageConverter` bean. The **method parameter type** tells it what class to build (Spring AMQP uses the listener's parameter type for JSON), so the publisher and subscriber can keep the record in different packages.

### Getting headers and metadata
```java
@RabbitListener(queues = "notification.user-created")
public void onUserCreated(@Payload UserCreatedEvent event,
                          @Header(AmqpHeaders.RECEIVED_ROUTING_KEY) String routingKey,
                          @Header(name = "event-version", required = false) Integer version,
                          @Header(AmqpHeaders.MESSAGE_ID) String messageId) {
    log.info("key={} v={} id={} → {}", routingKey, version, messageId, event);
}

// Or the raw message
@RabbitListener(queues = "debug.queue")
public void raw(org.springframework.amqp.core.Message message) {
    log.info("props={} body={}", message.getMessageProperties(), new String(message.getBody()));
}
```

### Declaring the queue and binding in the annotation
This is handy in a subscriber that owns its queue:
```java
@RabbitListener(bindings = @QueueBinding(
        value    = @Queue(value = "analytics.user-events", durable = "true"),
        exchange = @Exchange(value = "user.exchange", type = ExchangeTypes.TOPIC),
        key      = "user.#"))
public void onAnyUserEvent(UserCreatedEvent event) {
    log.info("📊 analytics: {}", event);
}
```
That gives you **pub/sub**: `notification.user-created` and `analytics.user-events` both receive every `user.created` message.

### Several message types on one queue
```java
@Component
@RabbitListener(queues = "notification.user-events")
class UserEventsHandler {
    @RabbitHandler void on(UserCreatedEvent e) { /* ... */ }
    @RabbitHandler void on(UserDeletedEvent e) { /* ... */ }
    @RabbitHandler(isDefault = true) void unknown(Object o) { log.warn("Unknown {}", o); }
}
```
This chooses the method by the `__TypeId__` header, so map the type IDs if the packages differ:
```java
@Bean
MessageConverter jsonMessageConverter() {
    var converter = new JacksonJsonMessageConverter();
    var typeMapper = new DefaultJacksonJavaTypeMapper();      // Jackson 3 version (the Jackson2 one is deprecated)
    typeMapper.setIdClassMapping(Map.of(
            "UserCreated", UserCreatedEvent.class,
            "UserDeleted", UserDeletedEvent.class));
    converter.setJavaTypeMapper(typeMapper);    // set the same mapping (ID → class) on the publisher side
    return converter;
}
```

### Acknowledgment modes
| Mode | Behavior |
|---|---|
| **`AUTO`** (default) | Method returns → **ack**. Exception → **nack** (requeue, or dead-letter when `default-requeue-rejected: false` or after retries run out) |
| `MANUAL` | You call `channel.basicAck` / `basicNack` yourself |
| `NONE` | Broker counts it as delivered the moment it sends it (fastest; messages can be lost) |

```java
// Manual ack
@RabbitListener(queues = "notification.user-created", ackMode = "MANUAL")
public void manual(UserCreatedEvent event, Channel channel,
                   @Header(AmqpHeaders.DELIVERY_TAG) long tag) throws IOException {
    try {
        emailService.sendWelcome(event);
        channel.basicAck(tag, false);
    } catch (TemporaryException e) {
        channel.basicNack(tag, false, true);    // requeue
    } catch (Exception e) {
        channel.basicNack(tag, false, false);   // → dead letter queue
    }
}
```

### Errors, retries and the dead letter queue
```
message ──► listener throws ──► retry 1s ──► retry 2s ──► still failing
                                                              │ reject (requeue=false)
                                                              ▼
                                    queue's x-dead-letter-exchange ──► [notification.user-created.dlq]
```
- `listener.simple.retry.*` retries **inside the consumer** (stateless, with backoff).
- Once retries run out, the message is rejected without requeue, and the DLX setup from §5 moves it to the **DLQ**.
- Throw `AmqpRejectAndDontRequeueException` to skip retries and send it to the DLQ right away (e.g., invalid data).
- Watch the DLQ, fix the cause, then **shovel** (move) the messages back with the UI's Shovel plugin, or replay them with your own code.

```java
@RabbitListener(queues = RabbitConfig.EMAIL_DLQ)
public void deadLetters(Message failed) {
    log.error("☠️ DLQ: {} reason={}", new String(failed.getBody()),
            failed.getMessageProperties().getHeaders().get("x-death"));
}
```

### Concurrency (competing consumers)
```java
@RabbitListener(queues = "notification.user-created", concurrency = "3-10")   // min-max consumers
```
Running more **instances** of the service has the same effect: they all read the same queue and each message goes to one of them. Delivery is **at-least-once**, so make handlers **idempotent**, for example by tracking `messageId`.

### Replying (RPC responder)
```java
@RabbitListener(queues = "user.rpc.get")
public UserDto getUser(Long id) {           // the return value is sent to the request's reply-to queue
    return userService.find(id);
}
```

### Testing
- **Testcontainers** with the RabbitMQ module and `@ServiceConnection` starts a real broker for integration tests:
  ```java
  @Container @ServiceConnection
  static RabbitMQContainer rabbit = new RabbitMQContainer("rabbitmq:4.3-management");
  ```
- `spring-boot-starter-amqp-test` provides `@RabbitListenerTest` and a harness to spy on listeners.

---

## 8. RabbitMQ in This Project

Today `spring-microservice` and `user-service` talk only over HTTP. A RabbitMQ setup would look like this:

```
POST /users ──► user-service ──convertAndSend("user.exchange","user.created")──►┌──────── RabbitMQ ────────┐
                (publisher)                                                     │ user.exchange (topic)    │
                                                                                │   ├─ "user.*" ─► notification.user-created ──► notification-service (@RabbitListener)
                                                                                │   └─ "user.#" ─► analytics.user-events     ──► analytics (optional)
                                                                                │ user.exchange.dlx ─► *.dlq │
                                                                                └──────────────────────────┘
```

| Step | Change |
|---|---|
| 1 | Add the `rabbitmq` service (§4) to `docker-compose.yml` and set `SPRING_RABBITMQ_HOST: rabbitmq` |
| 2 | Add `spring-boot-starter-amqp` to `user service/build.gradle` |
| 3 | `RabbitConfig` + `UserCreatedEvent` + `UserEventPublisher` in `com.lsb.user_servicce.messaging` |
| 4 | Add `POST /users` to `UserController` and publish the event |
| 5 | New `notification-service` (port 8082) with a `@RabbitListener` |
| 6 | Test: `curl -X POST localhost:8081/users -H "Content-Type: application/json" -d '{"name":"Carol","email":"carol@example.com"}'`, then watch the notification-service logs and the UI at http://localhost:15672 |

See also: [Message-Broker.md](Message-Broker.md) · [Kafka.md](Kafka.md) · [Docker-Compose.md](Docker-Compose.md) · [Spring-Boot-Testing.md](Spring-Boot-Testing.md)
