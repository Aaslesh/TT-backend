# System Architecture & Design Guide

## Team Task Manager Backend

---

## 1. Architectural Style: Modular Monolith

The Team Task Manager backend is engineered as a **Modular Monolith** adhering to strict layered separation of concerns. While deployed and executed as a single unified Spring Boot application, internal boundaries are organized by distinct business domains:

```mermaid
flowchart TD
    Client["Client (Postman / Web App)"] -->|"HTTPS / REST (JSON)"| ControllerLayer["Controller Layer (@RestController)"]
    
    subgraph ModularMonolith["Team Task Manager Application"]
        ControllerLayer -->|"DTOs Only"| ServiceLayer["Service Layer (@Service)"]
        
        subgraph DomainModules["Business Domain Modules"]
            AuthModule["Auth & Security Module"]
            UserModule["User & Admin Module"]
            ProjectModule["Project & Member Module"]
            TaskModule["Task Management Module"]
            CommentModule["Comment Module"]
            ActivityModule["Activity Audit Module"]
            DashboardModule["Dashboard & Metrics Module"]
        end
        
        ServiceLayer --> DomainModules
        DomainModules -->|"Entities / Projections"| RepositoryLayer["Repository Layer (@Repository)"]
    end
    
    RepositoryLayer -->|"JDBC / HikariCP"| PostgresDB[("PostgreSQL Database (Flyway Managed)")]
```

### Layer Responsibilities

1. **Controller Layer (`com.taskmanager.controller` / `*.controller`)**:
   - Accepts HTTP requests, parses path/query/body parameters.
   - Validates incoming payloads using Jakarta Bean Validation (`@Valid`).
   - Delegates business execution directly to service interfaces.
   - Returns standardized `ApiResponse<T>` wrappers with appropriate HTTP status codes (200, 201, 204).
   - **Zero business logic** in controllers.

2. **Service Layer (`com.taskmanager.service` / `*.service`)**:
   - Enforces core business invariants, authorization checks, and workflow transitions.
   - Coordinates multi-entity interactions within transactional boundaries (`@Transactional`).
   - Transforms JPA entities to response DTOs using explicit, transparent mapping methods.
   - Emits audit log events to the activity module during state-modifying actions.

3. **Repository Layer (`com.taskmanager.repository` / `*.repository`)**:
   - Encapsulates database queries via Spring Data JPA `JpaRepository` and `JpaSpecificationExecutor`.
   - Utilizes native SQL and JPQL projections for complex aggregations (metrics calculations).
   - Supports safe dynamic filtering and pagination with allowlisted sort properties.

---

## 2. Package Structure & Organization

The codebase is organized into cohesive modules under `src/main/java/com/taskmanager`:

```
com.taskmanager
├── common/                  # Shared infrastructure & utilities
│   ├── config/              # Application, Clock, OpenAPI, Security beans
│   ├── dto/                 # ApiResponse, ApiErrorResponse, PagedResponse
│   ├── exception/           # Custom domain exceptions & GlobalExceptionHandler
│   └── util/                # SortValidator, SecurityUtils
├── user/                    # Authentication, Users, and Admin capabilities
│   ├── controller/          # AuthController, UserController, AdminUserController
│   ├── dto/                 # Request & Response DTOs
│   ├── entity/              # User, Role, RefreshToken
│   ├── repository/          # UserRepository, RefreshTokenRepository
│   └── service/             # AuthService, UserService, AdminUserService, JwtService, RefreshTokenService
├── project/                 # Project workspace and membership
│   ├── controller/          # ProjectController, ProjectMemberController
│   ├── dto/                 # ProjectRequest, ProjectResponse, Member DTOs
│   ├── entity/              # Project, ProjectMember
│   ├── repository/          # ProjectRepository, ProjectMemberRepository
│   └── service/             # ProjectService, ProjectMemberService
├── task/                    # Task lifecycle, assignment, overdue logic
│   ├── controller/          # TaskController, ProjectTaskController
│   ├── dto/                 # TaskRequest, TaskResponse, TaskStatusUpdateRequest
│   ├── entity/              # Task, TaskStatus, TaskPriority
│   ├── repository/          # TaskRepository, TaskSpecification, TaskMetricsProjection
│   └── service/             # TaskService
├── comment/                 # Task discussions & moderation
│   ├── controller/          # CommentController
│   ├── dto/                 # CommentRequest, CommentResponse
│   ├── entity/              # Comment
│   ├── repository/          # CommentRepository
│   └── service/             # CommentService
├── activity/                # Audit history logging
│   ├── controller/          # ActivityController
│   ├── dto/                 # ActivityResponse
│   ├── entity/              # TaskActivity, ActivityAction
│   ├── repository/          # TaskActivityRepository
│   └── service/             # ActivityService
└── dashboard/               # Performance analytics & metrics
    ├── controller/          # DashboardController
    ├── dto/                 # DashboardSummaryResponse, ProjectStatisticsResponse
    └── service/             # DashboardService
```

---

## 3. Security & Authentication Architecture

### Dual-Token Architecture

Authentication uses stateless JWT access tokens combined with persistent, single-use refresh tokens:

```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant AuthController
    participant AuthService
    participant JwtService
    participant RefreshTokenService
    participant PostgresDB

    Client->>AuthController: POST /api/v1/auth/login (email, password)
    AuthController->>AuthService: login(LoginRequest)
    AuthService->>PostgresDB: Find active user by email & verify BCrypt hash
    AuthService->>JwtService: generateAccessToken(userPrincipal)
    JwtService-->>AuthService: Short-lived Access Token (15 min)
    AuthService->>RefreshTokenService: createRefreshToken(user)
    RefreshTokenService->>PostgresDB: Persist secure UUID token with expiry (7 days)
    RefreshTokenService-->>AuthService: Refresh Token
    AuthService-->>AuthController: AuthResponse (access_token, refresh_token)
    AuthController-->>Client: 200 OK with AuthResponse

    Note over Client,PostgresDB: Subsequent Authenticated Requests
    Client->>AuthController: GET /api/v1/projects (Authorization: Bearer <access_token>)
    AuthController-->>Client: 200 OK (Filtered Projects)

    Note over Client,PostgresDB: Access Token Expired - Token Refresh Flow
    Client->>AuthController: POST /api/v1/auth/refresh-token (refresh_token)
    AuthController->>AuthService: refreshToken(RefreshTokenRequest)
    AuthService->>RefreshTokenService: verifyAndRotate(refreshToken)
    RefreshTokenService->>PostgresDB: Validate & DELETE old refresh token
    RefreshTokenService->>PostgresDB: Save NEW rotated refresh token
    AuthService->>JwtService: generateAccessToken(userPrincipal)
    AuthService-->>Client: 200 OK with New Access & Refresh Tokens
```

### Security Details

- **Access Token**: Stateless HMAC-SHA256 JWT, signed with a 256-bit secret, containing subject (`email`), user ID, and `role` claims. Expiration defaults to 15 minutes (`900,000 ms`).
- **Refresh Token**: Stored in the `refresh_tokens` database table with foreign key to `users`. Single-use rotation ensures that each refresh operation immediately revokes the old token and issues a new one. Revoked upon logout.
- **Password Protection**: BCrypt hashing with strong default work factor. Passwords are never logged or returned in DTOs.
- **Admin Bootstrapping**: `AdminBootstrapRunner` runs on application startup (`ApplicationRunner`). If no admin user exists, it seeds the administrator using `INITIAL_ADMIN_EMAIL`, `INITIAL_ADMIN_PASSWORD`, and `INITIAL_ADMIN_NAME` from environment variables, preventing hardcoded credentials.

---

## 4. Transaction Boundaries & Audit History

### Transaction Strategy

- Modifying operations across services use `@Transactional(rollbackFor = Exception.class)`.
- Read operations use `@Transactional(readOnly = true)` for performance and Hibernate query optimization.
- Open-Session-in-View (`spring.jpa.open-in-view`) is disabled (`false`) to prevent hidden N+1 queries during response rendering and enforce clean boundary separation.

### Unified Audit Trail Pattern

Task actions (creation, status update, field modification, assignment changes, comments, deletions) generate append-only audit records in `task_activity`:

```
User Action ──► TaskService ──► Save Task Update
                     │
                     └──► ActivityService.logActivity() ──► Save TaskActivity (Same Transaction)
```

Because activity logging is invoked within the same database transaction, changes and audit history are atomic: if either operation fails, the entire transaction rolls back.

---

## 5. Temporal & Timezone Strategy

- **Temporal Types**:
  - `java.time.LocalDate` is used for date-only business attributes (`startDate`, `deadline`, `dueDate`).
  - `java.time.Instant` is used for audit and creation timestamps (`createdAt`, `updatedAt`, `deletedAt`, `revokedAt`).
- **Timezone Injectability**:
  - A singleton `Clock` bean is defined in `ApplicationConfig` configured to `ZoneId.of(app.timezone)` (defaults to `Asia/Kolkata`).
  - Calculating `currentBusinessDate` uses `LocalDate.now(clock)`.
  - In unit tests, a fixed clock (`Clock.fixed(...)`) is injected to simulate any date, ensuring deterministic overdue calculations.

---

## 6. Dynamic Filtering & Overdue Logic

### Dynamic Specifications

Tasks are queried dynamically through Spring Data JPA Specifications (`TaskSpecification`):
- Filter by `projectId`.
- Filter by `status` (or exclude `deletedAt IS NOT NULL`).
- Filter by `priority`.
- Filter by `assignedToId`.
- Search query matching title or description (`LIKE %term%`).
- Dynamic `overdue` filter:
  ```sql
  WHERE due_date < :currentDate 
    AND status != 'DONE' 
    AND deleted_at IS NULL
  ```

### Aggregations & Dashboard Queries

Rather than loading large entity collections into memory, dashboard metrics are executed in PostgreSQL using conditional aggregation queries defined in `TaskRepository` (`calculateGlobalMetrics`, `calculateMetricsForProjects`, `calculateMetricsForProject`):

```sql
SELECT 
    COUNT(*) as totalTasks,
    COUNT(CASE WHEN status = 'TODO' THEN 1 END) as todoTasks,
    COUNT(CASE WHEN status = 'IN_PROGRESS' THEN 1 END) as inProgressTasks,
    COUNT(CASE WHEN status = 'DONE' THEN 1 END) as completedTasks,
    COUNT(CASE WHEN due_date < :currentDate AND status != 'DONE' THEN 1 END) as overdueTasks
FROM tasks
WHERE deleted_at IS NULL ...
```

Projections map the aggregated SQL columns directly into `TaskMetricsProjection`, ensuring high performance even with large volumes of task records.

