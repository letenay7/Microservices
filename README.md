# Microservices Architecture Backend

A modern, scalable microservices-base backend built with **Java 21**, **Spring Boot 4**, and **Maven**.

## ️Services

* **Product (`product`)**: Handles product catalog CRUD operations, backed by **PostgreSQL** for persistent storage and **Redis** for high-performance caching.
* **Auth (`auth`)**: Identity management, registration, and JWT token issuance.
* **Api gateway (`api-gateway`)**: Routing, Global JWT Filter, Rate limiter.
* **Order (`order`)** Feign client, asynchronous messaging (Kafka), Transaction management. 

---

## 🛠️ Tech Stack & Key Technologies

* **Language**: Java 21
* **Framework**: Spring Boot 4.1.1
* **Build Tool**: Apache Maven (Multi-module project)
* **Database**: PostgreSQL 15
* **Cache**: Redis 7 
* **Testing**: JUnit 5, MockMvc, Testcontainers (PostgreSQL & Redis, Kafka)
* **Containerization**: Docker & Docker Compose

---

## 🚀 Getting Started

### Prerequisites

Ensure you have the following installed locally:
* [JDK 21]
* [Docker Desktop] 

---

Clone this repository
```
git clone https://github.com/letenay7/Microservices.git
```
Then run `start.bat` on Windows or `start.sh` on Linux.

To stop the application run `stop.bat` on Windows or `stop.sh` on Linux.

Please refer to:
* [Dummy init script](dummy_init.sql) for database setup
* [Environment variables](dummy.env)  Required env variables
* [Spring dotenv dependency by Paul Schwarz](https://github.com/paulschwarz/spring-dotenv) to configure Spring Boot env variables

### AI Usage
Artificial intelligence was used during development this project. 
Please read [Agents.md file](AGENTS.md) for details.
