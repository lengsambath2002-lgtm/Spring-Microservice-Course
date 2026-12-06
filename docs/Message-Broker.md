# Message Broker

## Table of Contents
> 📚 **Topic 13 of 18** in [Topics (learning path)](../README.md#topics-learning-path) · ← Previous: [Circuit Breaker + Distributed Tracing](Circuit-Breaker-Tracing.md) · Next: [RabbitMQ](RabbitMQ.md) →

1. [Understanding Microservice Communication](#1-understanding-microservice-communication)
   - [What is a Message Broker?](#what-is-a-message-broker)
   - [Understanding Synchronous vs. Asynchronous Communication](#understanding-synchronous-vs-asynchronous-communication)
   - [Advantages of Asynchronous Communication](#advantages-of-asynchronous-communication)
2. [Understanding Messaging Patterns](#2-understanding-messaging-patterns)
   - [Understanding Request/Response](#understanding-requestresponse)
   - [Understanding Fire and Forget](#understanding-fire-and-forget)
   - [Understanding the Pub/Sub Pattern](#understanding-the-pubsub-pattern)
   - [Understanding Message Queues](#understanding-message-queues)
3. [Choosing a Message Broker](#3-choosing-a-message-broker)
   - [Understanding RabbitMQ](#understanding-rabbitmq)
   - [Understanding Kafka](#understanding-kafka)
   - [Understanding Apache ActiveMQ](#understanding-apache-activemq)
   - [Comparison and decision guide](#comparison-and-decision-guide)
4. [Message Brokers in This Project](#4-message-brokers-in-this-project)

> **Versions (verified for Spring Boot 4.2):** RabbitMQ **4.3** (`rabbitmq:4.3-management`) + `spring-boot-starter-amqp` (Spring AMQP 4.2: use **`JacksonJsonMessageConverter`**; `Jackson2JsonMessageConverter` is deprecated) · Kafka **4.4** + `spring-boot-starter-kafka` · ActiveMQ Classic **6.2** (`apache/activemq-classic`) + `spring-boot-starter-activemq` · Artemis **2.57** (`apache/artemis`) + `spring-boot-starter-artemis`.

---

## 1. Understanding Microservice Communication

Microservices are separate processes, so they must communicate **over the network**. There are two basic styles:

```
Synchronous (direct):            service A ──HTTP request──► service B
                                           ◄──HTTP response──

Asynchronous (via a broker):     service A ──message──► [ BROKER ] ──message──► service B
```

| Style | Technologies |
|---|---|
| **Synchronous** | REST/HTTP (RestClient, Feign), gRPC, GraphQL |
| **Asynchronous** | Message brokers: **RabbitMQ**, **Kafka**, **ActiveMQ**, Amazon SQS/SNS, Azure Service Bus, Google Pub/Sub, NATS, Redis Streams |

### What is a Message Broker?

A **message broker** is **intermediary software** that **receives messages from senders (producers)**, **stores them**, and **delivers them to receivers (consumers)**. Producers and consumers never talk to each other directly.

It's like a **post office**: you drop a letter in the mailbox and walk away. The post office stores and routes it, and the recipient picks it up when available. You don't need to know whether they're home.

```
┌──────────────┐  send   ┌─────────────────────────────────────┐  deliver  ┌──────────────┐
│  Producer    │ ──────► │            MESSAGE BROKER           │ ────────► │  Consumer    │
│ user-service │         │  ┌──────────┐  route  ┌──────────┐  │           │ email-service│
└──────────────┘         │  │ exchange │ ──────► │  queue / │  │           └──────────────┘
                         │  │ / topic  │         │  topic   │  │
                         │  └──────────┘         └──────────┘  │
                         │  stores · routes · retries · acks   │
                         └─────────────────────────────────────┘
```

**What a message broker does:**
| Responsibility | Explanation |
|---|---|
| **Decoupling** | Producer doesn't know who consumes, how many, or where they are |
| **Buffering / storage** | Holds messages until consumers are ready (even if they're offline) |
| **Routing** | Delivers messages to the right queues/consumers (by topic, routing key, headers) |
| **Delivery guarantees** | Acknowledgments, retries, persistence → messages aren't lost |
| **Load leveling** | Absorbs traffic spikes; consumers process at their own pace |
| **Fan-out** | One message → many consumers |
| **Protocol translation** | Clients in different languages/protocols (AMQP, MQTT, STOMP, JMS) can talk |

**Basic vocabulary:**
| Term | Meaning |
|---|---|
| **Message** | Data being sent: **payload** (body, e.g., JSON) + **headers/properties** (metadata) |
| **Producer / Publisher** | Sends messages |
| **Consumer / Subscriber** | Receives and processes messages |
| **Queue** | Buffer holding messages until consumed (point-to-point) |
| **Topic** | Named channel where messages are published to many subscribers |
| **Exchange** (RabbitMQ) | Receives messages and routes them to queues |
| **Acknowledgment (ack)** | Consumer confirms a message was processed → broker can remove/mark it |
| **Dead Letter Queue (DLQ)** | Where messages go when they repeatedly fail or expire |

**Message types by intent:**
| Type | Meaning | Example |
|---|---|---|
| **Command** | "Do this": one intended receiver | `SendWelcomeEmail`, `ChargePayment` |
| **Event** | "This happened": any number of interested receivers | `UserCreated`, `OrderPaid` |
| **Query / Document** | Request or carry data | `GetUserDetails`, `UserSnapshot` |

### Understanding Synchronous vs. Asynchronous Communication

#### Synchronous
The caller **sends a request and waits (blocks)** until the response arrives.
```
order-service                     payment-service
     │──── POST /payments ───────────►│
     │        (waiting... ⏳)          │ processing
     │◄─── 200 OK {paid} ─────────────│
     │ continue
```
```java
PaymentResult result = paymentClient.charge(order);   // thread waits here
```

#### Asynchronous
The caller **sends a message and continues immediately**; the receiver processes it **later**, independently.
```
order-service            Broker              payment-service
     │── OrderPlaced ──►│                          │
     │ continue ✅       │── OrderPlaced ──────────►│ processes when ready
                         │                          │
     │◄── PaymentDone ───│◄── PaymentDone ──────────│   (optional reply event later)
```
```java
rabbitTemplate.convertAndSend("orders", "order.placed", event);   // returns immediately
```

#### Comparison
| | **Synchronous** (REST, gRPC) | **Asynchronous** (message broker) |
|---|---|---|
| Caller waits | ✅ Yes (blocks) | ❌ No |
| Coupling | **Tight**: caller must know the receiver's address and API; both must be online | **Loose**: only the broker and message format are shared |
| Availability | Receiver down → **caller fails** | Receiver down → message **waits** in the broker |
| Latency for the user | Sum of all downstream calls | Fast response; work happens in background |
| Failure propagation | **Cascading failures** possible | Isolated |
| Consistency | Immediate | **Eventual** |
| Load spikes | Receiver overwhelmed | Broker buffers (load leveling) |
| Complexity | Simple to build, debug, trace | Broker to operate; harder debugging; duplicates/ordering to handle |
| Response needed? | Natural | Needs correlation (reply queues/events) |
| Best for | Queries needing an immediate answer: "get user 42", login, validation | Commands/events that can be processed later: emails, notifications, order workflows, analytics |

**Temporal coupling:** with synchronous calls, both services must be up **at the same time**. Async messaging removes that requirement.

```
Synchronous chain (fragile):  A ──► B ──► C ──► D     if D is down → A fails
                              availability = 99.9% × 99.9% × 99.9% × 99.9% ≈ 99.6%

Asynchronous (resilient):     A ──► [broker] ──► B, C, D   each works independently
```

> Real systems use **both**: synchronous for queries that need an immediate answer, asynchronous for everything that can happen in the background.

### Advantages of Asynchronous Communication

| Advantage | Explanation |
|---|---|
| **Loose coupling** | Services only agree on a message format; they can change, move or be rewritten independently |
| **Better availability / fault tolerance** | If a consumer is down, messages wait; nothing is lost and the producer isn't affected |
| **No cascading failures** | A slow consumer doesn't block the producer's threads |
| **Scalability** | Add more consumer instances to process messages in parallel (competing consumers) |
| **Load leveling** | Broker absorbs spikes (e.g., Black Friday); consumers process at a steady rate |
| **Faster user responses** | API returns immediately (`202 Accepted`); heavy work happens in background |
| **Extensibility** | Add new consumers (e.g., analytics) **without changing the producer** |
| **Reliability** | Persistence, acknowledgments, retries, dead letter queues |
| **Event-driven architecture** | Enables event sourcing, CQRS, Saga (choreography), audit logs |
| **Polyglot integration** | Java, Node.js, Python, Go services communicate via standard protocols |

**Challenges** (and solutions):
| Challenge | Solution |
|---|---|
| **Eventual consistency**: data isn't updated everywhere instantly | Design UI/business for it; Saga pattern for multi-step workflows |
| **Duplicate messages** (at-least-once delivery) | **Idempotent consumers** (track processed message IDs, upserts) |
| **Message ordering** | Kafka partitions by key; RabbitMQ single queue + single consumer |
| **Poison messages** (always fail) | Retry limits + **Dead Letter Queue** |
| **Debugging / tracing** across async hops | Correlation IDs, distributed tracing (Micrometer Tracing supports Kafka/RabbitMQ) |
| **Schema evolution** | Versioned messages, backward-compatible changes, Schema Registry |
| **Broker = critical infrastructure** | Clustering, replication, monitoring |
| **DB + message consistency** (dual write) | **Transactional Outbox pattern** |

---

## 2. Understanding Messaging Patterns

### Understanding Request/Response

The sender sends a **request** and expects a **response**. Usually synchronous (HTTP), but it can also be done **asynchronously over a broker**.

**Synchronous request/response (HTTP):**
```
client ──GET /users/42──► user-service
       ◄──200 {user}─────
```

**Asynchronous request/response (request-reply over a broker):**
```
                   request queue                             
requester ──msg {replyTo: "reply-q", correlationId: "c-1"}──► [rpc.requests] ──► responder
    ▲                                                                            │
    └──────────── [reply-q] ◄── msg {correlationId: "c-1", result} ──────────────┘
```
- **`replyTo`**: queue where the response should be sent
- **`correlationId`**: matches each response to its request

Spring AMQP (RabbitMQ) supports it directly:
```java
// requester: blocks until reply (or timeout)
UserDto user = (UserDto) rabbitTemplate.convertSendAndReceive("rpc", "user.get", 42L);

// responder: return value is sent back to replyTo automatically
@RabbitListener(queues = "user.get.requests")
public UserDto handle(Long userId) {
    return userService.find(userId);
}
```
Spring Kafka: `ReplyingKafkaTemplate` + `@SendTo`.

| ✅ Use when | ❌ Avoid when |
|---|---|
| Caller needs an answer (query, validation) | Work can be done later; long-running tasks |
| Async request-reply: decouple + buffer, still get an answer | You don't actually need the result (use fire-and-forget) |

### Understanding Fire and Forget

The sender **sends a message and doesn't wait for, or expect, any response**. "I've told you; I'm done."

```
order-service ──"SendOrderConfirmationEmail"──► [email.queue] ──► email-service
     │ continues immediately                                   (sends email later)
     ▼
returns 202 Accepted to the user
```
```java
public void placeOrder(Order order) {
    orderRepository.save(order);
    rabbitTemplate.convertAndSend("email.exchange", "email.order-confirmation",
            new OrderConfirmationEmail(order.getId(), order.getCustomerEmail()));
    // no waiting, no response
}
```

| ✅ Pros | ❌ Cons |
|---|---|
| Fastest for the sender | Sender doesn't know if processing succeeded (only that the broker accepted it) |
| Fully decoupled in time | Need monitoring/DLQ to catch failures |
| Simple | |

**Make "forget" safe:**
- **Publisher confirms** (RabbitMQ) / `acks=all` (Kafka): know the broker **stored** the message
- **Persistent messages** + durable queues
- Consumer **retries + DLQ**

Typical uses: emails, SMS/push notifications, logging/audit events, analytics tracking, cache invalidation, thumbnail generation.

### Understanding the Pub/Sub Pattern

**Publish/Subscribe**: a publisher sends a message to a **topic** (or exchange), and **every subscriber** interested in that topic gets **its own copy**. The publisher doesn't know who (or how many) the subscribers are.

```
                                         ┌──► email-service       (welcome email)
user-service ──"UserCreated"──► [TOPIC]──┼──► analytics-service   (count signups)
 (publisher)                             ├──► audit-service       (audit log)
                                         └──► loyalty-service     (give bonus points)  ← added later, no change to publisher
```

| Characteristic | Explanation |
|---|---|
| **One-to-many** | One message → N subscribers, each gets a copy |
| **Decoupled** | Publisher and subscribers don't know each other |
| **Extensible** | New subscribers can be added any time |
| **Usually events** | "Something happened" (`UserCreated`, `OrderShipped`) |

**How each broker implements Pub/Sub:**
| Broker | Mechanism |
|---|---|
| **RabbitMQ** | **Fanout** (or topic) **exchange** bound to one queue **per subscriber service** |
| **Kafka** | A **topic** read by **different consumer groups** (each group gets all messages) |
| **ActiveMQ / JMS** | **Topic** destination (durable subscriptions to receive messages while offline) |

RabbitMQ example: each subscribing service declares its own queue bound to the exchange:
```
                      ┌─ binding ─► [email.user-created]     ──► email-service
[user.events] ────────┼─ binding ─► [analytics.user-created] ──► analytics-service
 fanout exchange      └─ binding ─► [audit.user-created]     ──► audit-service
```

**Pub/Sub + competing consumers combined:** each **service** gets every message (pub/sub), and **instances of the same service** share the load (queue/consumer group):
```
                            ┌──► [email queue] ──► email #1, email #2   (share)
UserCreated ──► exchange ───┤
                            └──► [analytics queue] ──► analytics #1     (own copy)
```

**Topic-based filtering:** subscribers can choose subsets with routing patterns (RabbitMQ topic exchange):
```
routing key "order.created.eu"   → binding "order.created.*"  ✅
routing key "order.cancelled.us" → binding "order.#"          ✅ (# = zero or more words)
```

### Understanding Message Queues

A **message queue** delivers each message to **exactly one consumer**: **point-to-point** communication. Messages are stored **in order (FIFO)** until a consumer takes them; once acknowledged, they're **removed**.

```
                      ┌──────────────────────────┐
producer ──► msg ──►  │ [m5][m4][m3][m2][m1] ──► │ ──► consumer
                      └──────────────────────────┘
                       FIFO queue
```

**Competing consumers**: several consumers read from the same queue; each message goes to **only one** of them → **parallel processing and load balancing**:
```
                                ┌──► worker #1  (m1, m4)
orders ──► [ order.queue ] ─────┼──► worker #2  (m2, m5)
                                └──► worker #3  (m3, m6)
```

**Queue vs. Pub/Sub:**
| | **Queue (point-to-point)** | **Pub/Sub** |
|---|---|---|
| Receivers per message | **Exactly one** | **All** subscribers (one copy each) |
| Typical message | **Command / task** ("process this order") | **Event** ("order was placed") |
| Scaling | Add consumers → share the work | Add subscribers → new features |
| After consumption | Message removed (traditional queues) | Each subscriber tracks its own consumption |
| Example | Task/job processing, background workers | Notifications to many services |

**Important queue features:**
| Feature | Purpose |
|---|---|
| **Durability / persistence** | Queue and messages survive broker restarts |
| **Acknowledgment** | Message removed only after consumer acks; on crash it's **redelivered** |
| **Prefetch / QoS** | Limit unacked messages per consumer (fair distribution) |
| **TTL** | Expire old messages |
| **Max length** | Limit queue size (drop or reject overflow) |
| **Priority** | Higher-priority messages first |
| **Dead Letter Queue (DLQ)** | Rejected/expired/failed-too-often messages moved aside for inspection |
| **Delayed delivery** | Process later (e.g., retry after 30 s) |

```
[order.queue] ──► consumer fails 3× ──► [order.queue.dlq]   (inspect, fix, replay)
```

---

## 3. Choosing a Message Broker

### Understanding RabbitMQ

**RabbitMQ** is an open-source, general-purpose **message broker**, written in **Erlang** (built for telecom-grade reliability). It originally implemented **AMQP 0-9-1** and now also supports **AMQP 1.0** (native since 4.0), **MQTT**, **STOMP**, and **Streams**.

- First released 2007 (Rabbit Technologies), later VMware/Pivotal, now **Broadcom**; open source (MPL 2.0)
- Current major version: **4.x** (classic mirrored queues removed → use **quorum queues** for replication)

**Core model: producers publish to exchanges, never directly to queues:**
```
               routing key                 binding
producer ──► [ EXCHANGE ] ──────────────────────────► [ QUEUE ] ──► consumer
               (routes by type + key)                  (stores)
```

**Exchange types:**
| Type | Routing | Example |
|---|---|---|
| **Direct** | Exact routing key match | key `email.send` → queue bound with `email.send` |
| **Fanout** | To **all** bound queues (ignores key): **pub/sub** | `user.events` → email, analytics, audit queues |
| **Topic** | Pattern match: `*` = one word, `#` = zero or more | `order.*.eu`, `order.#` |
| **Headers** | Match on message headers instead of key | `x-match: all, type=pdf, region=eu` |
| Default (`""`) | Direct exchange where key = queue name | `convertAndSend("my-queue", msg)` |

**Queue types:**
| Queue type | Use |
|---|---|
| **Classic** | Single node, simple, fast |
| **Quorum** | **Replicated** (Raft) across nodes, data safety; recommended for important data |
| **Stream** | Append-only log with replay (Kafka-like), large fan-out |

**Strengths and weaknesses:**
| ✅ Strengths | ❌ Weaknesses |
|---|---|
| **Flexible routing** (exchanges, bindings, patterns) | Lower throughput than Kafka at very high volume |
| Per-message acks, TTL, priority, DLQ, delayed messages | Traditional queues: messages removed after ack (no replay, except Streams) |
| Easy to start; great **Management UI** | Scaling very large clusters is harder than Kafka |
| Many protocols and client libraries | Erlang ecosystem less familiar to many teams |
| Low latency for individual messages | |

**Use RabbitMQ for:** task/work queues, complex routing, request-reply/RPC, commands between services, per-message reliability (retries, DLQ, priorities), moderate volumes.

**Run with Docker:**
```yaml
services:
  rabbitmq:
    image: rabbitmq:4.3-management
    container_name: rabbitmq
    ports:
      - "5672:5672"      # AMQP (apps)
      - "15672:15672"    # Management UI: http://localhost:15672 (guest/guest)
    environment:
      RABBITMQ_DEFAULT_USER: guest
      RABBITMQ_DEFAULT_PASS: guest
    volumes:
      - rabbitmq-data:/var/lib/rabbitmq
    networks: [backend]
volumes:
  rabbitmq-data:
```

**Spring Boot + RabbitMQ:**
```gradle
implementation 'org.springframework.boot:spring-boot-starter-amqp'
```
```yaml
spring:
  rabbitmq:
    host: ${RABBITMQ_HOST:localhost}
    port: 5672
    username: guest
    password: guest
    listener:
      simple:
        acknowledge-mode: auto          # ack after listener returns successfully
        prefetch: 10
        retry:
          enabled: true
          max-attempts: 3
          initial-interval: 1s
```
Declare exchange, queue, binding and JSON converter:
```java
@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "user.events";
    public static final String EMAIL_QUEUE = "email.user-created";
    public static final String DLX = "user.events.dlx";

    @Bean TopicExchange userExchange() { return new TopicExchange(EXCHANGE); }
    @Bean DirectExchange deadLetterExchange() { return new DirectExchange(DLX); }

    @Bean
    Queue emailQueue() {
        return QueueBuilder.durable(EMAIL_QUEUE)
                .quorum()                                       // replicated queue type
                .deadLetterExchange(DLX)
                .deadLetterRoutingKey(EMAIL_QUEUE + ".dlq")
                .build();
    }
    @Bean Queue emailDlq() { return QueueBuilder.durable(EMAIL_QUEUE + ".dlq").build(); }

    @Bean Binding emailBinding() {
        return BindingBuilder.bind(emailQueue()).to(userExchange()).with("user.created");
    }
    @Bean Binding dlqBinding() {
        return BindingBuilder.bind(emailDlq()).to(deadLetterExchange()).with(EMAIL_QUEUE + ".dlq");
    }

    @Bean
    MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();               // Spring AMQP 4 (Jackson 3)
    }
}
```
Producer:
```java
@Service
public class UserEventPublisher {
    private final RabbitTemplate rabbitTemplate;
    public UserEventPublisher(RabbitTemplate rabbitTemplate) { this.rabbitTemplate = rabbitTemplate; }

    public void userCreated(UserCreatedEvent event) {
        rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE, "user.created", event);
    }
}
```
Consumer:
```java
@Component
public class EmailListener {
    @RabbitListener(queues = RabbitConfig.EMAIL_QUEUE)
    public void onUserCreated(UserCreatedEvent event) {
        log.info("📧 Welcome email to {}", event.email());
        // throwing an exception → retried → then rejected → goes to the DLQ
    }
}
```
Spring Boot uses the `MessageConverter` bean automatically for `RabbitTemplate` and `@RabbitListener`. When retries are exhausted, the message is rejected without requeue and RabbitMQ routes it to the dead letter exchange.

### Understanding Kafka

**Apache Kafka** is a **distributed event streaming platform** built around a **partitioned, replicated, append-only log**. (Details: [Kafka.md](Kafka.md).)

**Core model:**
```
producer ──► [ TOPIC: partition 0 | partition 1 | partition 2 ] ──► consumer groups
              messages KEPT for retention period; consumers track offsets
```

| Concept | RabbitMQ equivalent (roughly) |
|---|---|
| Topic | Exchange + queues |
| Partition | (no direct equivalent): unit of parallelism and ordering |
| Consumer group | Competing consumers on one queue |
| Different consumer groups | Separate queues bound to a fanout exchange |
| Offset | (no equivalent; RabbitMQ deletes acked messages) |

| ✅ Strengths | ❌ Weaknesses |
|---|---|
| **Very high throughput** (millions msg/s), horizontal scaling | More complex to operate and tune |
| **Retention + replay**: re-read history, new consumers can start from the beginning | Simple routing only (topic/partition); no per-message routing logic |
| Ordering per partition (by key) | No per-message priority, TTL or delayed delivery out of the box |
| Durable, replicated, fault-tolerant | Parallelism limited by partition count |
| Ecosystem: Kafka Connect, Kafka Streams, ksqlDB, Schema Registry | Higher latency per single message than RabbitMQ (batching) |

**Use Kafka for:** event streaming, event-driven microservices with many consumers, event sourcing, log/metric aggregation, real-time analytics, CDC/data pipelines, very high volume.

Spring Boot: `spring-boot-starter-kafka`, `KafkaTemplate`, `@KafkaListener` (see [Kafka.md](Kafka.md)).

### Understanding Apache ActiveMQ

**Apache ActiveMQ** is an open-source, Java-based **message broker** from the Apache Software Foundation (since 2004), and the classic implementation of the **JMS (Jakarta Messaging)** standard.

**JMS (Java Message Service → Jakarta Messaging)** is a Java **API standard** for messaging (like JPA for databases):
| JMS concept | Meaning |
|---|---|
| **Queue** | Point-to-point destination |
| **Topic** | Pub/sub destination (durable subscriptions possible) |
| `ConnectionFactory`, `Session`, `MessageProducer`, `MessageConsumer` | Core API |
| Message types | `TextMessage`, `ObjectMessage`, `MapMessage`, `BytesMessage` |

**Two brokers:**
| | **ActiveMQ Classic** | **Artemis** (formerly ActiveMQ Artemis) |
|---|---|---|
| History | The original ActiveMQ (5.x → 6.x) | Based on HornetQ (donated by Red Hat, 2014); next-generation broker |
| Current | **6.2** (Jakarta Messaging 3.1), image `apache/activemq-classic` | **2.57**, now released as **Apache Artemis** (image `apache/artemis`; older `apache/activemq-artemis` images stop at 2.44) |
| Architecture | Mature, many features, KahaDB storage | Non-blocking, high-performance journal; better throughput and clustering |
| Spring Boot starter | `spring-boot-starter-activemq` | `spring-boot-starter-artemis` |
| Commercial | – | Basis of Red Hat AMQ Broker |

**Protocols:** OpenWire (native), **AMQP 1.0**, **MQTT** (IoT), **STOMP** (web/scripting), Core (Artemis).

| ✅ Strengths | ❌ Weaknesses |
|---|---|
| **JMS standard**: natural fit for Java / Jakarta EE / legacy enterprise systems | Smaller community and momentum than RabbitMQ/Kafka for new microservices |
| Supports queues **and** topics, transactions (XA), message selectors | Lower throughput than Kafka; no long-term retention/replay |
| Multi-protocol (incl. MQTT for IoT) | Classic: scaling and HA are more complex |
| Easy to embed in Java apps (in-memory broker for tests) | |

**Use ActiveMQ for:** Java/JMS-based systems, integrating with legacy enterprise apps (Jakarta EE, Apache Camel), XA transactions, IoT via MQTT, when JMS is a requirement.

**Run with Docker (Artemis):**
```yaml
services:
  artemis:
    image: apache/artemis:2.57.0
    container_name: artemis
    ports:
      - "61616:61616"    # Core/OpenWire/AMQP/STOMP/MQTT (multi-protocol acceptor)
      - "8161:8161"      # Web console: http://localhost:8161
    environment:
      ARTEMIS_USER: artemis
      ARTEMIS_PASSWORD: artemis
    networks: [backend]
```

**Spring Boot + JMS (Artemis):**
```gradle
implementation 'org.springframework.boot:spring-boot-starter-artemis'
```
```yaml
spring:
  artemis:
    mode: native
    broker-url: tcp://${ARTEMIS_HOST:localhost}:61616
    user: artemis
    password: artemis
  jms:
    pub-sub-domain: false          # false = queues (default), true = topics
```
```java
@Configuration
class JmsConfig {
    @Bean
    MessageConverter jacksonJmsMessageConverter() {
        var converter = new JacksonJsonMessageConverter();            // org.springframework.jms.support.converter
        converter.setTargetType(MessageType.TEXT);
        converter.setTypeIdPropertyName("_type");
        return converter;
    }
}

@Service
class EmailCommandSender {
    private final JmsTemplate jmsTemplate;
    EmailCommandSender(JmsTemplate jmsTemplate) { this.jmsTemplate = jmsTemplate; }

    void send(SendEmailCommand cmd) {
        jmsTemplate.convertAndSend("email.queue", cmd);
    }
}

@Component
class EmailCommandListener {
    @JmsListener(destination = "email.queue")
    void handle(SendEmailCommand cmd) {
        log.info("Sending email to {}", cmd.to());
    }
}
```

### Comparison and decision guide

| | **RabbitMQ** | **Apache Kafka** | **ActiveMQ (Classic / Artemis)** |
|---|---|---|---|
| Type | Message broker (smart broker, simple consumers) | Distributed event log (simple broker, smart consumers) | Message broker (JMS) |
| Written in | Erlang | Java/Scala | Java |
| Main protocol / API | AMQP 0-9-1, AMQP 1.0, MQTT, STOMP, Streams | Kafka binary protocol | JMS, OpenWire, Core, AMQP, MQTT, STOMP |
| Delivery model | **Push** to consumers | **Pull** by consumers | Push (JMS listeners) |
| Messages after consumption | Deleted (queues) / kept (streams) | **Kept** (retention) | Deleted |
| Replay | Only with Streams | ✅ Native | ❌ |
| Routing | ⭐ Very flexible (exchanges, patterns, headers) | Topic + partition (key) | Queues, topics, selectors |
| Ordering | Per queue | Per partition | Per queue (message groups) |
| Throughput | High (tens of thousands msg/s per node) | ⭐ Very high (millions msg/s per cluster) | Medium–high (Artemis higher) |
| Latency | ⭐ Very low | Low (batching) | Low |
| Per-message features (TTL, priority, delay, DLQ) | ⭐ Rich | Limited (DLT via app) | Rich |
| Scaling | Clustering, quorum queues | ⭐ Partitions across brokers | Clustering (Artemis better) |
| Operations | Easy, great UI | More complex (KRaft simpler than ZooKeeper) | Moderate |
| Spring Boot starter | `spring-boot-starter-amqp` | `spring-boot-starter-kafka` | `spring-boot-starter-activemq` / `-artemis` |
| Spring API | `RabbitTemplate`, `@RabbitListener` | `KafkaTemplate`, `@KafkaListener` | `JmsTemplate`, `@JmsListener` |
| Best for | Task queues, routing, RPC, commands | Event streaming, high volume, replay, analytics | JMS/Java enterprise, legacy, XA, IoT (MQTT) |

**Decision guide:**
```
Need to store events and replay them / many independent consumers / very high volume / stream processing?
   └─ yes → KAFKA

Need flexible routing, task/work queues, per-message TTL/priority/delay, request-reply, easy ops?
   └─ yes → RABBITMQ

Java/Jakarta EE system that requires the JMS standard, XA transactions, or legacy integration?
   └─ yes → ACTIVEMQ (Artemis for new setups)

Running fully on a cloud provider and want zero ops?
   └─ managed services: Amazon SQS/SNS, Amazon MQ (RabbitMQ/ActiveMQ), Amazon MSK / Confluent Cloud (Kafka),
      Azure Service Bus, Google Pub/Sub
```

**Broker-independent code: Spring Cloud Stream.** Write producers/consumers as plain Java functions and choose the broker by dependency ("binder"):
```gradle
implementation 'org.springframework.cloud:spring-cloud-stream-binder-rabbit'   // or -binder-kafka
```
```java
@Bean
public Consumer<UserCreatedEvent> userCreated() {
    return event -> log.info("Got {}", event);
}
```
```yaml
spring:
  cloud:
    stream:
      bindings:
        userCreated-in-0:
          destination: user-events
          group: email-service
```
Switching from RabbitMQ to Kafka = changing the binder dependency and config, not the code.

---

## 4. Message Brokers in This Project

Today: **synchronous only**. `spring-microservice` calls `user-service` with `RestClient` (request/response).

Possible asynchronous additions:

| Pattern | Example in this project | Broker |
|---|---|---|
| **Request/Response** (sync) | `spring-microservice` → `GET /users` on `user-service` (current) | HTTP |
| **Fire and Forget** | `user-service` sends `SendWelcomeEmail` command → `notification-service` | RabbitMQ queue |
| **Pub/Sub** | `user-service` publishes `UserCreated` → notification + analytics + audit | Kafka topic (consumer groups) or RabbitMQ fanout exchange |
| **Message Queue** (competing consumers) | Several `notification-service` instances share the email queue | RabbitMQ queue / Kafka consumer group |

```
              (sync: request/response)
 client ──► spring-microservice ──GET /users──► user-service
                                                    │ POST /users
                                                    │ publish UserCreated (pub/sub)
                                                    ▼
                                         ┌────────────────────┐
                                         │ Kafka: user-events │
                                         │  or RabbitMQ       │
                                         └─────┬────────┬─────┘
                                               ▼        ▼
                                notification-service  analytics/audit
                                (fire-and-forget email)
```

None of these brokers need the Spring Cloud BOM; the starters are part of Spring Boot 4.2 (Spring Cloud Stream is optional and does use the BOM: release train **2026.0.x**).

See also: [Kafka.md](Kafka.md) · [Microservices.md](Microservices.md) (orchestration vs. choreography, Saga) · [Circuit-Breaker-Tracing.md](Circuit-Breaker-Tracing.md) · [Docker-Compose.md](Docker-Compose.md)
