# LabVault

**A Spring Boot REST API for university laboratory and equipment management.**

LabVault is a backend application designed to simplify how universities manage laboratory resources and equipment borrowing.

It allows students and researchers to discover laboratory equipment, submit borrowing requests, and track their bookings. Administrators can manage laboratories, maintain equipment records, and approve or reject borrowing requests.

The project focuses on building a secure, maintainable, and database-backed REST API using modern Java and Spring Boot practices.

## ✨ Key Features

- **Laboratory Management** – Create, manage, and browse university laboratories.
- **Equipment Management** – Register equipment, associate it with laboratories, and manage its availability status.
- **Equipment Booking** – Allow students and researchers to request equipment for specific time periods.
- **Booking Management** – Track booking requests and their statuses, including pending, approved, rejected, and cancelled.
- **Role-Based Access Control** – Separate permissions for regular users and administrators.
- **Booking Ownership** – Ensure users can access and manage only their own bookings.
- **Input Validation** – Validate incoming requests and enforce business rules.
- **RESTful API** – Provide structured JSON responses through versioned API endpoints.

## 👥 User Roles

| Role      | Capabilities                                                                                                      |
| --------- | ----------------------------------------------------------------------------------------------------------------- |
| **User**  | Browse laboratories and equipment, request bookings, view personal booking history, and cancel eligible bookings. |
| **Admin** | Manage laboratories and equipment, review booking requests, and approve or reject them.                           |

## ⚙️ Technology Stack

| Category          | Technology                 |
| ----------------- | -------------------------- |
| Language          | Java 25                    |
| Framework         | Spring Boot 4              |
| Build Tool        | Maven                      |
| Database          | PostgreSQL                 |
| ORM / Persistence | Spring Data JPA, Hibernate |
| Security          | Spring Security            |
| API               | REST, JSON, Spring MVC     |
| Testing           | JUnit 5, Spring Testing    |

## 🏗️ Application Architecture

LabVault follows a **Modular Monolith Architecture**.

The application is built as a single Spring Boot application with clearly separated responsibilities, making it easier to maintain, test, and extend.

The main application layers are:

- **Controller Layer** – Handles HTTP requests and API responses.
- **Service Layer** – Contains business logic and application workflows.
- **Repository Layer** – Manages database operations using Spring Data JPA.
- **Domain Layer** – Represents core business entities and their relationships.
- **Security Layer** – Handles authentication and authorization.

## 🔄 How It Works

The primary equipment borrowing workflow:

1. An administrator creates a laboratory.
2. Equipment is registered under the laboratory.
3. Students and researchers browse available equipment.
4. A user submits a booking request for a specific time period.
5. The request is stored with a `PENDING` status.
6. An administrator reviews and approves or rejects the request.
7. The user can track the booking status and manage eligible bookings.

## 🗄️ Core Domain Entities

LabVault starts with four primary entities:

| Entity      | Description                                              |
| ----------- | -------------------------------------------------------- |
| `User`      | Represents students, researchers, and administrators.    |
| `Lab`       | Stores laboratory information.                           |
| `Equipment` | Represents equipment belonging to a laboratory.          |
| `Booking`   | Tracks equipment borrowing requests and their lifecycle. |

## 🔐 Security & Business Rules

Security and data integrity are important parts of LabVault.

- Only administrators can manage laboratories and equipment.
- Only authenticated users can create booking requests.
- Users cannot access or cancel another user's bookings.
- Only administrators can approve or reject booking requests.
- Users cannot assign themselves administrator privileges.
- Booking requests must have valid time periods and state transitions.
- Equipment under maintenance or marked as retired cannot be booked.

## 🚀 Project Goals

LabVault is being developed with a focus on practical backend engineering:

- Clean architecture and separation of concerns.
- Secure API development.
- Relational database design and persistence.
- Transaction management and data consistency.
- Maintainable and testable business logic.
- Production-minded Spring Boot development.

The project will evolve incrementally as additional capabilities are introduced.

## 📌 Project Status

**Under Development**

Features and implementation details will be updated as the project progresses.

---

**Built with Java & Spring Boot.**
