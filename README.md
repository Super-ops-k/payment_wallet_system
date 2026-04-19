# 💳 Distributed Payment Wallet System

A production-grade, event-driven microservices ecosystem built to handle secure financial transactions, peer-to-peer transfers, and asynchronous data processing. This project demonstrates Cloud-Native patterns, distributed system integrity, API fault tolerance, and container orchestration.

---

## 🏗 System Architecture & Flow

This system utilizes a **Database-per-Service** pattern (via isolated schemas) and an **Event-Driven Architecture** to ensure loose coupling and high availability.

1. **User Registration:** The `user-service` processes new user registrations, saves them to `user_db`, and publishes a `UserCreatedEvent` to the message broker.
2. **Asynchronous Wallet Creation:** The `wallet-service` acts as a consumer, listening for new user events. Upon receipt, it automatically initializes a default wallet in `wallet_db`.
3. **P2P Transactions:** Users can transfer funds to one another safely. The system handles race conditions and prevents double-spending using database-level locking.

---

## 🚀 Key SDE-2 Engineering Features

- **API Resilience & Fault Tolerance:** Integrated **Resilience4j** to protect downstream services.
  - **Rate Limiting:** Protects the `/transfer` endpoint from transactional spam and DDoS attacks by enforcing strict request windows (returns `HTTP 429 Too Many Requests`).
  - **Circuit Breaking:** Prevents cascading failures by opening the circuit during database or Kafka broker outages, enabling graceful degradation (returns `HTTP 503 Service Unavailable`).
- **Event-Driven Consistency:** Utilizes **Apache Kafka** to decouple the User and Wallet services. If the Wallet service is down, the User service continues to function, and the Wallet service processes the backlog upon recovery.
- **Concurrency Management:** Implements **Pessimistic Locking** (`SELECT FOR UPDATE`) on wallet rows to guarantee ACID compliance and prevent race conditions during simultaneous credit/debit operations.
- **Idempotent Transactions:** Transaction endpoints implement idempotency logic to safely handle network retries, ensuring users are never double-charged for a single intent.
- **Containerized Infrastructure:** Fully orchestrated using Docker Compose, injecting environment variables to manage service discovery without hardcoded localhost values.

---

## 🗺 System Access Map

Once the system is running, access the ecosystem via these local endpoints:

| Component | Access URL | Purpose |
| :--- | :--- | :--- |
| **User Service API** | `http://localhost:8081` | REST endpoints for User Management |
| **User Swagger UI** | `http://localhost:8081/swagger-ui/index.html` | Interactive API Documentation |
| **Wallet Service API**| `http://localhost:8082` | REST endpoints for Transfers |
| **Wallet Swagger UI** | `http://localhost:8082/swagger-ui/index.html` | Interactive API Documentation |
| **MySQL Database** | `localhost:3306` | Persistent Storage |
| **Kafka Broker** | `localhost:9092` | Message Broker |

---

## 🛠 Tech Stack

- **Backend:** Java 17, Spring Boot 3.x, Spring Web, Spring Data JPA
- **Fault Tolerance:** Resilience4j (RateLimiter, CircuitBreaker)
- **Message Broker:** Apache Kafka & Zookeeper
- **Database:** MySQL 8.0 (HikariCP Connection Pooling)
- **Infrastructure:** Docker, Docker Compose
- **Documentation:** OpenAPI 3.0 / Swagger

---

## 🚦 How to Run the Application

### Prerequisites
- Docker Desktop installed and running.
- Java 17+ and Maven (if running locally).
- *Ensure local Windows MySQL services are stopped to free up Port 3306.*

### Option 1: The "Production" Docker Flow (Recommended)
This boots the entire infrastructure and microservices inside isolated Docker networks.

1. **Clean and package the artifacts:**
   ```bash
   mvn clean package -DskipTests