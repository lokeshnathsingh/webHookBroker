# Multi-Tenant Webhook Delivery System (Webhook Broker)

![Java](https://img.shields.io/badge/Java-21-orange?style=flat-square&logo=openjdk)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2.0-brightgreen?style=flat-square&logo=springboot)
![MySQL](https://img.shields.io/badge/MySQL-8.0-blue?style=flat-square&logo=mysql)
![Concurrency](https://img.shields.io/badge/Concurrency-Virtual%20Threads-purple?style=flat-square)

A production-grade, fault-tolerant **Multi-Tenant Webhook Delivery Engine** built with **Java 21** and **Spring Boot**. It enables SaaS platforms to ingest domain events and reliably dispatch cryptographically signed HTTP webhooks to subscriber endpoints with non-blocking concurrency, idempotency guarantees, automated exponential backoff retries, and Dead Letter Queue (DLQ) recovery.

---

## Architecture & Delivery Lifecycle

```text
[Producer Service]
       │  POST /api/events (X-API-Key + Idempotency-Key)
       ▼
┌──────────────────────────────────────────────────────────┐
│                  Webhook Broker API                      │
│  1. Authenticate Tenant via X-API-Key                    │
│  2. Deduplicate Event via Idempotency-Key                │
│  3. Persist Event & Create PENDING DeliveryAttempts      │
└──────────────────────────┬───────────────────────────────┘
                           │ Non-blocking handoff (@Async)
                           ▼
┌──────────────────────────────────────────────────────────┐
│        Java 21 Virtual Thread Dispatcher                 │
│  • Generates HMAC-SHA256 signature (X-Webhook-Signature) │
│  • Sends HTTP POST via Spring RestClient                 │
└──────────────┬───────────────────────────┬───────────────┘
               │ 2xx Success               │ 4xx/5xx or Timeout
               ▼                           ▼
       [Status: SUCCESS]           [Status: FAILED]
                                           │
                          ┌────────────────┴────────────────┐
                          │   Background Retry Scheduler    │
                          │   (Exponential Backoff Poller)  │
                          └────────────────┬────────────────┘
                                           │ Exhausted (3 attempts)
                                           ▼
                                   [Status: DLQ]
                                           │
                                           ▼
                          POST /api/dlq/{attemptId}/replay
```

---

## Key Features

- **Multi-Tenant Isolation:** Secure tenant onboarding with unique `wh_live_*` API keys (`X-API-Key`) and per-endpoint signing secrets (`whsec_*`).
- **Cryptographic Payload Verification:** Signs every outgoing JSON payload using **HMAC-SHA256** (`X-Webhook-Signature`) so downstream receivers can verify payload integrity and authenticity.
- **High-Throughput Virtual Threads:** Powered by **Java 21 Virtual Threads** (`spring.threads.virtual.enabled=true`) to handle concurrent outbound HTTP webhook deliveries without blocking servlet request threads.
- **Idempotency Protection:** Supports `Idempotency-Key` headers during event ingestion to prevent duplicate webhook dispatches on producer retries.
- **Automated Retries & Dead Letter Queue (DLQ):** Background `@Scheduled` worker polls failed attempts, retries with backoff, routes exhausted deliveries to the **DLQ**, and provides REST endpoints to inspect and manually replay failed events.
- **Built-in Mock Receiver:** Includes `/mock-receiver` (with `?fail=true` simulation mode) for end-to-end local testing of both happy-path deliveries and DLQ recovery flows.

---

## Tech Stack

- **Language & Runtime:** Java 21 (Eclipse Temurin), Project Loom Virtual Threads
- **Framework:** Spring Boot 4.2.0 (Spring Web MVC, Spring Data JPA, Spring Validation, Spring RestClient)
- **Database:** MySQL 8.0, Hibernate ORM
- **Build Tool:** Maven (`mvnw`)

---

## Database Schema Overview

| Table | Purpose |
| :--- | :--- |
| `tenants` | Stores registered organizations and their authentication `api_key`. |
| `webhook_endpoints` | Stores subscriber `target_url`, subscribed `event_types`, active status, and `secret_key`. |
| `events` | Immutable event log storing `event_type`, raw JSON `payload`, and unique `idempotency_key`. |
| `delivery_attempts` | Tracks per-endpoint delivery state (`PENDING`, `SUCCESS`, `FAILED`, `DLQ`), `attempt_count`, HTTP status, error logs, and `next_retry_at`. |

---

## API Reference

### 1. Register a Tenant
Creates a new tenant and returns an API key for authenticating subsequent requests.
- **Endpoint:** `POST /api/tenants`
- **Request Body:**
  ```json
  {
    "name": "Acme Payments"
  }
  ```
- **Response (`201 Created`):**
  ```json
  {
    "id": "7bc4f9ce-2df9-4480-9e6a-48464a1b4ab5",
    "name": "Acme Payments",
    "apiKey": "wh_live_024e5259a8e043d59a77bf5ea404f4ce"
  }
  ```

### 2. Register a Webhook Endpoint
Subscribes a target URL to specific comma-separated event types.
- **Endpoint:** `POST /api/endpoints`
- **Headers:** `X-API-Key: <your_api_key>`
- **Request Body:**
  ```json
  {
    "targetUrl": "http://localhost:8080/mock-receiver",
    "eventTypes": "payment.success,order.created"
  }
  ```
- **Response (`201 Created`):** Returns endpoint details along with the generated HMAC `secretKey` (`whsec_*`).

### 3. Publish an Event
Ingests an event and dispatches it asynchronously to all matching active endpoints.
- **Endpoint:** `POST /api/events`
- **Headers:**
  - `X-API-Key: <your_api_key>`
  - `Idempotency-Key: evt-2026-001` *(optional, recommended)*
- **Request Body:**
  ```json
  {
    "eventType": "payment.success",
    "payload": "{\"orderId\": \"ORD-123\", \"amount\": 999}"
  }
  ```
- **Response (`202 Accepted`):**
  ```json
  {
    "eventId": "4664ab6f-71f1-428b-adde-1aef4960f6cc",
    "dispatchedToEndpoints": 1,
    "status": "ACCEPTED"
  }
  ```

### 4. Inspect Dead Letter Queue (DLQ)
Lists all webhook delivery attempts that exhausted retry limits for the authenticated tenant.
- **Endpoint:** `GET /api/dlq`
- **Headers:** `X-API-Key: <your_api_key>`

### 5. Replay a DLQ Delivery
Resets attempt counters and immediately re-dispatches a failed webhook from the DLQ.
- **Endpoint:** `POST /api/dlq/{attemptId}/replay`
- **Headers:** `X-API-Key: <your_api_key>`
- **Response (`202 Accepted`):**
  ```json
  {
    "attemptId": "d9f287b9-bd99-4c2d-8a7e-ef0336651408",
    "status": "REPLAY_TRIGGERED"
  }
  ```

---

## Local Setup & Running

### Prerequisites
- Java 21+
- MySQL 8.0+

### 1. Clone the Repository
```bash
git clone [https://github.com/lokeshnathsingh/webhook-broker.git](https://github.com/lokeshnathsingh/webhook-broker.git)
cd webhook-broker
```

### 2. Configure MySQL Database
Create the database in MySQL:
```sql
CREATE DATABASE webhook_broker;
```

Set your database password via environment variable (never commit raw credentials):
```bash
# Windows PowerShell
$env:DB_PASSWORD="your_mysql_password"

# Linux / macOS
export DB_PASSWORD="your_mysql_password"
```

### 3. Run the Application
```bash
./mvnw spring-boot:run
```
The server starts on `http://localhost:8080` and automatically generates the required tables via Hibernate.

---

## Testing Retry & DLQ Recovery Locally

1. Register an endpoint pointing to the built-in failure simulator:
   `POST /api/endpoints` with `"targetUrl": "http://localhost:8080/mock-receiver?fail=true"` and `"eventTypes": "order.failed"`.
2. Publish an `order.failed` event via `POST /api/events`.
3. Observe the console logs as the dispatcher fails the initial delivery, triggers automatic retries via the background scheduler, and moves the record to `DLQ` after 3 failed attempts.
4. Fetch the failed record ID using `GET /api/dlq` and re-trigger delivery via `POST /api/dlq/{attemptId}/replay`.
