package com.company.taskmanager.task.service;

import com.company.taskmanager.common.exception.BadRequestException;
import com.company.taskmanager.common.exception.ForbiddenException;
import com.company.taskmanager.common.exception.ResourceNotFoundException;
import com.company.taskmanager.common.response.PagedResponse;
import com.company.taskmanager.common.util.SortValidator;
import com.company.taskmanager.project.entity.Project;
import com.company.taskmanager.project.entity.ProjectMember;
import com.company.taskmanager.project.repository.ProjectMemberRepository;
import com.company.taskmanager.project.repository.ProjectRepository;
import com.company.taskmanager.task.dto.*;
import com.company.taskmanager.task.entity.Task;
import com.company.taskmanager.task.enums.TaskPriority;
import com.company.taskmanager.task.enums.TaskStatus;
import com.company.taskmanager.task.repository.TaskRepository;
import com.company.taskmanager.task.repository.TaskSpecification;
import com.company.taskmanager.user.entity.User;
import com.company.taskmanager.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class TaskService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id", "title", "status", "priority", "dueDate", "createdAt", "updatedAt"
    );

    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final UserRepository userRepository;
    private final Clock clock;
    private final com.company.taskmanager.activity.service.ActivityService activityService;

    @Transactional
    public TaskResponse createTask(Long projectId, CreateTaskRequest request, Long currentUserId, boolean isAdmin) {
        Project project = findProjectById(projectId);

        if (project.isArchived()) {
            throw new BadRequestException("Cannot create tasks in an archived project");
        }

        if (!isAdmin && !projectMemberRepository.existsByProjectIdAndUserId(projectId, currentUserId)) {
            throw new ForbiddenException("Access denied: You must be a member of this project to create tasks");
        }

        User creator = findUserById(currentUserId);
        User assignee = null;
        if (request.getAssigneeId() != null) {
            assignee = validateAssignee(projectId, request.getAssigneeId());
        }

        Task task = Task.builder()
                .project(project)
                .title(request.getTitle().trim())
                .description(request.getDescription())
                .assignee(assignee)
                .status(TaskStatus.TODO)
                .priority(request.getPriority() != null ? request.getPriority() : TaskPriority.MEDIUM)
                .dueDate(request.getDueDate())
                .createdBy(creator)
                .updatedBy(creator)
                .build();

        Task saved = taskRepository.save(task);

        // Record TASK_CREATED
        activityService.recordActivity(
                project, saved, creator,
                com.company.taskmanager.activity.enums.ActivityAction.TASK_CREATED,
                "Created task '" + saved.getTitle() + "'",
                null, saved.getTitle()
        );

        if (assignee != null) {
            activityService.recordActivity(
                    project, saved, creator,
                    com.company.taskmanager.activity.enums.ActivityAction.TASK_ASSIGNED,
                    "Assigned task to " + assignee.getName(),
                    null, assignee.getName()
            );
        }

        log.info("Task '{}' (ID: {}) created in project ID {} by user ID {}", saved.getTitle(), saved.getId(), projectId, currentUserId);
        return TaskResponse.fromEntity(saved, getCurrentBusinessDate());
    }

    @Transactional(readOnly = true)
    public PagedResponse<TaskResponse> getTasks(
            Long projectId,
            TaskStatus status,
            TaskPriority priority,
            Long assigneeId,
            LocalDate dueDateFrom,
            LocalDate dueDateTo,
            Boolean overdue,
            String keyword,
            Long currentUserId,
            boolean isAdmin,
            Pageable pageable) {

        SortValidator.validateSort(pageable.getSort(), ALLOWED_SORT_FIELDS);

        Collection<Long> accessibleProjectIds = null;
        if (projectId != null) {
            if (!isAdmin && !projectMemberRepository.existsByProjectIdAndUserId(projectId, currentUserId)) {
                throw new ForbiddenException("Access denied: You are not a member of this project");
            }
        } else if (!isAdmin) {
            List<ProjectMember> memberships = projectMemberRepository.findByUserId(currentUserId);
            accessibleProjectIds = memberships.stream().map(pm -> pm.getProject().getId()).toList();
            if (accessibleProjectIds.isEmpty()) {
                return PagedResponse.of(Page.empty(pageable));
            }
        }

        LocalDate currentDate = getCurrentBusinessDate();
        Specification<Task> spec = TaskSpecification.filterTasks(
                projectId, accessibleProjectIds, status, priority, assigneeId,
                dueDateFrom, dueDateTo, overdue, keyword, currentDate
        );

        Page<Task> page = taskRepository.findAll(spec, pageable);
        return PagedResponse.of(page.map(t -> TaskResponse.fromEntity(t, currentDate)));
    }

    @Transactional(readOnly = true)
    public TaskResponse getTaskById(Long taskId, Long currentUserId, boolean isAdmin) {
        Task task = findActiveTaskById(taskId);
        verifyProjectAccess(task.getProject().getId(), currentUserId, isAdmin);
        return TaskResponse.fromEntity(task, getCurrentBusinessDate());
    }

    @Transactional
    public TaskResponse updateTask(Long taskId, UpdateTaskRequest request, Long currentUserId, boolean isAdmin) {
        Task task = findActiveTaskById(taskId);
        Long projectId = task.getProject().getId();

        verifyProjectNotArchived(task.getProject());
        verifyProjectAccess(projectId, currentUserId, isAdmin);

        User assignee = null;
        if (request.getAssigneeId() != null) {
            assignee = validateAssignee(projectId, request.getAssigneeId());
        }

        User user = findUserById(currentUserId);
        task.setTitle(request.getTitle().trim());
        task.setDescription(request.getDescription());
        task.setAssignee(assignee);
        task.setStatus(request.getStatus());
        task.setPriority(request.getPriority());
        task.setDueDate(request.getDueDate());
        task.setUpdatedBy(user);

        Task updated = taskRepository.save(task);

        activityService.recordActivity(
                task.getProject(), updated, user,
                com.company.taskmanager.activity.enums.ActivityAction.TASK_UPDATED,
                "Updated task '" + updated.getTitle() + "'",
                null, updated.getTitle()
        );

        log.info("Task ID {} updated by user ID {}", taskId, currentUserId);
        return TaskResponse.fromEntity(updated, getCurrentBusinessDate());
    }

    @Transactional
    public TaskResponse updateStatus(Long taskId, TaskStatus newStatus, Long currentUserId, boolean isAdmin) {
        Task task = findActiveTaskById(taskId);
        verifyProjectNotArchived(task.getProject());
        verifyProjectAccess(task.getProject().getId(), currentUserId, isAdmin);

        TaskStatus oldStatus = task.getStatus();
        User user = findUserById(currentUserId);
        task.setStatus(newStatus);
        task.setUpdatedBy(user);

        Task updated = taskRepository.save(task);

        activityService.recordActivity(
                task.getProject(), updated, user,
                com.company.taskmanager.activity.enums.ActivityAction.STATUS_CHANGED,
                "Status changed from " + oldStatus + " to " + newStatus,
                oldStatus.name(), newStatus.name()
        );

        log.info("Task ID {} status updated to {} by user ID {}", taskId, newStatus, currentUserId);
        return TaskResponse.fromEntity(updated, getCurrentBusinessDate());
    }

    @Transactional
    public TaskResponse updateAssignee(Long taskId, Long newAssigneeId, Long currentUserId, boolean isAdmin) {
        Task task = findActiveTaskById(taskId);
        Long projectId = task.getProject().getId();

        verifyProjectNotArchived(task.getProject());
        verifyProjectAccess(projectId, currentUserId, isAdmin);

        String oldAssigneeName = task.getAssignee() != null ? task.getAssignee().getName() : "Unassigned";
        User assignee = null;
        if (newAssigneeId != null) {
            assignee = validateAssignee(projectId, newAssigneeId);
        }

        User user = findUserById(currentUserId);
        task.setAssignee(assignee);
        task.setUpdatedBy(user);

        Task updated = taskRepository.save(task);

        com.company.taskmanager.activity.enums.ActivityAction action = (assignee != null)
                ? com.company.taskmanager.activity.enums.ActivityAction.TASK_ASSIGNED
                : com.company.taskmanager.activity.enums.ActivityAction.TASK_UNASSIGNED;
        String newAssigneeName = assignee != null ? assignee.getName() : "Unassigned";

        activityService.recordActivity(
                task.getProject(), updated, user, action,
                "Assignment changed from " + oldAssigneeName + " to " + newAssigneeName,
                oldAssigneeName, newAssigneeName
        );

        log.info("Task ID {} assigned to user ID {} by user ID {}", taskId, newAssigneeId, currentUserId);
        return TaskResponse.fromEntity(updated, getCurrentBusinessDate());
    }

    @Transactional
    public void deleteTask(Long taskId, Long currentUserId, boolean isAdmin) {
        Task task = findActiveTaskById(taskId);

        // Deletion allowed only by task creator or ADMIN
        if (!isAdmin && !task.getCreatedBy().getId().equals(currentUserId)) {
            throw new ForbiddenException("Access denied: Only the task creator or an administrator can delete this task");
        }

        // Soft deletion
        task.setDeletedAt(OffsetDateTime.now());
        taskRepository.save(task);

        User actor = findUserById(currentUserId);
        activityService.recordActivity(
                task.getProject(), task, actor,
                com.company.taskmanager.activity.enums.ActivityAction.TASK_DELETED,
                "Deleted task '" + task.getTitle() + "'",
                task.getTitle(), null
        );

        log.info("Task ID {} soft-deleted by user ID {}", taskId, currentUserId);
    }

    @Transactional(readOnly = true)
    public PagedResponse<TaskResponse> getMyTasks(
            TaskStatus status,
            TaskPriority priority,
            Boolean overdue,
            Long currentUserId,
            boolean isAdmin,
            Pageable pageable) {

        return getTasks(null, status, priority, currentUserId, null, null, overdue, null, currentUserId, isAdmin, pageable);
    }

    @Transactional(readOnly = true)
    public PagedResponse<TaskResponse> getOverdueTasks(
            Long currentUserId,
            boolean isAdmin,
            Pageable pageable) {

        return getTasks(null, null, null, null, null, null, true, null, currentUserId, isAdmin, pageable);
    }

    public Task findActiveTaskById(Long taskId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with ID: " + taskId));
        if (task.getDeletedAt() != null) {
            throw new ResourceNotFoundException("Task not found with ID: " + taskId);
        }
        return task;
    }

    private User validateAssignee(Long projectId, Long assigneeId) {
        User assignee = findUserById(assigneeId);
        if (!assignee.isActive()) {
            throw new BadRequestException("Cannot assign task to an inactive user");
        }
        if (!projectMemberRepository.existsByProjectIdAndUserId(projectId, assigneeId)) {
            throw new BadRequestException("Assignee must be an active member of this project");
        }
        return assignee;
    }

    private void verifyProjectAccess(Long projectId, Long currentUserId, boolean isAdmin) {
        if (!isAdmin && !projectMemberRepository.existsByProjectIdAndUserId(projectId, currentUserId)) {
            throw new ForbiddenException("Access denied: You are not a member of this project");
        }
    }

    private void verifyProjectNotArchived(Project project) {
        if (project.isArchived()) {
            throw new BadRequestException("Cannot modify tasks in an archived project");
        }
    }

    private Project findProjectById(Long projectId) {
        return projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with ID: " + projectId));
    }

    private User findUserById(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + userId));
    }

    public LocalDate getCurrentBusinessDate() {
        return LocalDate.now(clock);
    }
}

