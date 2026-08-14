# Distributed Payment Wallet System — Workings and Setup Guide

This document explains **how the system works**, **what each service does**, **how data flows**, and **how to run it from scratch**.

---

## 1. What this project is

A local, Docker-based **event-driven wallet** with two Spring Boot services and a web UI:

| Piece | Role |
| --- | --- |
| `user-service` | Register / login users. Stores users in `user_db`. Publishes Kafka events when a user is created or deleted. |
| `wallet-service` | Owns wallets and money movement. Creates a wallet when it hears `user-created-topic`. Handles add-money, P2P transfer, and history. |
| `frontend` | Nginx-hosted UI at port `3000`. Proxies `/api/users` and `/api/wallets` to the backends. |
| MySQL (`db-user`, `db-wallet`) | One database per service (database-per-service). |
| ZooKeeper + Kafka | Async messaging so user creation does not wait on wallet creation. |

This is a **learning / portfolio** system: it demonstrates locking, idempotency keys, Resilience4j, and Kafka. It is **not** a production payments platform (no JWT on wallet APIs, CORS is open, Kafka payloads are plain strings).

---

## 2. Repository layout

```
payment_wallet_system/
├── docker-compose.yml          # Full stack: DBs, Kafka, services, UI
├── frontend/                   # Static UI + nginx reverse proxy
│   ├── Dockerfile
│   ├── nginx.conf
│   ├── index.html
│   ├── styles.css
│   └── app.js
├── user-service/               # Spring Boot 3.2, port 8081
├── wallet-service/             # Spring Boot 3.2, port 8082
├── README.md                   # Short overview
└── GUIDE.md                    # This file
```

Each Java service Dockerfile copies a pre-built JAR from `target/*.jar`. You must run Maven **before** `docker compose build`.

---

## 3. How it works (end to end)

### 3.1 Register a user

1. Browser (or Swagger) `POST /api/users/register` with `username`, `password`, `email`, `fullName`.
2. `user-service` hashes the password with **BCrypt**, saves the row in `user_db.users`.
3. It publishes the new numeric user id as a **string** to Kafka topic `user-created-topic`.
4. The HTTP response returns the user **without** the password (`@JsonProperty(WRITE_ONLY)`).

### 3.2 Wallet is created asynchronously

1. `wallet-service` has a `@KafkaListener` on `user-created-topic` (`UserEventListener`).
2. It inserts a wallet in `wallet_db` with `balance = 0` and `currency = INR`.
3. The UI may need **1–2 seconds** after register before `GET /api/wallets/{userId}` succeeds. If Kafka or the wallet service was down, messages stay on the topic and are processed when the consumer recovers (`auto-offset-reset: earliest` for a new consumer group).

### 3.3 Login

1. `POST /api/users/login` with `username` and `password`.
2. BCrypt `matches` is used; on success the **user object** (id, username, email, fullName) is returned so the UI can store `userId` in `localStorage`.
3. Login does **not** issue a JWT. Wallet endpoints trust the `userId` in the request body/path.

### 3.4 Add money

1. `POST /api/wallets/add-money` with `{ "userId": <id>, "amount": 100 }`.
2. The wallet row is loaded with **pessimistic write lock** (`SELECT FOR UPDATE` via `findByUserIdWithLock`).
3. Balance is increased; a `ADD_MONEY` transaction row is stored.

### 3.5 P2P transfer

1. `POST /api/wallets/transfer` with:

```json
{
  "senderId": 1,
  "receiverId": 2,
  "amount": 50.00,
  "idempotencyKey": "unique-uuid-per-intent"
}
```

2. **Rate limiter** (`walletTransfer`): 3 requests per 5 seconds; excess → HTTP 429.
3. **Circuit breaker**: if failures pile up → HTTP 503.
4. **Idempotency**: if `idempotencyKey` already exists, the service returns a duplicate message and does not debit again.
5. Both wallets are locked, sender balance is checked, then debit/credit + a `TRANSFER` audit row.

The UI generates a new UUID per click (`crypto.randomUUID()`), so a **retry of the same click** is not currently reused; the key mainly protects API clients that resend the same body.

### 3.6 History

`GET /api/wallets/history/{userId}?page=0&size=6` returns a Spring Data **page** of transactions where the user is sender or receiver, newest first.

### 3.7 Delete user (API only)

`deleteUser` in user-service publishes `user-deleted-topic`. The wallet consumer deletes that user’s wallet. There is no public delete button in the UI.

### 3.8 Frontend proxy

Nginx in `frontend/nginx.conf`:

- `/` → static files
- `/api/users/` → `http://user-service:8081/api/users/`
- `/api/wallets/` → `http://wallet-service:8082/api/wallets/`

The browser only talks to `http://localhost:3000`, so it does not need to know ports 8081/8082.

---

## 4. Ports and credentials

| Resource | Host URL / port | Inside Docker |
| --- | --- | --- |
| Web UI | http://localhost:3000 | `frontend:80` |
| User API | http://localhost:8081 | `user-service:8081` |
| Wallet API | http://localhost:8082 | `wallet-service:8082` |
| User Swagger | http://localhost:8081/swagger-ui/index.html | |
| Wallet Swagger | http://localhost:8082/swagger-ui/index.html | |
| User MySQL | localhost:**3308** | `db-user:3306` / DB `user_db` |
| Wallet MySQL | localhost:**3307** | `db-wallet:3306` / DB `wallet_db` |
| Kafka (from host) | localhost:9092 | broker advertised as `kafka:29092` to other containers |

MySQL root password (local demo only): `rootpassword`.

**Note:** User DB is on **3308**, wallet DB on **3307**. Nothing in this compose stack binds host port 3306.

---

## 5. API reference

### User service — base `http://localhost:8081`

**Register**

```http
POST /api/users/register
Content-Type: application/json

{
  "username": "salmaan",
  "password": "secret12",
  "email": "salmaan@example.com",
  "fullName": "Salmaan"
}
```

**Login**

```http
POST /api/users/login
Content-Type: application/json

{
  "username": "salmaan",
  "password": "secret12"
}
```

Success: JSON user. Failure: `401` with a text message.

### Wallet service — base `http://localhost:8082`

**Get wallet**

```http
GET /api/wallets/{userId}
```

**Add money**

```http
POST /api/wallets/add-money
Content-Type: application/json

{ "userId": 1, "amount": 500 }
```

**Transfer**

```http
POST /api/wallets/transfer
Content-Type: application/json

{
  "senderId": 1,
  "receiverId": 2,
  "amount": 25.50,
  "idempotencyKey": "intent-abc-001"
}
```

**History**

```http
GET /api/wallets/history/{userId}?page=0&size=5
```

---

## 6. Prerequisites

- **Docker Desktop** running (Linux engine). On Windows, start Docker Desktop before compose.
- **Java 17+** and **Maven 3.9+** to build JARs (Java 21 also works for compile; images run Temurin 17).
- Free ports: `3000`, `8081`, `8082`, `3307`, `3308`, `9092`.
- Stop other stacks that use those ports (old compose projects, local MySQL on 3307/3308, etc.).

---

## 7. Setup — Docker (recommended)

From the repo root (`payment_wallet_system`).

### 7.1 Build JARs

There is **no parent POM**. Package each module:

```bash
cd user-service
mvn clean package -DskipTests

cd ../wallet-service
mvn clean package -DskipTests
```

Confirm:

- `user-service/target/user-service-0.0.1-SNAPSHOT.jar`
- `wallet-service/target/wallet-service-0.0.1-SNAPSHOT.jar`

### 7.2 Start the stack

```bash
cd ..   # back to repo root
docker compose up --build -d
```

First run pulls MySQL 8, Confluent Kafka/ZooKeeper **7.6.1**, Temurin, and Nginx. That can take several minutes.

Kafka is pinned to **7.6.1** (not `latest`). Current `cp-kafka:latest` expects KRaft (`KAFKA_PROCESS_ROLES`) and will exit if you use ZooKeeper-only env vars.

MySQL services have **healthchecks**. User/wallet containers wait until `mysqladmin ping` succeeds, then Spring Boot starts.

### 7.3 Verify

```bash
docker compose ps
```

All of these should be **Up**: `db-user`, `db-wallet`, `zookeeper`, `kafka`, `user-service`, `wallet-service`, `frontend`.

Open http://localhost:3000 — register two users, wait a moment, add money on user 1, send to user 2’s id, refresh history.

### 7.4 Logs

```bash
docker compose logs -f user-service
docker compose logs -f wallet-service
docker compose logs -f kafka
```

Useful strings: `Received message from Kafka`, `Wallet successfully initialized`, `Transfer successful`.

### 7.5 Stop / reset

```bash
docker compose down
```

Wipe databases and Kafka volumes (this compose file does not declare named volumes; data lives in anonymous container volumes):

```bash
docker compose down -v
```

---

## 8. Setup — run Java locally (infra in Docker)

Useful for debugging a single service in the IDE.

1. Start only databases and Kafka:

```bash
docker compose up -d db-user db-wallet zookeeper kafka
```

2. Wait until MySQL is healthy and Kafka is listening on `9092`.

3. Run `UserServiceApplication` and `WalletServiceApplication`. They use `application.yml`:

   - User: JDBC `localhost:3308/user_db`, Kafka `localhost:9092`, port **8081**
   - Wallet: JDBC `localhost:3308/wallet_db` in the YAML file — **this host port does not match compose** (wallet DB is mapped to **3307**). For local wallet-service, set:

   `SPRING_DATASOURCE_URL=jdbc:mysql://localhost:3307/wallet_db?createDatabaseIfNotExist=true&allowPublicKeyRetrieval=true&useSSL=false`

   and `SPRING_DATASOURCE_PASSWORD=rootpassword`.

4. Open the frontend files only if you also run nginx or change `app.js` APIs to `http://localhost:8081` / `8082` (CORS is enabled on both services).

---

## 9. Using the web app

1. Open http://localhost:3000.
2. **Create account** — save the **user id** shown after login (`ID N` in the header).
3. If balance says the wallet is still being created, click **Refresh** after a second.
4. **Add money**, then **Send money** using the **receiver’s numeric user id** (not username).
5. **Sign out** clears `localStorage` key `pulse-user`.

---

## 10. Resilience settings (wallet transfer)

From `wallet-service/src/main/resources/application.yml`:

| Feature | Config | Effect |
| --- | --- | --- |
| Rate limiter | 3 calls / 5s, timeout 0s | Extra transfers fail fast with 429 |
| Circuit breaker | window 5, 50% failure, open 10s | 503 while open |

To demo 429: fire more than 3 transfers within 5 seconds (Swagger, curl, or a script).

---

## 11. Troubleshooting

| Symptom | Likely cause | Fix |
| --- | --- | --- |
| `failed to connect to the docker API` / pipe not found | Docker Desktop not running | Start Docker Desktop, wait until `docker info` shows a Server Version |
| Kafka exits: `KAFKA_PROCESS_ROLES is not set` | `cp-kafka:latest` | Use `confluentinc/cp-kafka:7.6.1` (already in compose) |
| Hibernate: unable to determine dialect / no JDBC metadata | MySQL not ready, or wrong JDBC URL | Healthchecks + `allowPublicKeyRetrieval=true&useSSL=false`; wait and `docker compose restart user-service wallet-service` |
| `COPY target/*.jar` build fails | Maven not run | `mvn clean package -DskipTests` in each service |
| Wallet not found after register | Kafka lag or listener error | Check wallet-service logs; wait and refresh |
| Port already allocated | Old container or local MySQL | `docker ps -a`, stop conflicting containers |
| Resilience4j missing version | Wallet POM | `resilience4j-spring-boot3` version `2.2.0` |
| UI loads but APIs fail | Backends still starting | Wait until Swagger on 8081 and 8082 returns 200 |

---

## 12. Design notes (honest)

**In place today**

- Database per service
- Kafka-driven wallet provisioning
- Pessimistic locking on balance updates
- Idempotency key lookup + unique column on `Transaction.idempotencyKey`
- Rate limiter and circuit breaker on transfer
- CORS for the UI; nginx path-based proxy
- BCrypt passwords; password omitted from JSON responses

**Known gaps**

- No JWT; wallet APIs are unauthenticated
- Idempotency check-then-insert is not fully race-proof under two parallel identical requests
- Register currently sends the Kafka create event twice in code
- Events are raw user-id strings, not versioned JSON
- Thin test coverage (Mockito transfer tests in wallet-service)

---

## 13. Tech stack

- Java 17 (container), Spring Boot 3.2.4, Spring Web, Spring Data JPA, Spring Security (user-service), Spring Kafka
- MySQL 8.0, Hibernate `ddl-auto: update`
- Apache Kafka + ZooKeeper (Confluent 7.6.1)
- Resilience4j 2.2.0
- OpenAPI / springdoc 2.3.0
- Docker Compose, Nginx Alpine frontend
