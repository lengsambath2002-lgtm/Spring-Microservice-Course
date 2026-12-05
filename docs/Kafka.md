# Apache Kafka

## Table of Contents
> 📚 **Topic 15 of 18** in [Topics (learning path)](../README.md#topics-learning-path) · ← Previous: [RabbitMQ](RabbitMQ.md) · Next: [OAuth2 & OpenID Connect](OAuth2.md) →

1. [Understanding Apache Kafka](#1-understanding-apache-kafka)
2. [Apache Kafka vs. Confluent Kafka](#2-apache-kafka-vs-confluent-kafka)
3. [Four Core Components of a Kafka System](#3-four-core-components-of-a-kafka-system)
4. [Understanding Kafka Topics](#4-understanding-kafka-topics)
5. [Understanding Kafka Partitions](#5-understanding-kafka-partitions)
6. [Setting up Zookeeper and Kafka Broker with Docker Compose](#6-setting-up-zookeeper-and-kafka-broker-with-docker-compose)
7. [Building a Spring Boot Kafka Producer](#7-building-a-spring-boot-kafka-producer)
8. [Building a Spring Boot Kafka Consumer](#8-building-a-spring-boot-kafka-consumer)
9. [Kafka in This Project](#9-kafka-in-this-project)

> **Versions (verified):**
> - **Apache Kafka 4.4** (`apache/kafka:4.4.0`). Since **Kafka 4.0, ZooKeeper is removed**; Kafka runs only in **KRaft** mode. ZooKeeper setups need Kafka **3.x** / Confluent Platform **7.x** (`confluentinc/cp-zookeeper:7.9.x`).
> - **Spring Boot 4.2** → `spring-boot-starter-kafka` → Spring Kafka 4.2.0, Kafka clients 4.4.0.
> - JSON: use **`JacksonJsonSerializer` / `JacksonJsonDeserializer`** (Jackson 3). The old `JsonSerializer` / `JsonDeserializer` (Jackson 2) are **deprecated**.

---

## 1. Understanding Apache Kafka

### What is Apache Kafka?
**Apache Kafka** is an open-source **distributed event streaming platform**. It lets applications **publish**, **store** and **subscribe to** streams of **events** (records/messages), reliably and at very high throughput.

- Created at **LinkedIn** (2010–2011) by Jay Kreps, Neha Narkhede and Jun Rao, to handle activity data at massive scale
- Open-sourced and donated to the **Apache Software Foundation** (top-level project in 2012)
- Named after the writer Franz Kafka ("a system optimized for writing")
- Used by a large share of Fortune 100 companies: Netflix, Uber, LinkedIn, Airbnb, banks…

**Event** = something that happened: *"User 42 registered at 10:15"*, *"Order 1001 paid"*, *"Temperature 31°C"*.
```json
key:       "user-42"
value:     {"userId": 42, "name": "Alice", "email": "alice@mail.com"}
timestamp: 2026-12-05T10:15:00Z
headers:   {"eventType": "UserCreated"}
```

### The core idea: a distributed commit log
Kafka stores events in an **append-only log**: new events are added at the end, existing ones are never changed, and each gets a sequential **offset**.

```
Topic "user-events", partition 0:

offset:   0       1       2       3       4       5    ← next write goes here
        ┌───────┬───────┬───────┬───────┬───────┬───
        │ evt A │ evt B │ evt C │ evt D │ evt E │ ...
        └───────┴───────┴───────┴───────┴───────┴───
                    ▲                       ▲
     consumer group "email" at offset 2     consumer group "analytics" at offset 4
```
- Events are **kept** for a retention period (default 7 days, or forever), **not deleted when read**
- **Many consumers** can read the same events independently, each tracking its own position (offset)
- Consumers can **replay** history by resetting their offset

### Why Kafka? (Synchronous vs. event-driven)
**Synchronous REST calls** (what this project uses today):
```
user-service ──HTTP──► email-service
             ──HTTP──► analytics-service
             ──HTTP──► audit-service
```
❌ user-service must know every consumer, waits for each, and fails if any is down.

**Event-driven with Kafka:**
```
                                          ┌──► email-service      (sends welcome email)
user-service ──"UserCreated"──► [KAFKA] ──┼──► analytics-service  (updates stats)
   (producer)                             └──► audit-service      (writes audit log)
                                                (consumers)
```
✅ user-service publishes once and moves on. Consumers are **decoupled**, can be added any time, and catch up after downtime.

### Key features
| Feature | Explanation |
|---|---|
| **High throughput** | Millions of messages/second (sequential disk writes, batching, compression, zero-copy) |
| **Scalability** | Topics split into **partitions** spread across brokers; add brokers/partitions to scale |
| **Durability** | Events persisted to disk and **replicated** across brokers |
| **Fault tolerance** | If a broker dies, replicas on other brokers take over |
| **Retention and replay** | Events kept for days/forever; consumers can re-read |
| **Ordering** | Guaranteed **within a partition** |
| **Decoupling** | Producers and consumers don't know each other |
| **Ecosystem** | Kafka Connect (integration with DBs, S3…), Kafka Streams (stream processing), Schema Registry |

### Use cases
| Use case | Example |
|---|---|
| **Microservice communication** | `OrderPlaced` → inventory, payment, notification services |
| **Activity tracking** | Clicks, page views, searches |
| **Log aggregation** | Collect logs from all services |
| **Metrics and monitoring** | Stream metrics to dashboards |
| **Stream processing** | Real-time fraud detection, recommendations (Kafka Streams, Flink) |
| **Event sourcing / CQRS** | State rebuilt from the event log |
| **Data integration (CDC)** | Database changes → Kafka → data warehouse (Debezium + Kafka Connect) |

### Kafka vs. RabbitMQ (traditional message queue)
| | **Kafka** | **RabbitMQ** |
|---|---|---|
| Model | Distributed **log** (pull) | **Message broker** with queues (push) |
| After consumption | Messages **kept** (retention) | Messages **removed** after ack |
| Replay | ✅ | ❌ |
| Throughput | Very high | High |
| Ordering | Per partition | Per queue |
| Routing | Simple (topic/partition) | Rich (exchanges, routing keys) |
| Best for | Event streaming, high volume, multiple consumers, replay | Task queues, complex routing, request/reply |

---

## 2. Apache Kafka vs. Confluent Kafka

**Confluent** is a company founded in **2014** by Kafka's original creators (Jay Kreps, Neha Narkhede, Jun Rao). It builds a commercial platform **around** Apache Kafka.

| | **Apache Kafka** | **Confluent Platform / Confluent Cloud** |
|---|---|---|
| What | The open-source project (ASF) | Commercial distribution **built on** Apache Kafka (+ managed cloud service) |
| License | Apache 2.0 (free) | Mix: Community license (free, some restrictions) + Enterprise license (paid) |
| Core broker | Kafka | Same Kafka (Confluent contributes most of Kafka's code) |
| Included tools | Brokers, Kafka Connect, Kafka Streams, CLI tools | All of Apache Kafka **plus**: **Schema Registry**, **ksqlDB**, **REST Proxy**, pre-built connectors, **Control Center** (web UI), Replicator/Cluster Linking, tiered storage, RBAC, audit logs |
| Management | You operate it | Platform: self-managed; **Confluent Cloud**: fully managed SaaS (AWS/Azure/GCP) |
| Support | Community | Commercial 24/7 support |
| Docker images | `apache/kafka` | `confluentinc/cp-kafka`, `cp-zookeeper`, `cp-schema-registry`, … |
| Cost | Free (pay for your infrastructure) | Free tier/community parts; enterprise features and Cloud are paid |

Confluent's extra components:
| Component | Purpose |
|---|---|
| **Schema Registry** | Stores Avro/Protobuf/JSON schemas; enforces compatible message formats |
| **ksqlDB** | Process streams with SQL: `SELECT * FROM orders WHERE amount > 100 EMIT CHANGES;` |
| **REST Proxy** | Produce/consume via HTTP (for non-Java clients) |
| **Control Center** | Web UI to monitor and manage clusters |
| **Connectors** | 100+ ready-made source/sink connectors (JDBC, S3, Elasticsearch…) |

Other Kafka-compatible options: **Amazon MSK**, **Azure Event Hubs** (Kafka API), **Redpanda** (C++ reimplementation of the Kafka API), **Aiven**, **Strimzi** (Kafka on Kubernetes).

> **For learning:** Apache Kafka (or Confluent's free community images) is all you need. Your Spring Boot code is **the same** for both: the client API is Apache Kafka's.

---

## 3. Four Core Components of a Kafka System

```
 ┌───────────┐                 ┌────────────────────────────────────┐               ┌───────────┐
 │ PRODUCER  │ ──publish──►    │          KAFKA CLUSTER             │  ──poll──►    │ CONSUMER  │
 │ (user-    │                 │  ┌─────────┐ ┌─────────┐ ┌───────┐ │               │ (email-   │
 │  service) │                 │  │ BROKER 1│ │ BROKER 2│ │BROKER3│ │               │  service) │
 └───────────┘                 │  └─────────┘ └─────────┘ └───────┘ │               └───────────┘
                               │      ▲ metadata, leader election   │
                               │  ┌───┴──────────────────────────┐  │
                               │  │ ZOOKEEPER (old) / KRaft      │  │
                               │  │ controllers (Kafka 3.3+/4.x) │  │
                               │  └──────────────────────────────┘  │
                               └────────────────────────────────────┘
```

### 1. Producer
An application that **writes (publishes) events** to Kafka topics.
- Chooses the **topic** and optionally a **key**
- The key decides the **partition** (same key → same partition → ordered)
- Batches and compresses messages for efficiency
- Controls durability with **`acks`**:

| `acks` | Meaning | Durability | Speed |
|---|---|---|---|
| `0` | Don't wait for any confirmation | Lowest (may lose data) | Fastest |
| `1` | Wait for the partition leader | Medium | Fast |
| `all` / `-1` | Wait for leader + all in-sync replicas | **Highest** (default since Kafka 3.0) | Slower |

- **Idempotent producer** (`enable.idempotence=true`, default): no duplicates caused by retries

### 2. Consumer (and consumer groups)
An application that **reads (subscribes to) events** from topics.
- **Pulls** records from brokers (`poll()`)
- Tracks its position with **offsets**, committed to the internal topic `__consumer_offsets`
- Belongs to a **consumer group** (`group.id`):
  - Partitions of a topic are **divided among consumers in the same group** → parallel processing (each partition read by **one** consumer of the group)
  - **Different groups** each get **all** messages (publish-subscribe)

```
Topic "user-events" (3 partitions)

Group "email-service" (3 instances):     Group "analytics" (1 instance):
  P0 ──► consumer A                        P0 ─┐
  P1 ──► consumer B                        P1 ─┼──► consumer X  (gets everything)
  P2 ──► consumer C                        P2 ─┘
```
- If a consumer joins/leaves/crashes, partitions are **rebalanced** among the remaining members
- More consumers than partitions → extra consumers are **idle**

### 3. Broker
A **Kafka server**: stores data and serves producers and consumers.
- A **cluster** = several brokers (3+ in production) with IDs (`broker.id` / `node.id`)
- Each broker stores some **partitions** (on disk as log segment files)
- For each partition, one broker is the **leader** (handles reads/writes); others hold **follower replicas**
- Clients connect to any broker (**bootstrap server**), get cluster **metadata**, then talk directly to the leaders
- Default port **9092**

### 4. ZooKeeper / KRaft (cluster coordination)
Something must manage **cluster metadata**: which brokers are alive, which broker leads which partition, topic configs, ACLs, controller election.

| | **ZooKeeper** (legacy) | **KRaft** (Kafka Raft, modern) |
|---|---|---|
| What | Separate Apache project (distributed coordination service) | Built into Kafka: metadata in an internal Raft-replicated log |
| Processes | ZooKeeper ensemble **+** Kafka brokers | Only Kafka (nodes act as `controller`, `broker`, or both) |
| Status | Deprecated in 3.5, **removed in Kafka 4.0** (2025) | Production-ready since 3.3, **only mode** in 4.x |
| Scalability | Limits around ~200k partitions | Millions of partitions, faster failover |
| Operations | Two systems to secure, monitor, upgrade | One system |

> Some courses list the four components as **Producer, Consumer, Broker, Topic**. **Topics** (logical streams of events) and **partitions** are covered next; ZooKeeper/KRaft is the coordination layer behind the brokers.

**Other ecosystem parts:** **Kafka Connect** (move data in/out without code), **Kafka Streams** (Java library for stream processing), **Schema Registry** (Confluent), **Kafka UI tools**.

---

## 4. Understanding Kafka Topics

A **topic** is a **named stream (category) of events**, similar to a table in a database or a folder in a file system. Producers write to a topic; consumers read from it.

```
Topics in a typical system:
  user-events         ← UserCreated, UserUpdated, UserDeleted
  order-events        ← OrderPlaced, OrderPaid, OrderShipped
  payment-events
  notification-requests
```

**Characteristics:**
| Property | Explanation |
|---|---|
| **Multi-producer, multi-subscriber** | Any number of producers write; any number of consumer groups read |
| **Append-only, immutable** | Events are added at the end; never modified |
| **Retention** | Kept for a time/size limit (`retention.ms`, default 7 days; `retention.bytes`), then deleted |
| **Durable** | Stored on disk, replicated |
| **Partitioned** | Split into partitions for scale (next section) |
| **Replicated** | Each partition copied to N brokers (`replication.factor`) |

**Cleanup policies:**
| `cleanup.policy` | Behavior | Use for |
|---|---|---|
| `delete` (default) | Delete old segments after retention time/size | Event streams, logs |
| `compact` | Keep only the **latest value per key** (tombstone `null` deletes) | Current state: user profiles, configs, KTables |

**Naming conventions** (pick one and be consistent): `user-events`, `orders.placed.v1`, `<domain>.<entity>.<event>`. Use only letters, digits, `.`, `_`, `-` (max 249 chars).

**Internal topics:** `__consumer_offsets` (committed offsets), `__transaction_state`, `__cluster_metadata` (KRaft).

**Topic CLI** (inside the Kafka container):
```bash
# create
kafka-topics.sh --bootstrap-server localhost:9092 --create --topic user-events --partitions 3 --replication-factor 1
# list
kafka-topics.sh --bootstrap-server localhost:9092 --list
# describe (partitions, leaders, replicas, ISR)
kafka-topics.sh --bootstrap-server localhost:9092 --describe --topic user-events
# change config
kafka-configs.sh --bootstrap-server localhost:9092 --alter --entity-type topics --entity-name user-events --add-config retention.ms=86400000
# add partitions (can only increase)
kafka-topics.sh --bootstrap-server localhost:9092 --alter --topic user-events --partitions 6
# delete
kafka-topics.sh --bootstrap-server localhost:9092 --delete --topic user-events

# quick producer / consumer from the terminal
kafka-console-producer.sh --bootstrap-server localhost:9092 --topic user-events --reader-property parse.key=true --reader-property key.separator=:
kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic user-events --from-beginning --formatter-property print.key=true --formatter-property print.partition=true
# (Kafka 3.x and older: use --property instead of --reader-property / --formatter-property)
# consumer groups and lag
kafka-consumer-groups.sh --bootstrap-server localhost:9092 --describe --group email-service
```
(`apache/kafka` image: scripts in `/opt/kafka/bin/…sh`; Confluent `cp-kafka` image: same tools without `.sh`, e.g. `kafka-topics`.)

---

## 5. Understanding Kafka Partitions

A topic is split into **partitions**. Each partition is an **ordered, append-only log** stored on one broker (plus replicas).

```
Topic "user-events" with 3 partitions:

Partition 0:  [0][1][2][3][4][5]          → on broker 1 (leader)
Partition 1:  [0][1][2][3]                → on broker 2 (leader)
Partition 2:  [0][1][2][3][4]             → on broker 3 (leader)
               ▲ offsets are per partition
```

### Why partitions?
| Reason | Explanation |
|---|---|
| **Scalability** | Data and load spread across brokers; a topic isn't limited by one machine |
| **Parallelism** | Each partition can be consumed by a different consumer in a group → N partitions = up to N parallel consumers |
| **Throughput** | Producers write to many partitions at once |

### How a record gets its partition
| Producer sends | Partition chosen |
|---|---|
| **Key** given (e.g., `userId`) | `hash(key) % numberOfPartitions` → **same key always goes to the same partition** |
| No key | **Sticky partitioner**: fills a batch for one partition, then switches (spreads load) |
| Explicit partition number | That partition |

```
key "user-42" → hash → partition 1   ┐
key "user-42" → hash → partition 1   ├─ all events of user-42 stay ordered
key "user-42" → hash → partition 1   ┘
key "user-7"  → hash → partition 0
```

### Ordering guarantee
- ✅ Order is guaranteed **within one partition**
- ❌ **No** global order across partitions
- ⇒ Use a **key** for events that must stay in order (all events for the same user/order)
- ⚠️ Adding partitions later changes `hash % n`, so the same key may map to a different partition (breaks ordering for existing keys). Plan the partition count up front.

### Offsets
- Each record in a partition has a unique, increasing **offset** (0, 1, 2, …)
- Consumers **commit** the offset they've processed (per group, per partition)
- On restart, a consumer continues from the committed offset
- **`auto.offset.reset`** (when no committed offset exists): `earliest` (from the beginning) or `latest` (only new messages, default)
- **Consumer lag** = latest offset − committed offset (how far behind a consumer is)

### Partitions and consumer groups
```
3 partitions, group with 2 consumers:      3 partitions, group with 4 consumers:
  P0, P1 ──► consumer A                      P0 ──► A
  P2     ──► consumer B                      P1 ──► B
                                             P2 ──► C
                                             (D idle: no partition left)
```
Rule: **max useful consumers in a group = number of partitions**.

### Replication, leaders and ISR
Each partition has **`replication.factor`** copies on different brokers: one **leader**, the rest **followers**.
```
Topic "orders", 3 partitions, replication factor 3, 3 brokers:

            Broker 1         Broker 2         Broker 3
P0        [LEADER]         [follower]       [follower]
P1        [follower]       [LEADER]         [follower]
P2        [follower]       [follower]       [LEADER]
```
- Producers and consumers talk to the **leader** (consumers can read from followers if configured)
- **ISR (In-Sync Replicas)**: followers that are up to date with the leader
- If a leader's broker dies, an ISR follower becomes the new leader (**failover**)
- **`min.insync.replicas=2`** + producer **`acks=all`** → a write succeeds only when at least 2 replicas have it (no data loss if one broker dies)
- Typical production setting: `replication.factor=3`, `min.insync.replicas=2`

### Choosing the number of partitions
- Based on target throughput and the max number of parallel consumers
- Start with something like **3–12** per topic for typical services; increase later if needed (with the key-ordering caveat)
- Too many partitions → more files, memory, longer failover and rebalances

---

## 6. Setting up Zookeeper and Kafka Broker with Docker Compose

### Option A: ZooKeeper + Kafka (legacy, Confluent Platform 7.x)
As taught in many courses. Works with **Kafka 3.x** only (Confluent 7.9 = last ZooKeeper-based line).

`docker-compose.kafka-zookeeper.yml`:
```yaml
services:
  zookeeper:
    image: confluentinc/cp-zookeeper:7.9.11
    container_name: zookeeper
    environment:
      ZOOKEEPER_CLIENT_PORT: 2181           # port clients (Kafka) connect to
      ZOOKEEPER_TICK_TIME: 2000             # basic time unit in ms (heartbeats, timeouts)
    ports:
      - "2181:2181"
    networks: [backend]

  kafka:
    image: confluentinc/cp-kafka:7.9.11
    container_name: kafka
    depends_on:
      - zookeeper
    ports:
      - "9092:9092"                         # for apps running on your PC
    environment:
      KAFKA_BROKER_ID: 1
      KAFKA_ZOOKEEPER_CONNECT: zookeeper:2181
      # Two listeners: one for containers, one for the host
      KAFKA_LISTENERS: PLAINTEXT://0.0.0.0:29092,PLAINTEXT_HOST://0.0.0.0:9092
      KAFKA_ADVERTISED_LISTENERS: PLAINTEXT://kafka:29092,PLAINTEXT_HOST://localhost:9092
      KAFKA_LISTENER_SECURITY_PROTOCOL_MAP: PLAINTEXT:PLAINTEXT,PLAINTEXT_HOST:PLAINTEXT
      KAFKA_INTER_BROKER_LISTENER_NAME: PLAINTEXT
      # Single broker → internal topics can only have 1 replica
      KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 1
      KAFKA_TRANSACTION_STATE_LOG_REPLICATION_FACTOR: 1
      KAFKA_TRANSACTION_STATE_LOG_MIN_ISR: 1
      KAFKA_GROUP_INITIAL_REBALANCE_DELAY_MS: 0
      KAFKA_AUTO_CREATE_TOPICS_ENABLE: "true"
    networks: [backend]

networks:
  backend:
    driver: bridge
```

### Option B: Kafka with KRaft (modern, recommended, no ZooKeeper)
`apache/kafka:4.4.0`: one container acting as both **broker** and **controller**.
```yaml
services:
  kafka:
    image: apache/kafka:4.4.0
    container_name: kafka
    ports:
      - "9092:9092"
    environment:
      KAFKA_NODE_ID: 1
      KAFKA_PROCESS_ROLES: broker,controller        # combined mode (fine for dev)
      KAFKA_LISTENERS: PLAINTEXT://:29092,CONTROLLER://:9093,PLAINTEXT_HOST://:9092
      KAFKA_ADVERTISED_LISTENERS: PLAINTEXT://kafka:29092,PLAINTEXT_HOST://localhost:9092
      KAFKA_LISTENER_SECURITY_PROTOCOL_MAP: CONTROLLER:PLAINTEXT,PLAINTEXT:PLAINTEXT,PLAINTEXT_HOST:PLAINTEXT
      KAFKA_CONTROLLER_LISTENER_NAMES: CONTROLLER
      KAFKA_CONTROLLER_QUORUM_VOTERS: 1@kafka:9093
      KAFKA_INTER_BROKER_LISTENER_NAME: PLAINTEXT
      KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 1
      KAFKA_TRANSACTION_STATE_LOG_REPLICATION_FACTOR: 1
      KAFKA_TRANSACTION_STATE_LOG_MIN_ISR: 1
      KAFKA_GROUP_INITIAL_REBALANCE_DELAY_MS: 0
      KAFKA_NUM_PARTITIONS: 3                       # default partitions for auto-created topics
    volumes:
      - kafka-data:/var/lib/kafka/data
    healthcheck:
      test: ["CMD-SHELL", "/opt/kafka/bin/kafka-broker-api-versions.sh --bootstrap-server localhost:9092 > /dev/null 2>&1"]
      interval: 10s
      timeout: 10s
      retries: 10
    networks: [backend]

  kafka-ui:                                         # optional web UI: http://localhost:8090
    image: kafbat/kafka-ui:latest
    container_name: kafka-ui
    ports:
      - "8090:8080"
    environment:
      KAFKA_CLUSTERS_0_NAME: local
      KAFKA_CLUSTERS_0_BOOTSTRAPSERVERS: kafka:29092
    depends_on: [kafka]
    networks: [backend]

volumes:
  kafka-data:

networks:
  backend:
    driver: bridge
```

### Understanding listeners (the #1 Kafka-in-Docker problem)
A client first connects to a **bootstrap server**, and Kafka replies with **advertised listener** addresses that the client must use from then on. The advertised address must be **reachable from where the client runs**:

```
App on your PC (IntelliJ)           ──► localhost:9092 ──► Kafka advertises "localhost:9092"  ✅
App in another container (Compose)  ──► kafka:29092    ──► Kafka advertises "kafka:29092"     ✅
App in a container using localhost:9092                ──► "localhost" = its own container    ❌
```
| Listener | Address | Used by |
|---|---|---|
| `PLAINTEXT` | `kafka:29092` | Containers on the Docker network (your services in Compose) |
| `PLAINTEXT_HOST` | `localhost:9092` | Apps and tools running on your PC |
| `CONTROLLER` (KRaft) | `kafka:9093` | Internal controller quorum |

So: **`spring.kafka.bootstrap-servers=localhost:9092`** when running in IntelliJ, **`kafka:29092`** when running inside Docker Compose.

### Start and test
```powershell
docker compose up -d kafka kafka-ui
docker compose ps

# create a topic
docker exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --create --topic user-events --partitions 3 --replication-factor 1

# terminal 1: consumer
docker exec -it kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic user-events --from-beginning

# terminal 2: producer (type messages, Enter to send)
docker exec -it kafka /opt/kafka/bin/kafka-console-producer.sh --bootstrap-server localhost:9092 --topic user-events
```
Kafka UI at http://localhost:8090 shows brokers, topics, partitions, messages and consumer groups.

---

## 7. Building a Spring Boot Kafka Producer

### 1. Dependency
```gradle
dependencies {
    implementation 'org.springframework.boot:spring-boot-starter-web'
    implementation 'org.springframework.boot:spring-boot-starter-kafka'     // Spring Boot 4 (Spring Kafka 4.2)
    testImplementation 'org.springframework.kafka:spring-kafka-test'       // @EmbeddedKafka
}
```
(Spring Boot 3: `implementation 'org.springframework.kafka:spring-kafka'`.)

### 2. Configuration
`application.yml`:
```yaml
spring:
  kafka:
    bootstrap-servers: ${KAFKA_BOOTSTRAP_SERVERS:localhost:9092}
    producer:
      key-serializer: org.apache.kafka.common.serialization.StringSerializer
      value-serializer: org.springframework.kafka.support.serializer.JacksonJsonSerializer
      acks: all
      retries: 3
      properties:
        enable.idempotence: true
        linger.ms: 5                         # wait up to 5 ms to batch messages
        spring.json.add.type.headers: false  # don't add Java class name headers (decouples services)
```
| Property | Meaning |
|---|---|
| `bootstrap-servers` | Broker address(es) |
| `key-serializer` / `value-serializer` | Convert key/value objects to bytes |
| `acks` | Durability (`all` recommended) |
| `retries` | Retry on temporary failures |
| `enable.idempotence` | No duplicates from retries |
| `linger.ms`, `batch.size`, `compression-type` | Throughput tuning |

**Serializers:**
| Data | Serializer |
|---|---|
| `String` | `StringSerializer` |
| Java object → JSON | **`JacksonJsonSerializer`** (Spring Kafka 4, Jackson 3) |
| Avro / Protobuf | Confluent `KafkaAvroSerializer` / `KafkaProtobufSerializer` + Schema Registry |
| Bytes | `ByteArraySerializer` |

### 3. Create the topic from code (optional)
Spring Boot's `KafkaAdmin` creates `NewTopic` beans at startup (if they don't exist):
```java
@Configuration
public class KafkaTopicConfig {

    public static final String USER_EVENTS = "user-events";

    @Bean
    public NewTopic userEventsTopic() {
        return TopicBuilder.name(USER_EVENTS)
                .partitions(3)
                .replicas(1)                 // 1 for a single dev broker; 3 in production
                .config(TopicConfig.RETENTION_MS_CONFIG, String.valueOf(Duration.ofDays(7).toMillis()))
                .build();
    }
}
```

### 4. Event class (message payload)
```java
public record UserCreatedEvent(
        Long userId,
        String name,
        String email,
        Instant createdAt) {}
```

### 5. Producer service with `KafkaTemplate`
**`KafkaTemplate<K, V>`** is Spring's high-level API for sending messages (auto-configured from the properties above).
```java
@Service
public class UserEventProducer {

    private static final Logger log = LoggerFactory.getLogger(UserEventProducer.class);
    private final KafkaTemplate<String, UserCreatedEvent> kafkaTemplate;

    public UserEventProducer(KafkaTemplate<String, UserCreatedEvent> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishUserCreated(UserCreatedEvent event) {
        String key = String.valueOf(event.userId());          // same user → same partition → ordered

        kafkaTemplate.send(KafkaTopicConfig.USER_EVENTS, key, event)   // asynchronous
                .whenComplete((result, ex) -> {
                    if (ex == null) {
                        RecordMetadata md = result.getRecordMetadata();
                        log.info("Sent UserCreated user={} → topic={} partition={} offset={}",
                                event.userId(), md.topic(), md.partition(), md.offset());
                    } else {
                        log.error("Failed to send UserCreated user={}", event.userId(), ex);
                    }
                });
    }
}
```
`send(...)` returns a **`CompletableFuture<SendResult<K, V>>`**: non-blocking. Use `.get()` only if you must wait (synchronous send).

`send` variants:
| Method | Use |
|---|---|
| `send(topic, value)` | No key (spread across partitions) |
| `send(topic, key, value)` | With key (ordering per key) |
| `send(topic, partition, key, value)` | Explicit partition |
| `send(ProducerRecord)` | Full control (headers, timestamp) |
| `send(Message<?>)` | Spring `Message` with headers (`KafkaHeaders.TOPIC`, `KafkaHeaders.KEY`) |

With custom headers:
```java
ProducerRecord<String, UserCreatedEvent> record = new ProducerRecord<>(USER_EVENTS, key, event);
record.headers().add("eventType", "UserCreated".getBytes(StandardCharsets.UTF_8));
kafkaTemplate.send(record);
```

### 6. Trigger it from a REST endpoint
```java
@RestController
@RequestMapping("/users")
public class UserController {

    private final UserEventProducer producer;

    public UserController(UserEventProducer producer) { this.producer = producer; }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, Object> create(@RequestBody CreateUserRequest request) {
        Long id = ThreadLocalRandom.current().nextLong(1000, 9999);      // (would be saved in DB)
        producer.publishUserCreated(new UserCreatedEvent(id, request.name(), request.email(), Instant.now()));
        return Map.of("id", id, "status", "UserCreated event published");
    }
}
```
```powershell
Invoke-RestMethod -Method Post http://localhost:8081/users -ContentType 'application/json' `
  -Body '{"name":"Alice","email":"alice@mail.com"}'
```
Message in Kafka:
```
key:   "4821"
value: {"userId":4821,"name":"Alice","email":"alice@mail.com","createdAt":"2026-12-05T10:15:00Z"}
```

> **Reliability tip:** saving to the DB and publishing to Kafka are two separate systems; one can succeed while the other fails. For critical events, use the **Transactional Outbox pattern** (save the event in an `outbox` table in the same DB transaction, then publish it), or publish after commit with `@TransactionalEventListener(phase = AFTER_COMMIT)`.

---

## 8. Building a Spring Boot Kafka Consumer

Usually a **different service** (e.g., `notification-service`) consumes the events.

### 1. Dependency
```gradle
implementation 'org.springframework.boot:spring-boot-starter-kafka'
```

### 2. Configuration
```yaml
spring:
  kafka:
    bootstrap-servers: ${KAFKA_BOOTSTRAP_SERVERS:localhost:9092}
    consumer:
      group-id: notification-service           # consumer group
      auto-offset-reset: earliest              # no committed offset yet → start from the beginning
      key-deserializer: org.apache.kafka.common.serialization.StringDeserializer
      value-deserializer: org.springframework.kafka.support.serializer.ErrorHandlingDeserializer
      properties:
        spring.deserializer.value.delegate.class: org.springframework.kafka.support.serializer.JacksonJsonDeserializer
        spring.json.trusted.packages: "com.lsb.*"                          # allowed packages for JSON
        spring.json.value.default.type: com.lsb.notification.event.UserCreatedEvent   # target type (no type headers)
    listener:
      ack-mode: record                         # commit offset after each record is processed
      concurrency: 3                           # 3 consumer threads (≤ number of partitions)
```
| Property | Meaning |
|---|---|
| `group-id` | Consumer group: instances with the same ID share partitions |
| `auto-offset-reset` | `earliest` / `latest` when no committed offset |
| `ErrorHandlingDeserializer` | Wraps the real deserializer; a malformed message doesn't crash the consumer in an endless loop ("poison pill") |
| `spring.json.trusted.packages` | Security: only these packages may be deserialized |
| `spring.json.value.default.type` | Class to deserialize into when the producer sends no type headers |
| `listener.concurrency` | Number of consumer threads |
| `listener.ack-mode` | When offsets are committed: `batch` (default), `record`, `manual`, `manual_immediate` |

The consumer has its **own copy** of the event class (same JSON fields, its own package). Services share the **message format**, not Java classes:
```java
package com.lsb.notification.event;

public record UserCreatedEvent(Long userId, String name, String email, Instant createdAt) {}
```

### 3. `@KafkaListener`
```java
@Component
public class UserEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(UserEventConsumer.class);

    @KafkaListener(topics = "user-events", groupId = "notification-service")
    public void onUserCreated(UserCreatedEvent event) {
        log.info("📧 Sending welcome email to {} <{}>", event.name(), event.email());
    }
}
```
That's all: Spring creates the consumer, subscribes, polls in a loop, deserializes, calls your method and commits offsets.

**Access metadata** (key, partition, offset, headers):
```java
@KafkaListener(topics = "user-events", groupId = "notification-service")
public void onUserCreated(@Payload UserCreatedEvent event,
                          @Header(KafkaHeaders.RECEIVED_KEY) String key,
                          @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
                          @Header(KafkaHeaders.OFFSET) long offset) {
    log.info("key={} partition={} offset={} event={}", key, partition, offset, event);
}

// or the raw record
@KafkaListener(topics = "user-events", groupId = "audit-service")
public void audit(ConsumerRecord<String, UserCreatedEvent> record) {
    log.info("{}-{}@{}: {}", record.topic(), record.partition(), record.offset(), record.value());
}
```

**`@KafkaListener` attributes:**
| Attribute | Purpose |
|---|---|
| `topics` / `topicPattern` | Topic names / regex (`"user-.*"`) |
| `groupId` | Consumer group (overrides `spring.kafka.consumer.group-id`) |
| `concurrency` | Threads for this listener |
| `id` | Listener ID (to start/stop via `KafkaListenerEndpointRegistry`) |
| `topicPartitions` | Read specific partitions/offsets |
| `containerFactory` | Custom container factory bean |
| `properties` | Override consumer properties |
| `batch` | Receive `List<...>` per poll |

**Two consumer groups → both get every message:**
```java
@KafkaListener(topics = "user-events", groupId = "notification-service")
public void sendEmail(UserCreatedEvent e) { ... }

@KafkaListener(topics = "user-events", groupId = "analytics-service")
public void updateStats(UserCreatedEvent e) { ... }
```

### 4. Error handling, retries and Dead Letter Topic
If the listener throws, Spring Kafka's **`DefaultErrorHandler`** retries the record (default: 9 retries, no delay), then logs and skips it.

Send failed records to a **Dead Letter Topic (DLT)** after retries:
```java
@Configuration
public class KafkaErrorConfig {

    @Bean
    public DefaultErrorHandler errorHandler(KafkaTemplate<Object, Object> template) {
        var recoverer = new DeadLetterPublishingRecoverer(template);          // → topic "user-events-dlt"
        var backOff = new ExponentialBackOff(1000L, 2.0);                     // 1s, 2s, 4s...
        backOff.setMaxElapsedTime(10_000L);
        var handler = new DefaultErrorHandler(recoverer, backOff);
        handler.addNotRetryableExceptions(IllegalArgumentException.class);    // bad data: don't retry
        return handler;
    }
}
```
Spring Boot applies a `DefaultErrorHandler` bean to the auto-configured listener container factory.

Or **non-blocking retries** with retry topics (the main topic keeps flowing while failed records wait in retry topics):
```java
@RetryableTopic(attempts = "4", backoff = @Backoff(delay = 1000, multiplier = 2.0))
@KafkaListener(topics = "user-events", groupId = "notification-service")
public void onUserCreated(UserCreatedEvent event) {
    emailService.sendWelcome(event);          // throws → retried via user-events-retry-0, -1, ... then -dlt
}

@DltHandler
public void onDlt(UserCreatedEvent event, @Header(KafkaHeaders.EXCEPTION_MESSAGE) String error) {
    log.error("Giving up on {}: {}", event, error);
}
```

### 5. Manual acknowledgment (commit only after success)
```yaml
spring:
  kafka:
    listener:
      ack-mode: manual
```
```java
@KafkaListener(topics = "user-events", groupId = "notification-service")
public void onUserCreated(UserCreatedEvent event, Acknowledgment ack) {
    emailService.sendWelcome(event);
    ack.acknowledge();                 // commit offset now
}
```

### Delivery semantics and idempotent consumers
| Semantics | Meaning | How |
|---|---|---|
| At most once | May lose, never duplicate | Commit before processing |
| **At least once** (default) | Never lose, **may duplicate** | Commit after processing |
| Exactly once | No loss, no duplicates | Kafka transactions (`transactional.id`, `isolation.level=read_committed`), within Kafka |

Because duplicates are possible, make consumers **idempotent**: processing the same event twice has the same effect (e.g., store processed event IDs, use upserts).

### 6. Testing with Embedded Kafka
```java
@SpringBootTest(properties = "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}")
@EmbeddedKafka(partitions = 1, topics = "user-events")
class UserEventFlowTest {

    @Autowired UserEventProducer producer;
    @MockitoSpyBean UserEventConsumer consumer;

    @Test
    void publishedEventIsConsumed() {
        var event = new UserCreatedEvent(1L, "Alice", "alice@mail.com", Instant.now());
        producer.publishUserCreated(event);

        verify(consumer, timeout(10_000)).onUserCreated(any());
    }
}
```
Or **Testcontainers** with a real Kafka container (`org.testcontainers:kafka` + `@ServiceConnection`).

---

## 9. Kafka in This Project

```
                        POST /users
                            │
                            ▼
                   ┌─────────────────┐   UserCreatedEvent    ┌──────────────┐
                   │  user-service   │ ───── (key=userId) ──►│    Kafka     │ topic: user-events (3 partitions)
                   │   (producer)    │                       │  (KRaft)     │
                   └─────────────────┘                       └──────┬───────┘
                                                                    │
                                    ┌───────────────────────────────┴───────────────┐
                                    ▼ group: notification-service                  ▼ group: spring-microservice
                          ┌──────────────────────┐                      ┌────────────────────────┐
                          │ notification-service │  "send welcome email"│  spring-microservice   │ "update cache/stats"
                          │ (consumer, new)      │                      │  (consumer)            │
                          └──────────────────────┘                      └────────────────────────┘
```

| Step | Change |
|---|---|
| 1 | `docker-compose.yml`: add `kafka` (`apache/kafka:4.4.0`, KRaft) + optional `kafka-ui` |
| 2 | `user service`: add `spring-boot-starter-kafka`; `NewTopic` bean; `UserCreatedEvent`; `UserEventProducer`; `POST /users` publishes the event |
| 3 | Consumer: either the root `spring-microservice` or a new `notification-service` with `@KafkaListener(groupId = ...)` |
| 4 | Env: `KAFKA_BOOTSTRAP_SERVERS=kafka:29092` in Compose (`localhost:9092` when running from IntelliJ) |
| 5 | Test: POST a user → see the consumer log + the message in Kafka UI (http://localhost:8090) |

Kafka needs **no Spring Cloud BOM**: `spring-boot-starter-kafka` is part of Spring Boot 4.2. (For a broker-independent abstraction, see Spring Cloud Stream.)

See also: [Microservices.md](Microservices.md) (orchestration vs. choreography, Saga) · [Docker-Compose.md](Docker-Compose.md) · [Spring-Cloud-Config.md](Spring-Cloud-Config.md)
