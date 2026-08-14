# Distributed Payment Wallet System

Event-driven microservices for user accounts, wallets, and peer-to-peer transfers. Users live in `user-service`; money lives in `wallet-service`. Kafka creates a wallet after registration. A web UI is served at port 3000.

**Full workings, APIs, Docker setup, local run, and troubleshooting:** see **[GUIDE.md](GUIDE.md)**.

---

## Architecture (short)

1. Register → `user_db` + Kafka `user-created-topic`
2. `wallet-service` consumes the event → zero-balance wallet in `wallet_db`
3. Add money / transfer with row locks, idempotency keys, rate limiting, and a circuit breaker

---

## Quick start (Docker)

Prerequisites: Docker Desktop running, Java 17+, Maven.

```bash
cd user-service
mvn clean package -DskipTests

cd ../wallet-service
mvn clean package -DskipTests

cd ..
docker compose up --build -d
```

Then open **http://localhost:3000**.

| Component | URL |
| --- | --- |
| Web app | http://localhost:3000 |
| User API / Swagger | http://localhost:8081/swagger-ui/index.html |
| Wallet API / Swagger | http://localhost:8082/swagger-ui/index.html |
| User MySQL | localhost:3308 |
| Wallet MySQL | localhost:3307 |
| Kafka | localhost:9092 |

Stop: `docker compose down`

---

## Tech stack

Java 17, Spring Boot 3.2, Spring Data JPA, Spring Security, Spring Kafka, Resilience4j, MySQL 8, Kafka 7.6.1, Docker Compose, Nginx UI.
