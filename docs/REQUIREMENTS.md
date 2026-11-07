# Requirement Traceability Matrix (RTM)

## Team Task Manager Backend

This document maps every business requirement, security constraint, and functional objective specified in the project requirements to its corresponding architectural implementation, REST endpoints, service methods, database queries, and automated verification tests.

---

## 1. Authentication & User Management

| Req ID | Business Requirement | Endpoints | Services & Components | Repositories & SQL | Verification Tests |
|---|---|---|---|---|---|
| **REQ-AUTH-01** | Public registration creates `USER` accounts only. Roles cannot be elevated via registration. | `POST /api/v1/auth/register` | `AuthService.register()` | `UserRepository.existsByEmail()` | `AuthControllerIntegrationTest.registerUser_success()`, `registerUser_duplicateEmail_fails()` |
| **REQ-AUTH-02** | User authentication with email/password; generates access token (15m) and persistent refresh token (7d). | `POST /api/v1/auth/login` | `AuthService.login()`, `JwtService.generateAccessToken()`, `RefreshTokenService.createRefreshToken()` | `UserRepository.findByEmail()`, `RefreshTokenRepository.save()` | `AuthControllerIntegrationTest.login_success()`, `login_invalidCredentials_fails()` |
| **REQ-AUTH-03** | Secure token refresh with single-use refresh token rotation and revocation. | `POST /api/v1/auth/refresh-token` | `AuthService.refreshToken()`, `RefreshTokenService.verifyAndRotate()` | `RefreshTokenRepository.findByToken()`, `RefreshTokenRepository.delete()` | `AuthControllerIntegrationTest.refreshToken_success()`, `refreshToken_invalidToken_fails()` |
| **REQ-AUTH-04** | User logout invalidates the active refresh token. | `POST /api/v1/auth/logout` | `AuthService.logout()`, `RefreshTokenService.deleteByToken()` | `RefreshTokenRepository.deleteByToken()` | `AuthControllerIntegrationTest.logout_success()` |
| **REQ-AUTH-05** | Initial Administrator provisioned via secure bootstrap without hardcoding credentials in code. | `ApplicationRunner` lifecycle | `AdminBootstrapRunner.run()` | `UserRepository.existsByRole(Role.ADMIN)` | Verified in test startup logs; `AdminUserControllerIntegrationTest` |
| **REQ-AUTH-06** | Passwords must be hashed using BCrypt. Never return password hashes in API responses. | All Auth & User APIs | `PasswordEncoder`, `UserResponse` DTO mapping | DB `users.password_hash` | Validated in DTO mappings; verified across all User tests |
| **REQ-AUTH-07** | Authenticated user can view and update their own profile and change their password. | `GET /api/v1/users/me`, `PUT /api/v1/users/me`, `PUT /api/v1/users/me/change-password` | `UserService.getCurrentUserProfile()`, `UserService.updateCurrentUserProfile()`, `UserService.changePassword()` | `UserRepository.findById()`, `UserRepository.save()` | `UserControllerIntegrationTest` (get, update, change password) |
| **REQ-AUTH-08** | Inactive accounts cannot authenticate; deactivated users receive HTTP 401/403. | `POST /api/v1/auth/login` | `CustomUserDetailsService.loadUserByUsername()` | `User.isActive()` check | `AuthControllerIntegrationTest.login_deactivatedUser_fails()` |
| **REQ-AUTH-09** | Admin can list, filter, create, update, change role, and activate/deactivate users. Non-admins receive 403 Forbidden. | `GET /api/v1/admin/users`, `POST /api/v1/admin/users`, `PUT /api/v1/admin/users/{id}`, `PUT /api/v1/admin/users/{id}/role`, `PUT /api/v1/admin/users/{id}/status` | `AdminUserService.*` | `UserRepository.findAll()`, `UserRepository.save()` | `AdminUserControllerIntegrationTest` (list, create, change role, change status, non-admin forbidden) |

---

## 2. Project Management

| Req ID | Business Requirement | Endpoints | Services & Components | Repositories & SQL | Verification Tests |
|---|---|---|---|---|---|
| **REQ-PRJ-01** | Both ADMIN and USER can create projects. Project creator is automatically added as a member. | `POST /api/v1/projects` | `ProjectService.createProject()`, `ProjectMemberService.addMember()` | `ProjectRepository.save()`, `ProjectMemberRepository.save()` | `ProjectControllerIntegrationTest.createProject_byUser_success()` |
| **REQ-PRJ-02** | User can access only projects they belong to; Admin can access all projects. | `GET /api/v1/projects`, `GET /api/v1/projects/{id}` | `ProjectService.getProjects()`, `ProjectService.getProjectById()` | `ProjectRepository.findAccessibleProjects()`, `ProjectRepository.findAccessibleProjectById()` | `ProjectControllerIntegrationTest.getAccessibleProjects_userCanOnlySeeMemberProjects()`, `adminCanSeeAllProjects()` |
| **REQ-PRJ-03** | Project creator can edit their project; Admin can edit any project; non-creator members receive 403 Forbidden. | `PUT /api/v1/projects/{id}` | `ProjectService.updateProject()` | `ProjectRepository.findById()`, `ProjectRepository.save()` | `ProjectControllerIntegrationTest.updateProject_creatorSuccess()`, `updateProject_nonCreatorForbidden()` |
| **REQ-PRJ-04** | Only Admin can archive or restore projects. Archived projects are read-only and reject updates, new tasks, and new comments. | `PUT /api/v1/projects/{id}/archive`, `PUT /api/v1/projects/{id}/restore` | `ProjectService.archiveProject()`, `ProjectService.restoreProject()` | `ProjectRepository.save()` | `ProjectControllerIntegrationTest.archiveProject_adminSuccess()`, `archiveProject_userForbidden()`, `updateProject_archivedFails()` |
| **REQ-PRJ-05** | Date validation: `startDate` cannot be later than `deadline`. | `POST /api/v1/projects`, `PUT /api/v1/projects/{id}` | `ProjectService.validateProjectDates()` | N/A (Business Validation) | `ProjectServiceTest.createProject_invalidDates_throwsValidationException()` |

---

## 3. Project Membership

| Req ID | Business Requirement | Endpoints | Services & Components | Repositories & SQL | Verification Tests |
|---|---|---|---|---|---|
| **REQ-MEM-01** | Only Admin can add or remove project members. Non-admins receive 403 Forbidden. | `POST /api/v1/projects/{id}/members`, `DELETE /api/v1/projects/{id}/members/{userId}` | `ProjectMemberService.addMember()`, `ProjectMemberService.removeMember()` | `ProjectMemberRepository.save()`, `ProjectMemberRepository.delete()` | `ProjectMemberControllerIntegrationTest.addMember_adminSuccess()`, `addMember_userForbidden()` |
| **REQ-MEM-02** | Cannot add duplicate members or inactive users to a project. | `POST /api/v1/projects/{id}/members` | `ProjectMemberService.addMember()` | `ProjectMemberRepository.existsByProjectIdAndUserId()`, `User.isActive()` | `ProjectMemberControllerIntegrationTest.addMember_duplicate_fails()`, `addMember_inactiveUser_fails()` |
| **REQ-MEM-03** | Member cannot be removed if they have active assigned tasks in the project. Tasks must be reassigned first. | `DELETE /api/v1/projects/{id}/members/{userId}` | `ProjectMemberService.removeMember()` | `TaskRepository.countActiveAssignedTasksInProject()` | `ProjectMemberControllerIntegrationTest.removeMember_withActiveTasks_fails()`, `removeMember_success()` |
| **REQ-MEM-04** | Project creator cannot be removed through normal member removal endpoint. | `DELETE /api/v1/projects/{id}/members/{userId}` | `ProjectMemberService.removeMember()` | `Project.getCreatedBy()` check | `ProjectMemberControllerIntegrationTest.removeMember_creatorRemoval_fails()` |
| **REQ-MEM-05** | All members of an accessible project can view member list. | `GET /api/v1/projects/{id}/members` | `ProjectMemberService.getProjectMembers()` | `ProjectMemberRepository.findByProjectId()` | `ProjectMemberControllerIntegrationTest.getProjectMembers_memberSuccess()` |

---

## 4. Task Management & Overdue Computation

| Req ID | Business Requirement | Endpoints | Services & Components | Repositories & SQL | Verification Tests |
|---|---|---|---|---|---|
| **REQ-TSK-01** | Tasks belong to a project. Project members and Admins can create tasks. Archived projects reject task creation. | `POST /api/v1/projects/{id}/tasks` | `TaskService.createTask()` | `TaskRepository.save()`, `ProjectMemberRepository.existsByProjectIdAndUserId()` | `ProjectTaskControllerIntegrationTest.createTask_success()`, `createTask_archivedProject_fails()` |
| **REQ-TSK-02** | Assignee must be an active member of the same project. Non-member assignee is rejected. | `POST /api/v1/projects/{id}/tasks`, `PUT /api/v1/tasks/{id}` | `TaskService.validateAssignee()` | `ProjectMemberRepository.existsByProjectIdAndUserId()`, `User.isActive()` | `ProjectTaskControllerIntegrationTest.createTask_assigneeNotMember_fails()` |
| **REQ-TSK-03** | Tasks support title, description, status (`TODO`, `IN_PROGRESS`, `DONE`), priority (`LOW`, `MEDIUM`, `HIGH`), due date, and assignee. | `GET /api/v1/tasks/{id}`, `PUT /api/v1/tasks/{id}` | `TaskService.getTaskById()`, `TaskService.updateTask()` | `TaskRepository.findById()`, `TaskRepository.save()` | `TaskControllerIntegrationTest.getTaskById_success()`, `updateTask_success()` |
| **REQ-TSK-04** | Task listing supports pagination, sorting (whitelisted safe fields), filtering by status, priority, assignee, overdue, and search query. | `GET /api/v1/projects/{id}/tasks`, `GET /api/v1/tasks` | `TaskService.getProjectTasks()`, `TaskService.getGlobalTasks()`, `TaskSpecification`, `SortValidator` | `TaskRepository.findAll(Specification, Pageable)` | `ProjectTaskControllerIntegrationTest.getProjectTasks_filteredByStatus()`, `TaskControllerIntegrationTest.getAllTasks_withFilters()` |
| **REQ-TSK-05** | Status transitions must follow allowed states (`TODO`, `IN_PROGRESS`, `DONE`) in any valid direction; every change logged to audit history. | `PUT /api/v1/tasks/{id}/status` | `TaskService.updateTaskStatus()`, `ActivityService.logStatusChange()` | `TaskRepository.save()`, `TaskActivityRepository.save()` | `TaskControllerIntegrationTest.updateTaskStatus_success()`, `TaskServiceTest.updateStatus_logsActivity()` |
| **REQ-TSK-06** | Overdue calculation is dynamic: `dueDate < currentBusinessDate AND status != DONE AND deletedAt IS NULL` in `Asia/Kolkata` timezone. No stored overdue flags or cron triggers. | Dynamically computed on retrieval and query | `TaskResponse.isOverdue()`, `TaskSpecification.isOverdue()`, `Clock` injection | `TaskRepository.calculateMetrics...` (SQL CASE WHEN) | `TaskServiceTest.calculateOverdue_dynamicClock()`, `TaskSpecificationTest` |
| **REQ-TSK-07** | Soft deletion: deleting a task sets `deletedAt = now()`; deleted tasks are excluded from normal listings; audit record preserved. | `DELETE /api/v1/tasks/{id}` | `TaskService.deleteTask()`, `ActivityService.logTaskDeletion()` | `task.setDeletedAt()`, `TaskRepository.save()` | `TaskControllerIntegrationTest.deleteTask_softDeletesSuccessfully()`, `deletedTaskExcludedFromListings()` |

---

## 5. Comments & Activity Auditing

| Req ID | Business Requirement | Endpoints | Services & Components | Repositories & SQL | Verification Tests |
|---|---|---|---|---|---|
| **REQ-CMT-01** | Project members can comment on active tasks. Archived projects reject new comments. | `POST /api/v1/tasks/{id}/comments` | `CommentService.createComment()` | `CommentRepository.save()`, `TaskActivityRepository.save()` | `CommentControllerIntegrationTest.createComment_success()`, `createComment_archivedProject_fails()` |
| **REQ-CMT-02** | User can edit or delete their own comments. Admin can moderate and delete any comment. | `PUT /api/v1/comments/{id}`, `DELETE /api/v1/comments/{id}` | `CommentService.updateComment()`, `CommentService.deleteComment()` | `CommentRepository.findById()`, `CommentRepository.delete()` | `CommentControllerIntegrationTest.updateComment_authorSuccess()`, `deleteComment_authorSuccess()`, `deleteComment_adminModeratorSuccess()` |
| **REQ-ACT-01** | Automated transactional activity audit trail for task creation, field updates, status changes, assignments, deletions, and comments. | `GET /api/v1/tasks/{id}/activities` | `ActivityService.logActivity()`, `ActivityService.getTaskActivities()` | `TaskActivityRepository.findByTaskIdOrderByCreatedAtDesc()` | `ActivityControllerIntegrationTest.getTaskActivities_success()`, `TaskServiceTest.updateTask_recordsFieldChanges()` |

---

## 6. Dashboard & Metrics

| Req ID | Business Requirement | Endpoints | Services & Components | Repositories & SQL | Verification Tests |
|---|---|---|---|---|---|
| **REQ-DSH-01** | Admin sees system-wide task counts, project counts, status distributions, and overdue counts. | `GET /api/v1/dashboard/summary` | `DashboardService.getDashboardSummary()` | `TaskRepository.calculateGlobalMetrics()`, `ProjectRepository.count()` | `DashboardControllerIntegrationTest.getSummary_adminReceivesGlobalMetrics()` |
| **REQ-DSH-02** | User sees aggregated metrics restricted to projects where they are an active member, plus their own assigned task metrics. | `GET /api/v1/dashboard/summary` | `DashboardService.getDashboardSummary()` | `TaskRepository.calculateMetricsForProjects()`, `TaskRepository.calculateMetricsForUserAssignedTasks()` | `DashboardControllerIntegrationTest.getSummary_userReceivesScopedMetrics()` |
| **REQ-DSH-03** | Project-level metrics break down total, completed, in-progress, todo, overdue tasks, and completion rate %. | `GET /api/v1/dashboard/projects/{id}/statistics` | `DashboardService.getProjectStatistics()` | `TaskRepository.calculateMetricsForProject()` | `DashboardControllerIntegrationTest.getProjectStatistics_success()`, `forbiddenForNonMember()` |

---

## 7. Security & Non-Functional Quality

| Req ID | Business Requirement | Implementation | Repositories & SQL | Verification Tests |
|---|---|---|---|---|
| **REQ-NFR-01** | Stateless JWT authentication with Bearer tokens; unauthorized requests receive 401 Unauthorized. | `JwtAuthenticationFilter`, `JwtAuthenticationEntryPoint` | In-memory token signature verification | `AuthControllerIntegrationTest.unauthorizedAccess_returns401()` |
| **REQ-NFR-02** | Method and resource-level authorization; unauthorized role receives 403 Forbidden. | `SecurityConfig`, `CustomAccessDeniedHandler`, `@PreAuthorize` | Role authorities `ROLE_ADMIN`, `ROLE_USER` | `AdminUserControllerIntegrationTest.regularUser_returns403()` |
| **REQ-NFR-03** | Database migrations versioned strictly with Flyway (`V1` through `V8`); `ddl-auto=validate`. | Flyway migration scripts in `src/main/resources/db/migration` | PostgreSQL schema tables | Flyway migration validation on app startup |
| **REQ-NFR-04** | Standardized error payload (`ApiErrorResponse`) with timestamp, status, error, message, path, and field errors. | `GlobalExceptionHandler`, `@RestControllerAdvice` | N/A | Tested across all controller validation test scenarios |
| **REQ-NFR-05** | Complete interactive API documentation via OpenAPI 3.0 / Swagger UI. | `springdoc-openapi-starter-webmvc-ui:2.8.4`, `OpenApiConfig` | OpenAPI endpoints `/v3/api-docs`, `/swagger-ui/index.html` | Swagger configuration verified in build |

