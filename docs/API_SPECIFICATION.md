# REST API Specification Reference

## Team Task Manager Backend

---

## 1. Global Conventions & Envelopes

- **Base URL**: `http://localhost:8080`
- **API Prefix**: `/api/v1`
- **Content-Type**: `application/json`
- **Authentication**: `Authorization: Bearer <jwt-access-token>`

### 1.1 Success Response Envelope (`ApiResponse<T>`)

All single-resource endpoints return responses wrapped in `ApiResponse<T>`:

```json
{
  "success": true,
  "message": "Operation completed successfully",
  "data": { ... }
}
```

### 1.2 Paginated Response Envelope (`PagedResponse<T>`)

Paginated collection endpoints return results wrapped in `PagedResponse<T>`:

```json
{
  "content": [ ... ],
  "pageNumber": 0,
  "pageSize": 10,
  "totalElements": 42,
  "totalPages": 5,
  "last": false
}
```

### 1.3 Error Response Envelope (`ApiErrorResponse`)

When an error occurs, the API returns a structured error object with an appropriate HTTP status code:

```json
{
  "timestamp": "2026-11-02T08:30:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed for one or more fields",
  "path": "/api/v1/projects",
  "validationErrors": [
    {
      "field": "name",
      "rejectedValue": "",
      "message": "Project name cannot be blank"
    }
  ]
}
```

---

## 2. Authentication API (`/api/v1/auth`)

### 2.1 Register Public User
- **Method / Path**: `POST /api/v1/auth/register`
- **Access**: Public
- **Request Body**:
```json
{
  "fullName": "Jane Doe",
  "email": "jane@example.com",
  "password": "Password123!"
}
```
- **Response**: `201 Created`
```json
{
  "success": true,
  "message": "User registered successfully",
  "data": {
    "id": 2,
    "email": "jane@example.com",
    "fullName": "Jane Doe",
    "role": "USER",
    "active": true,
    "createdAt": "2026-11-02T08:30:00Z"
  }
}
```

### 2.2 Login
- **Method / Path**: `POST /api/v1/auth/login`
- **Access**: Public
- **Request Body**:
```json
{
  "email": "jane@example.com",
  "password": "Password123!"
}
```
- **Response**: `200 OK`
```json
{
  "success": true,
  "message": "Login successful",
  "data": {
    "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
    "refreshToken": "4a7f0535-cce3-4b6e-8260-2ffca1d0728c",
    "tokenType": "Bearer",
    "expiresIn": 900,
    "user": {
      "id": 2,
      "email": "jane@example.com",
      "fullName": "Jane Doe",
      "role": "USER"
    }
  }
}
```

### 2.3 Refresh Token (Single-Use Token Rotation)
- **Method / Path**: `POST /api/v1/auth/refresh-token`
- **Access**: Public
- **Request Body**:
```json
{
  "refreshToken": "4a7f0535-cce3-4b6e-8260-2ffca1d0728c"
}
```
- **Response**: `200 OK`
```json
{
  "success": true,
  "message": "Token refreshed successfully",
  "data": {
    "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
    "refreshToken": "9d8e3b1c-7f5a-4e2d-9a1b-3c4d5e6f7a8b",
    "tokenType": "Bearer",
    "expiresIn": 900
  }
}
```

### 2.4 Logout
- **Method / Path**: `POST /api/v1/auth/logout`
- **Access**: Public / Authenticated
- **Request Body**:
```json
{
  "refreshToken": "9d8e3b1c-7f5a-4e2d-9a1b-3c4d5e6f7a8b"
}
```
- **Response**: `200 OK`
```json
{
  "success": true,
  "message": "Logged out successfully",
  "data": null
}
```

---

## 3. User Profile API (`/api/v1/users/me`)

### 3.1 Get Current User Profile
- **Method / Path**: `GET /api/v1/users/me`
- **Access**: Authenticated (`ADMIN` or `USER`)
- **Response**: `200 OK` with `UserResponse`

### 3.2 Update Current User Profile
- **Method / Path**: `PUT /api/v1/users/me`
- **Access**: Authenticated
- **Request Body**:
```json
{
  "fullName": "Jane Doe Updated"
}
```
- **Response**: `200 OK` with updated `UserResponse`

### 3.3 Change Password
- **Method / Path**: `PUT /api/v1/users/me/change-password`
- **Access**: Authenticated
- **Request Body**:
```json
{
  "currentPassword": "Password123!",
  "newPassword": "NewPassword456!"
}
```
- **Response**: `200 OK`

---

## 4. Admin User Management API (`/api/v1/admin/users`)

- **Authorization**: Requires `ADMIN` role (`@PreAuthorize("hasRole('ADMIN')")`).

| Method | Path | Description | Response Status |
|---|---|---|---|
| `GET` | `/api/v1/admin/users` | List users with pagination and role/status filtering | `200 OK` |
| `GET` | `/api/v1/admin/users/{id}` | Get user details by ID | `200 OK` |
| `POST` | `/api/v1/admin/users` | Create user with explicit role (`ADMIN` or `USER`) | `201 Created` |
| `PUT` | `/api/v1/admin/users/{id}` | Update user profile info | `200 OK` |
| `PUT` | `/api/v1/admin/users/{id}/role` | Update user role (`{ "role": "ADMIN" }`) | `200 OK` |
| `PUT` | `/api/v1/admin/users/{id}/status` | Activate or deactivate user (`{ "active": false }`) | `200 OK` |

---

## 5. Project Management API (`/api/v1/projects`)

### 5.1 List Accessible Projects
- **Method / Path**: `GET /api/v1/projects?page=0&size=10&sort=createdAt,desc&status=ACTIVE`
- **Access**: `USER` (sees projects where member) or `ADMIN` (sees all)
- **Response**: `200 OK` (`PagedResponse<ProjectResponse>`)

### 5.2 Create Project
- **Method / Path**: `POST /api/v1/projects`
- **Access**: Authenticated (`USER` or `ADMIN`). Creator automatically becomes member.
- **Request Body**:
```json
{
  "name": "Backend Overhaul",
  "description": "Refactor backend API modules",
  "startDate": "2026-11-01",
  "deadline": "2026-12-31"
}
```
- **Response**: `201 Created`

### 5.3 Update Project
- **Method / Path**: `PUT /api/v1/projects/{id}`
- **Access**: Project creator or `ADMIN`. Blocked if project is archived.
- **Response**: `200 OK`

### 5.4 Archive & Restore Project
- **Method / Path**: `PUT /api/v1/projects/{id}/archive` and `PUT /api/v1/projects/{id}/restore`
- **Access**: `ADMIN` only.
- **Response**: `200 OK`

---

## 6. Project Members API (`/api/v1/projects/{projectId}/members`)

- **View Members**: `GET /api/v1/projects/{projectId}/members` (Accessible to project members and `ADMIN`)
- **Add Member**: `POST /api/v1/projects/{projectId}/members` (`ADMIN` only)
  - Payload: `{ "userId": 3 }`
  - Rejects if user inactive or already a member.
- **Remove Member**: `DELETE /api/v1/projects/{projectId}/members/{userId}` (`ADMIN` only)
  - Rejects if user is project creator.
  - Rejects if user has active assigned tasks in the project.

---

## 7. Tasks API (`/api/v1/projects/{projectId}/tasks` & `/api/v1/tasks`)

### 7.1 Create Task
- **Method / Path**: `POST /api/v1/projects/{projectId}/tasks`
- **Access**: Project members and `ADMIN`. Blocked if project is archived.
- **Request Body**:
```json
{
  "title": "Implement JWT Filter",
  "description": "Write Spring Security OncePerRequestFilter for Bearer token",
  "priority": "HIGH",
  "status": "TODO",
  "dueDate": "2026-11-15",
  "assignedToId": 2
}
```
- **Response**: `201 Created`

### 7.2 List Project Tasks
- **Method / Path**: `GET /api/v1/projects/{projectId}/tasks?status=TODO&priority=HIGH&overdue=false&page=0&size=10`
- **Access**: Project members and `ADMIN`.

### 7.3 List All Tasks (Global Search & Filtering)
- **Method / Path**: `GET /api/v1/tasks?search=JWT&priority=HIGH&overdue=true&assignedToId=2`
- **Access**: `USER` (scoped to their accessible projects) or `ADMIN` (system-wide).

### 7.4 Get Task by ID
- **Method / Path**: `GET /api/v1/tasks/{id}`
- **Access**: Project members and `ADMIN`. Returns `TaskResponse` including dynamic `overdue: true/false`.

### 7.5 Update Task
- **Method / Path**: `PUT /api/v1/tasks/{id}`
- **Access**: Project members and `ADMIN`. Assignee must belong to project. Blocked if project is archived.
- **Response**: `200 OK`

### 7.6 Update Task Status
- **Method / Path**: `PUT /api/v1/tasks/{id}/status`
- **Access**: Project members and `ADMIN`.
- **Request Body**:
```json
{
  "status": "IN_PROGRESS"
}
```
- **Response**: `200 OK` (Logs status change in activity history).

### 7.7 Delete Task (Soft Delete)
- **Method / Path**: `DELETE /api/v1/tasks/{id}`
- **Access**: Task creator or `ADMIN`.
- **Response**: `200 OK` (Sets `deletedAt = now()`, excludes from normal queries, preserves audit logs).

---

## 8. Comments API (`/api/v1/tasks/{taskId}/comments` & `/api/v1/comments/{commentId}`)

- **Create Comment**: `POST /api/v1/tasks/{taskId}/comments`
  - Payload: `{ "content": "Pull request submitted for review." }`
  - Blocked if project is archived.
- **List Comments**: `GET /api/v1/tasks/{taskId}/comments?page=0&size=20`
- **Update Comment**: `PUT /api/v1/comments/{commentId}` (Author only)
- **Delete Comment**: `DELETE /api/v1/comments/{commentId}` (Author or `ADMIN` moderator)

---

## 9. Task Activity History API (`/api/v1/tasks/{taskId}/activities`)

- **Method / Path**: `GET /api/v1/tasks/{taskId}/activities?page=0&size=20`
- **Access**: Project members and `ADMIN`.
- **Response**: `200 OK` (`PagedResponse<ActivityResponse>`) in descending chronological order.
```json
{
  "content": [
    {
      "id": 1,
      "taskId": 10,
      "userId": 2,
      "userFullName": "Jane Doe",
      "action": "STATUS_CHANGED",
      "fieldName": "status",
      "oldValue": "TODO",
      "newValue": "IN_PROGRESS",
      "createdAt": "2026-11-02T08:35:00Z"
    }
  ],
  "pageNumber": 0,
  "pageSize": 20,
  "totalElements": 1,
  "totalPages": 1,
  "last": true
}
```

---

## 10. Dashboard API (`/api/v1/dashboard`)

### 10.1 System / User Summary Dashboard
- **Method / Path**: `GET /api/v1/dashboard/summary`
- **Access**: Authenticated (`ADMIN` receives system-wide metrics; `USER` receives metrics aggregated across projects they belong to).
- **Response**: `200 OK`
```json
{
  "success": true,
  "message": "Dashboard summary retrieved successfully",
  "data": {
    "totalProjects": 3,
    "activeProjects": 2,
    "archivedProjects": 1,
    "totalTasks": 25,
    "todoTasks": 10,
    "inProgressTasks": 8,
    "completedTasks": 7,
    "overdueTasks": 3,
    "assignedTasks": {
      "totalTasks": 5,
      "todoTasks": 2,
      "inProgressTasks": 2,
      "completedTasks": 1,
      "overdueTasks": 1
    }
  }
}
```

### 10.2 Project Statistics
- **Method / Path**: `GET /api/v1/dashboard/projects/{projectId}/statistics`
- **Access**: Project members and `ADMIN`.
- **Response**: `200 OK`
```json
{
  "success": true,
  "message": "Project statistics retrieved successfully",
  "data": {
    "projectId": 1,
    "projectName": "Backend Overhaul",
    "projectStatus": "ACTIVE",
    "totalTasks": 15,
    "todoTasks": 5,
    "inProgressTasks": 5,
    "completedTasks": 5,
    "overdueTasks": 2,
    "completionRate": 33.33
  }
}
```

---

## 11. HTTP Status Code Conventions

| HTTP Status | Meaning | Typical Usage Scenario |
|---|---|---|
| `200 OK` | Request succeeded | Successful GET, PUT, or DELETE operation |
| `201 Created` | Resource created | Successful entity creation via POST |
| `400 Bad Request` | Validation failure or business rule violation | Invalid input, date order invalid, assignee not member, member has active tasks |
| `401 Unauthorized` | Authentication required or failed | Missing/expired/invalid Bearer token, invalid login credentials |
| `403 Forbidden` | Access denied | User attempting admin action, non-member accessing private project, editing other's comment |
| `404 Not Found` | Resource not found | Target project, task, comment, or user does not exist |
| `409 Conflict` | Unique constraint violation | Email already registered, duplicate project membership |
| `500 Internal Server Error` | Unexpected server condition | Unhandled runtime exception (sanitized in production) |

