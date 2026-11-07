# Team Task Manager – Backend REST API

A production-grade, secure, modular REST API backend for a Team Task Manager application built with **Java 21**, **Spring Boot 3.4**, **PostgreSQL**, **Spring Security**, **JWT** (access & refresh rotation), and **Flyway**.

---

## 1. Project Overview

The **Team Task Manager** backend provides a collaborative project management workspace designed for agile engineering teams. It supports full user lifecycle management, role-based and resource-level access control, project workspaces, task assignment and status tracking, dynamic overdue calculation, task comments with admin moderation, activity audit history, and dashboard performance metrics.

### Key Architecture Highlights
- **Modular Monolith**: Clean separation of business modules (`user`, `project`, `task`, `comment`, `activity`, `dashboard`, `common`).
- **Layered Architecture**: Strict `Controller -> Service -> Repository -> Database` flow. JPA entities are never leaked through REST APIs; all inputs and outputs use validated DTOs.
- **Zero Frontend Code**: Pure REST API deliverable with interactive OpenAPI / Swagger UI documentation and complete Postman test suites.
- **Stateless Dual-Token JWT**: Short-lived access tokens (15m) combined with persistent, single-use refresh token rotation and revocation.
- **Dynamic Overdue Logic**: Evaluated on the fly in `Asia/Kolkata` timezone with no stored flags or cron dependencies.
- **Audited Task History**: Transactional audit log recording all field modifications, status transitions, and comments.

---

## 2. Technology Stack

| Component | Technology | Version |
|---|---|---|
| Language | Java | 21 (LTS) |
| Framework | Spring Boot | 3.4.2 |
| Security | Spring Security + JJWT | 0.12.6 |
| Database | PostgreSQL | 16-alpine |
| Persistence / ORM | Spring Data JPA / Hibernate | 6.6+ |
| Database Migrations | Flyway | 10.x |
| API Documentation | Springdoc OpenAPI / Swagger UI | 2.8.4 |
| Validation | Jakarta Bean Validation (Hibernate Validator) | 3.0+ |
| Testing | JUnit 5, Mockito, Spring Boot Test | Latest |
| Build Tool | Apache Maven (Maven Wrapper included) | 3.9+ |
| Containerization | Docker & Docker Compose | Multi-stage |

---

## 3. Architecture & Documentation Links

Detailed design and specification guides are available in the [`docs/`](./docs) directory:
- [**Requirements Traceability Matrix**](./docs/REQUIREMENTS.md) - Mapping of business rules to endpoints, services, queries, and tests.
- [**System Architecture Guide**](./docs/ARCHITECTURE.md) - Deep dive into modular monolith design, transaction management, and security flow.
- [**Database Design & Migrations**](./docs/DATABASE_DESIGN.md) - Complete PostgreSQL schemas, constraints, indexes, ER diagram, and Flyway history.
- [**REST API Specification**](./docs/API_SPECIFICATION.md) - Comprehensive API reference with sample payloads and HTTP status codes.
- [**Business Rules & Domain Logic**](./docs/BUSINESS_RULES.md) - Invariant rules for roles, project lifecycle, task states, and audit trails.

---

## 4. Getting Started & Setup

### Prerequisites
- **JDK 21** installed and configured (`java -version`).
- **Docker & Docker Compose** (recommended for running PostgreSQL and the app container) or a local **PostgreSQL 16** server.

### 4.1 Environment Configuration
Copy `.env.example` to create your local `.env` file or export the environment variables:

```bash
cp .env.example .env
```

| Variable | Description | Default Value |
|---|---|---|
| `DB_HOST` | PostgreSQL host | `localhost` |
| `DB_PORT` | PostgreSQL port | `5432` |
| `DB_NAME` | Database name | `team_task_manager` |
| `DB_USERNAME` | Database username | `postgres` |
| `DB_PASSWORD` | Database password | `postgres` |
| `JWT_SECRET` | 256-bit secret key for HMAC-SHA256 signing | *(See `.env.example`)* |
| `JWT_ACCESS_TOKEN_EXPIRATION` | Access token lifespan in milliseconds | `900000` (15 minutes) |
| `JWT_REFRESH_TOKEN_EXPIRATION` | Refresh token lifespan in milliseconds | `604800000` (7 days) |
| `APP_TIMEZONE` | Business timezone for due date & overdue logic | `Asia/Kolkata` |
| `INITIAL_ADMIN_EMAIL` | Bootstrap Administrator email | `admin@taskmanager.com` |
| `INITIAL_ADMIN_PASSWORD` | Bootstrap Administrator initial password | `Admin@SecurePass123!` |
| `INITIAL_ADMIN_NAME` | Bootstrap Administrator full name | `System Administrator` |

---

## 5. Running the Application

### Option A: Using Docker Compose (Recommended)
This starts both the PostgreSQL database and the multi-stage built Spring Boot backend:

```bash
docker-compose up --build -d
```
- PostgreSQL is published at `localhost:5432`.
- Backend REST API is published at `http://localhost:8080`.
- To stop the services: `docker-compose down`.

### Option B: Running Locally with Maven
1. Start PostgreSQL (e.g., via `docker-compose up -d postgres`).
2. Run database migrations and start the Spring Boot application:

**Linux / macOS:**
```bash
./mvnw spring-boot:run
```

**Windows (PowerShell / CMD):**
```cmd
mvnw.cmd spring-boot:run
```

---

## 6. Initial Administrator Bootstrap

On application startup, `AdminBootstrapRunner` checks if an administrator exists. If not, it automatically provisions the initial admin account:
- **Email**: `admin@taskmanager.com` (configurable via `INITIAL_ADMIN_EMAIL`)
- **Password**: `Admin@SecurePass123!` (configurable via `INITIAL_ADMIN_PASSWORD`)
- **Role**: `ADMIN`

> **Note**: Passwords are saved as BCrypt hashes. Credentials are never hardcoded in source code.

---

## 7. Interactive API Documentation (Swagger / OpenAPI)

Once the application is running, access the interactive Swagger UI and OpenAPI JSON endpoints:

- **Swagger UI**: [http://localhost:8080/swagger-ui/index.html](http://localhost:8080/swagger-ui/index.html)
- **OpenAPI 3.0 Specification**: [http://localhost:8080/v3/api-docs](http://localhost:8080/v3/api-docs)

You can authenticate directly in Swagger UI by clicking the **Authorize** button and pasting `Bearer <access_token>`.

---

## 8. Postman Collection & Environment

A pre-configured Postman test suite and environment are provided in the [`postman/`](./postman) directory:

1. **Environment File**: `postman/Team_Task_Manager.postman_environment.json`
2. **Collection File**: `postman/Team_Task_Manager.postman_collection.json`

### Importing & Testing with Postman
1. Open Postman.
2. Click **Import** and select both JSON files from the `postman/` folder.
3. Select the **Team Task Manager Environment** in the top right environment dropdown.
4. Run the requests in sequence:
   - **Authentication**: Execute `Admin Login` (automatically captures `jwt_token` and `refresh_token` into environment variables).
   - **Admin - Users**: Create and manage users.
   - **Projects**: Create projects, view accessible projects.
   - **Tasks**: Create tasks, filter, update statuses, calculate overdue tasks.
   - **Comments & Activity**: Post comments, view change history.
   - **Dashboard**: Retrieve aggregated team statistics.
   - **Security / Negative Tests**: Validates 401 Unauthorized, 403 Forbidden, 400 Validation Errors.

---

## 9. Running Automated Tests

The application includes comprehensive unit tests, repository specification tests, and Spring Boot integration tests verifying all business invariants, authentication guards, and database transactions:

**Run all tests:**
```bash
mvn test
```

### Test Coverage Highlights
- `AuthControllerIntegrationTest`: User registration, login, token refresh rotation, logout, inactive user rejection.
- `AdminUserControllerIntegrationTest`: Admin user management, role modification, account deactivation, authorization enforcement.
- `ProjectControllerIntegrationTest`: Project creation, creator membership, access boundaries, creator editing, admin archival/restoration.
- `ProjectMemberControllerIntegrationTest`: Member addition, active task removal guard, creator removal guard, duplicate member prevention.
- `ProjectTaskControllerIntegrationTest`: Task creation, non-member assignee rejection, archived project task guard, filtering.
- `TaskControllerIntegrationTest`: Task retrieval, updates, status transitions, soft deletion, overdue evaluation.
- `CommentControllerIntegrationTest`: Comment creation, author editing/deletion, admin moderation, archived project guard.
- `ActivityControllerIntegrationTest`: Audit trail verification on task modifications.
- `DashboardControllerIntegrationTest`: Role-scoped metric calculations and project statistics.

---

## 10. Database Migrations (Flyway)

Database schema evolution is strictly versioned and managed with Flyway. Hibernate's `ddl-auto` is set to `validate` in production, ensuring that runtime entities match the Flyway schema exactly:

```
src/main/resources/db/migration/
├── V1__create_users.sql
├── V2__create_refresh_tokens.sql
├── V3__create_projects.sql
├── V4__create_project_members.sql
├── V5__create_tasks.sql
├── V6__create_comments.sql
├── V7__create_task_activity.sql
└── V8__add_indexes_and_constraints.sql
```

---

## 11. Troubleshooting & FAQ

#### Q: How do I change the business timezone for overdue calculation?
Set the `APP_TIMEZONE` environment variable (e.g., `APP_TIMEZONE=UTC` or `APP_TIMEZONE=America/New_York`). Defaults to `Asia/Kolkata`.

#### Q: What happens when an active project is archived?
Archived projects become strictly read-only. Tasks and comments cannot be created or modified. An administrator can restore the project at any time.

#### Q: Can a user delete their own account?
No. Deactivation is managed by administrators to preserve historical task assignments, comments, and audit records.

