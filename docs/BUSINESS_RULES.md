# Business Rules & Domain Logic Guide

## Team Task Manager Backend

---

## 1. Roles and Permissions Matrix

The system implements exactly two global roles: `ADMIN` and `USER`.

| Feature / Action | ADMIN | USER | Enforcement Mechanism |
|---|:---:|:---:|---|
| **Public Registration** | No (cannot register as ADMIN) | Yes | Role hardcoded to `USER` in public registration |
| **Manage Users (List, Create, Edit, Roles, Activate/Deactivate)** | Full Access | No Access | `@PreAuthorize("hasRole('ADMIN')")` |
| **View / Update Own Profile & Change Password** | Yes | Yes | `SecurityUtils.getCurrentUserEmail()` |
| **Create Projects** | Yes | Yes | Authenticated endpoint |
| **Access Projects** | All Projects | Only projects where member | `ProjectRepository.findAccessibleProjects()` / Service validation |
| **Edit Project Details** | Any Project | Only projects created by user | `project.getCreatedBy().equals(currentUser)` |
| **Archive / Restore Project** | Yes | No Access | `@PreAuthorize("hasRole('ADMIN')")` |
| **Add / Remove Project Members** | Yes | No Access | `@PreAuthorize("hasRole('ADMIN')")` |
| **View Project Members** | All Projects | Member Projects | Service project access check |
| **Create Tasks** | All Active Projects | Member Projects (if active) | Service project access check & active status check |
| **Update Task Details** | All Active Projects | Member Projects (if active) | Service project access check |
| **Change Task Status** | All Active Projects | Member Projects (if active) | Service project access check |
| **Soft Delete Task** | Any Task | Task creator only | Creator or ADMIN check |
| **Create Comments** | All Active Tasks | Member Tasks (if active) | Service project access check |
| **Update Comments** | Own comments only | Own comments only | Comment author check |
| **Delete Comments** | Any comment (moderation) | Own comments only | Author or ADMIN check |
| **View Activity History** | All Tasks | Member Tasks | Service project access check |
| **View Dashboard Summary** | System-wide | Scoped to member projects | `DashboardService.getDashboardSummary()` |
| **View Project Statistics** | All Projects | Member Projects | Service project access check |

---

## 2. User Lifecycle & Authentication Invariants

1. **Self-Registration Constraint**: Public registration exclusively produces active accounts with role `USER`. Submitting any other role in the registration payload is rejected or ignored.
2. **Initial Administrator Provisioning**: The initial `ADMIN` account is provisioned by `AdminBootstrapRunner` from environment variables (`INITIAL_ADMIN_EMAIL`, `INITIAL_ADMIN_PASSWORD`, `INITIAL_ADMIN_NAME`) if and only if no `ADMIN` user exists in the database.
3. **Password Security**: Passwords must be hashed using BCrypt. Password hashes are never serialized into DTOs or returned in API responses.
4. **Inactive User Invariant**: Deactivated users (`active == false`) cannot authenticate. If an existing token is presented by a deactivated user, authentication is rejected.
5. **No Self-Privilege Escalation**: Users cannot update their own role or active status. Only administrators may modify roles or activate/deactivate accounts.
6. **Soft Deactivation vs Physical Deletion**: Administrators deactivate user accounts (`active = false`) rather than physically deleting rows, guaranteeing that historical audit logs, comments, and task attributions remain referentially intact.

---

## 3. Project Lifecycle & Archival Invariants

1. **Automatic Creator Membership**: When an `ADMIN` or `USER` creates a project, the creator is automatically inserted into `project_members`.
2. **Date Ordering**: If both `startDate` and `deadline` are provided, `startDate` must be on or before `deadline`.
3. **Archival Restrictions**:
   - Only `ADMIN` can archive or restore a project.
   - When a project is archived (`status = ARCHIVED`), it becomes **strictly read-only**.
   - Creating tasks in an archived project is rejected (`400 Bad Request`).
   - Updating existing tasks in an archived project is rejected.
   - Creating comments in an archived project is rejected.
   - An archived project can be restored to `ACTIVE` by an `ADMIN`.

---

## 4. Project Membership Invariants

1. **Admin Authority**: Only `ADMIN` can add or remove members from projects.
2. **Active User Requirement**: A user cannot be added to a project if their account is inactive.
3. **Uniqueness**: A user cannot be added multiple times to the same project (enforced by database constraint `UNIQUE(project_id, user_id)` and service check).
4. **Creator Removal Guard**: The project creator cannot be removed from project membership via the member removal endpoint.
5. **Active Task Guard**: A member cannot be removed from a project if they have active (uncompleted and undeleted) assigned tasks in that project. Tasks must first be reassigned to another eligible member.

---

## 5. Task Workflow & Transitions

1. **Project Scope**: Every task belongs to exactly one project.
2. **Assignee Eligibility**: If assigned, the assignee must be an active user who is currently a member of that specific project.
3. **Status Transitions**:
   - Valid statuses: `TODO`, `IN_PROGRESS`, `DONE`.
   - Allowed transitions:
     - `TODO` ⇄ `IN_PROGRESS`
     - `IN_PROGRESS` ⇄ `DONE`
     - `TODO` ⇄ `DONE`
   - Completed tasks (`DONE`) can be reopened to `IN_PROGRESS` or `TODO`.
4. **Soft Deletion**:
   - Deleting a task sets `deleted_at = now()`.
   - Deleted tasks are filtered out of all normal task listings, search queries, and active dashboard statistics.
   - Historical comments and activity history for deleted tasks are retained in the database.
   - Only the task creator or an `ADMIN` can delete a task.

---

## 6. Overdue Computation Semantics

1. **Dynamic Evaluation**: Overdue is a computed business state, **not** a stored database status column. It is computed dynamically at query time:
   $$\text{isOverdue} = (\text{dueDate} < \text{currentBusinessDate}) \land (\text{status} \ne \text{DONE}) \land (\text{deletedAt IS NULL})$$
2. **Timezone Handling**:
   - Calculation uses the configured application business timezone (defaults to `Asia/Kolkata`).
   - No cron jobs or scheduled database mutations are permitted or required to maintain overdue status.

---

## 7. Audit & Activity Trail

1. **Transactional Invariant**: Any state change to a task must record an immutable event in `task_activity` within the same database transaction.
2. **Tracked Events**:
   - Task creation (`action = CREATED`).
   - Task field updates (`action = UPDATED`, recording `fieldName`, `oldValue`, `newValue`).
   - Task status transitions (`action = STATUS_CHANGED`).
   - Task assignment / reassignment (`action = ASSIGNED`).
   - Task soft deletion (`action = DELETED`).
   - New comment posted (`action = COMMENT_ADDED`).
3. **Historical Permanence**: Activity records are append-only and cannot be modified or deleted via the API.

