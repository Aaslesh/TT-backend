# Database Design & Migration Specification

## Team Task Manager Backend

---

## 1. Entity-Relationship Diagram (ERD)

```mermaid
erDiagram
    USERS ||--o{ REFRESH_TOKENS : owns
    USERS ||--o{ PROJECTS : creates
    USERS ||--o{ PROJECT_MEMBERS : assigned
    PROJECTS ||--o{ PROJECT_MEMBERS : contains
    PROJECTS ||--o{ TASKS : contains
    USERS ||--o{ TASKS : creates
    USERS ||--o{ TASKS : assigned_to
    TASKS ||--o{ COMMENTS : has
    USERS ||--o{ COMMENTS : authors
    TASKS ||--o{ TASK_ACTIVITY : tracks
    USERS ||--o{ TASK_ACTIVITY : triggered_by

    USERS {
        BIGSERIAL id PK
        VARCHAR(255) email UK
        VARCHAR(255) password_hash
        VARCHAR(100) full_name
        VARCHAR(20) role
        BOOLEAN active
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }

    REFRESH_TOKENS {
        BIGSERIAL id PK
        BIGINT user_id FK
        VARCHAR(255) token UK
        TIMESTAMP expires_at
        TIMESTAMP created_at
    }

    PROJECTS {
        BIGSERIAL id PK
        VARCHAR(150) name
        TEXT description
        VARCHAR(30) status
        DATE start_date
        DATE deadline
        BIGINT created_by FK
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }

    PROJECT_MEMBERS {
        BIGSERIAL id PK
        BIGINT project_id FK
        BIGINT user_id FK
        TIMESTAMP joined_at
    }

    TASKS {
        BIGSERIAL id PK
        BIGINT project_id FK
        VARCHAR(200) title
        TEXT description
        VARCHAR(30) status
        VARCHAR(30) priority
        DATE due_date
        BIGINT assigned_to FK
        BIGINT created_by FK
        TIMESTAMP created_at
        TIMESTAMP updated_at
        TIMESTAMP deleted_at
    }

    COMMENTS {
        BIGSERIAL id PK
        BIGINT task_id FK
        BIGINT user_id FK
        TEXT content
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }

    TASK_ACTIVITY {
        BIGSERIAL id PK
        BIGINT task_id FK
        BIGINT user_id FK
        VARCHAR(50) action
        VARCHAR(100) field_name
        TEXT old_value
        TEXT new_value
        TIMESTAMP created_at
    }
```

---

## 2. Table Specifications & Schemas

### 2.1 `users`
Stores user identity, authentication credentials, and role privileges.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Unique user identifier |
| `email` | `VARCHAR(255)` | `NOT NULL, UNIQUE` | Unique email address (case-insensitive indexing) |
| `password_hash` | `VARCHAR(255)` | `NOT NULL` | BCrypt password hash |
| `full_name` | `VARCHAR(100)` | `NOT NULL` | Display name of user |
| `role` | `VARCHAR(20)` | `NOT NULL, CHECK (role IN ('ADMIN', 'USER'))` | System role |
| `active` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` | Active/deactivated status flag |
| `created_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL DEFAULT CURRENT_TIMESTAMP` | Account creation timestamp |
| `updated_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL DEFAULT CURRENT_TIMESTAMP` | Last profile update timestamp |

### 2.2 `refresh_tokens`
Stores cryptographic refresh tokens for JWT session rotation.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Token record ID |
| `user_id` | `BIGINT` | `NOT NULL, FK -> users(id) ON DELETE CASCADE` | Associated user |
| `token` | `VARCHAR(255)` | `NOT NULL, UNIQUE` | Secure random UUID token |
| `expires_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | Expiration date/time |
| `created_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL DEFAULT CURRENT_TIMESTAMP` | Issuance timestamp |

### 2.3 `projects`
Manages collaborative projects and their operational lifecycle.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Project identifier |
| `name` | `VARCHAR(150)` | `NOT NULL` | Project name |
| `description` | `TEXT` | `NULLABLE` | Project description |
| `status` | `VARCHAR(30)` | `NOT NULL, CHECK (status IN ('ACTIVE', 'ARCHIVED'))` | Operational status |
| `start_date` | `DATE` | `NULLABLE` | Optional planned start date |
| `deadline` | `DATE` | `NULLABLE` | Optional completion deadline |
| `created_by` | `BIGINT` | `NOT NULL, FK -> users(id)` | Creator reference |
| `created_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL DEFAULT CURRENT_TIMESTAMP` | Project creation timestamp |
| `updated_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL DEFAULT CURRENT_TIMESTAMP` | Last updated timestamp |

*Constraint*: `CHECK (start_date IS NULL OR deadline IS NULL OR start_date <= deadline)`

### 2.4 `project_members`
Association table linking users to projects with membership timestamps.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Membership record ID |
| `project_id` | `BIGINT` | `NOT NULL, FK -> projects(id) ON DELETE CASCADE` | Project reference |
| `user_id` | `BIGINT` | `NOT NULL, FK -> users(id) ON DELETE CASCADE` | Member user reference |
| `joined_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL DEFAULT CURRENT_TIMESTAMP` | Membership join timestamp |

*Constraint*: `UNIQUE (project_id, user_id)` prevents duplicate memberships.

### 2.5 `tasks`
Core task entity containing workflow state, assignments, and soft deletion tracking.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Task identifier |
| `project_id` | `BIGINT` | `NOT NULL, FK -> projects(id)` | Parent project |
| `title` | `VARCHAR(200)` | `NOT NULL` | Task title |
| `description` | `TEXT` | `NULLABLE` | Detailed task description |
| `status` | `VARCHAR(30)` | `NOT NULL, CHECK (status IN ('TODO', 'IN_PROGRESS', 'DONE'))` | Workflow state |
| `priority` | `VARCHAR(30)` | `NOT NULL, CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH'))` | Urgency priority |
| `due_date` | `DATE` | `NULLABLE` | Target completion date |
| `assigned_to` | `BIGINT` | `NULLABLE, FK -> users(id)` | Optional assignee |
| `created_by` | `BIGINT` | `NOT NULL, FK -> users(id)` | Task author |
| `created_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL DEFAULT CURRENT_TIMESTAMP` | Creation timestamp |
| `updated_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL DEFAULT CURRENT_TIMESTAMP` | Last modification timestamp |
| `deleted_at` | `TIMESTAMP WITH TIME ZONE` | `NULLABLE` | Soft delete timestamp |

### 2.6 `comments`
Collaboration comments attached to specific tasks.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Comment identifier |
| `task_id` | `BIGINT` | `NOT NULL, FK -> tasks(id)` | Parent task |
| `user_id` | `BIGINT` | `NOT NULL, FK -> users(id)` | Comment author |
| `content` | `TEXT` | `NOT NULL` | Comment body |
| `created_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL DEFAULT CURRENT_TIMESTAMP` | Posted timestamp |
| `updated_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL DEFAULT CURRENT_TIMESTAMP` | Last edited timestamp |

### 2.7 `task_activity`
Immutable append-only audit trail recording chronological events on tasks.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Activity event identifier |
| `task_id` | `BIGINT` | `NOT NULL, FK -> tasks(id)` | Parent task |
| `user_id` | `BIGINT` | `NOT NULL, FK -> users(id)` | User who triggered the action |
| `action` | `VARCHAR(50)` | `NOT NULL` | Action type (e.g. `CREATED`, `STATUS_CHANGED`, `UPDATED`) |
| `field_name` | `VARCHAR(100)` | `NULLABLE` | Field that changed (if applicable) |
| `old_value` | `TEXT` | `NULLABLE` | Pre-change value |
| `new_value` | `TEXT` | `NULLABLE` | Post-change value |
| `created_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL DEFAULT CURRENT_TIMESTAMP` | Event timestamp |

---

## 3. Indexing Strategy

To guarantee high query throughput across large datasets, the following targeted indexes are defined in Flyway migration `V8`:

| Index Name | Table | Columns | Purpose |
|---|---|---|---|
| `idx_users_email` | `users` | `email` | Fast user login & lookup |
| `idx_refresh_tokens_token` | `refresh_tokens` | `token` | Instant refresh token verification |
| `idx_project_members_user` | `project_members` | `user_id, project_id` | User accessible project discovery |
| `idx_tasks_project_id` | `tasks` | `project_id, deleted_at` | Project task queries excluding deleted |
| `idx_tasks_assigned_to` | `tasks` | `assigned_to, deleted_at` | User task listings |
| `idx_tasks_status` | `tasks` | `status, deleted_at` | Status-based filtering & dashboard metrics |
| `idx_tasks_due_date` | `tasks` | `due_date, status, deleted_at` | Optimized overdue task queries |
| `idx_comments_task_id` | `comments` | `task_id, created_at` | Fast chronological comment retrieval |
| `idx_activity_task_id` | `task_activity` | `task_id, created_at DESC` | Reverse chronological audit history |

---

## 4. Soft Delete Design

Tasks implement soft deletion using an explicit `deleted_at` timestamp:
- **Query Transparency**: All normal queries, listings, and metric aggregations append `WHERE deleted_at IS NULL` via `TaskSpecification` and repository query methods.
- **Audit Preservation**: Because task rows are never physically removed with SQL `DELETE`, related `comments` and `task_activity` records retain valid foreign key references.
- **Reversibility**: Historical data remains available for auditing and analytics without data corruption.

---

## 5. Flyway Migration Version History

Database evolution is versioned strictly in `src/main/resources/db/migration`:

| Version | Script | Purpose |
|---|---|---|
| `V1` | `V1__create_users.sql` | Creates `users` table and check constraint for roles |
| `V2` | `V2__create_refresh_tokens.sql` | Creates `refresh_tokens` table with foreign key to `users` |
| `V3` | `V3__create_projects.sql` | Creates `projects` table with date validation constraint |
| `V4` | `V4__create_project_members.sql` | Creates `project_members` association table with unique constraint |
| `V5` | `V5__create_tasks.sql` | Creates `tasks` table with enums and soft delete column |
| `V6` | `V6__create_comments.sql` | Creates `comments` table with foreign keys to tasks and users |
| `V7` | `V7__create_task_activity.sql` | Creates `task_activity` audit table |
| `V8` | `V8__add_indexes_and_constraints.sql` | Adds performance indexes and foreign key references |

