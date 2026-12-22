# 🎟️ ShowPass — Event Ticket Booking Platform

ShowPass is a full-stack event ticket booking platform designed to manage events, venues, ticket inventory, bookings, payments and customer experiences.

The project is being developed using **Java, Spring Boot, Angular, MongoDB, Redis and Apache Kafka**, with a focus on scalable backend architecture, secure REST APIs and event-driven communication.

> **Project status:** Initial development — Day 1 completed.

## 🚀 Technology Stack

| Layer | Technology |
|---|---|
| Frontend | Angular |
| Backend | Java 21, Spring Boot |
| API | REST API, Spring Web MVC |
| Database | MongoDB |
| Caching | Redis |
| Messaging | Apache Kafka (planned) |
| Security | Spring Security, JWT |
| API Documentation | Swagger / OpenAPI |
| Testing | JUnit 5, Mockito |
| Containerization | Docker, Docker Compose |
| Version Control | Git, GitHub |

## 🏗️ Architecture

```text
                 Angular Frontend
                        |
                        | HTTP / REST
                        v
                Spring Boot Backend
                        |
          +-------------+-------------+
          |             |             |
          v             v             v
       MongoDB        Redis        Kafka
       Database       Cache       Messaging
                                      |
                              Event Consumers
```

## ✨ Planned Features

### User Management
- Customer registration and login
- Organizer and administrator roles
- JWT-based authentication and authorization
- User profile management

### Venue Management
- Create and manage venues
- Define venue capacity
- Configure sections such as VIP and General

### Event Management
- Create and publish events
- Event scheduling and categorization
- Event lifecycle management
- Event-specific ticket pricing

### Ticket Booking
- Real-time ticket availability
- Temporary ticket holds using Redis
- Booking and order management
- Booking confirmation and cancellation

### Payment Management
- Payment processing integration
- Payment status tracking
- Refund processing
- Payment webhook handling

### Promo Code Management
- Percentage and fixed discounts
- Event-specific promo codes
- Usage limits and validity periods
- Minimum ticket quantity validation

### Advanced Features
- Dynamic ticket pricing
- Waitlist management
- Ticket transfers
- Event notifications using Kafka
- Analytics and monitoring

## 📂 Project Structure

```text
showpass/
│
├── src/
│   ├── main/
│   │   ├── java/com/showpass/
│   │   │   ├── config/
│   │   │   ├── controller/
│   │   │   ├── service/
│   │   │   ├── dto/
│   │   │   └── ShowpassApplication.java
│   │   │
│   │   └── resources/
│   │       └── application.yml
│   │
│   └── test/
│
├── docker-compose.yml
├── pom.xml
└── README.md
```

*The package structure will expand as new modules are implemented.*

## ⚙️ Local Development Setup

### Prerequisites

- Java 21
- Maven
- Docker Desktop
- IntelliJ IDEA
- Node.js and Angular CLI (for frontend development)

### 1. Clone the repository

```bash
git clone https://github.com/YOUR_USERNAME/showpass.git
cd showpass
```

### 2. Start MongoDB and Redis

```bash
docker compose up -d
```

### 3. Verify Docker containers

```bash
docker compose ps
```

### 4. Run the Spring Boot application

Using IntelliJ IDEA, run `ShowpassApplication.java`.

Or use Maven:

```bash
mvn spring-boot:run
```

The backend runs at:

```text
http://localhost:3000
```

## 🔍 API Endpoints

### Health Check

| Method | Endpoint | Description |
|---|---|---|
| GET | `/api/v1/health` | Application health check |
| GET | `/actuator/health` | Spring Boot health status |

### API Documentation

```text
http://localhost:3000/swagger-ui/index.html
```

## 🐳 Docker Services

| Service | Container | Port |
|---|---|---|
| MongoDB | showpass-mongodb | 27017 |
| Redis | showpass-redis | 6379 |

Start services:

```bash
docker compose up -d
```

Stop services:

```bash
docker compose down
```

## 📚 Development Roadmap

- [x] Day 1 — Project initialization and environment setup
- [x] MongoDB and Redis Docker setup
- [x] Initial Spring Security configuration
- [x] First REST API
- [x] Initial Git commit
- [ ] Domain modelling and MongoDB entities
- [ ] User registration and authentication
- [ ] Venue and event management
- [ ] Ticket inventory management
- [ ] Booking and order processing
- [ ] Payment and refund workflows
- [ ] Promo code validation
- [ ] Redis-based ticket reservation
- [ ] Kafka producer and consumer integration
- [ ] Angular frontend development
- [ ] Unit and integration testing
- [ ] Dockerized full-stack deployment
- [ ] CI/CD pipeline

## 🎯 Project Goals

The main objectives of ShowPass are:

- Apply real-world backend development concepts.
- Build scalable REST APIs using Spring Boot.
- Understand MongoDB data modelling and Redis caching.
- Implement event-driven architecture using Kafka.
- Practice authentication, authorization and secure API design.
- Develop a complete Angular and Spring Boot application.
- Demonstrate production-oriented coding and testing practices.

## 👨‍💻 Author

**Parthiban V**

Java Full Stack Developer | Spring Boot | Angular | MongoDB | Redis | Kafka

---

⭐ If you find this project useful, feel free to explore the code and share feedback.

**ShowPass — Discover Events. Book Tickets. Make Memories.**
