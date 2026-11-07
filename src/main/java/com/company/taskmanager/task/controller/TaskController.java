package com.company.taskmanager.task.controller;

import com.company.taskmanager.common.response.ApiResponse;
import com.company.taskmanager.common.response.PagedResponse;
import com.company.taskmanager.common.util.SecurityUtils;
import com.company.taskmanager.task.dto.TaskResponse;
import com.company.taskmanager.task.dto.UpdateTaskAssigneeRequest;
import com.company.taskmanager.task.dto.UpdateTaskRequest;
import com.company.taskmanager.task.dto.UpdateTaskStatusRequest;
import com.company.taskmanager.task.enums.TaskPriority;
import com.company.taskmanager.task.enums.TaskStatus;
import com.company.taskmanager.task.service.TaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/tasks")
@RequiredArgsConstructor
@SecurityRequirement(name = "BearerAuth")
@Tag(name = "Tasks", description = "Endpoints for task lifecycle, updates, status changes, and personalized views")
public class TaskController {

    private final TaskService taskService;

    @GetMapping("/{taskId}")
    @Operation(summary = "Get task by ID")
    public ResponseEntity<ApiResponse<TaskResponse>> getTaskById(@PathVariable Long taskId) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        boolean isAdmin = SecurityUtils.isCurrentUserAdmin();
        TaskResponse response = taskService.getTaskById(taskId, currentUserId, isAdmin);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PutMapping("/{taskId}")
    @Operation(summary = "Update task details")
    public ResponseEntity<ApiResponse<TaskResponse>> updateTask(
            @PathVariable Long taskId,
            @Valid @RequestBody UpdateTaskRequest request) {

        Long currentUserId = SecurityUtils.getCurrentUserId();
        boolean isAdmin = SecurityUtils.isCurrentUserAdmin();
        TaskResponse response = taskService.updateTask(taskId, request, currentUserId, isAdmin);
        return ResponseEntity.ok(ApiResponse.success("Task updated successfully", response));
    }

    @PatchMapping("/{taskId}/status")
    @Operation(summary = "Update task status (TODO, IN_PROGRESS, DONE)")
    public ResponseEntity<ApiResponse<TaskResponse>> updateStatus(
            @PathVariable Long taskId,
            @Valid @RequestBody UpdateTaskStatusRequest request) {

        Long currentUserId = SecurityUtils.getCurrentUserId();
        boolean isAdmin = SecurityUtils.isCurrentUserAdmin();
        TaskResponse response = taskService.updateStatus(taskId, request.getStatus(), currentUserId, isAdmin);
        return ResponseEntity.ok(ApiResponse.success("Task status updated successfully", response));
    }

    @PatchMapping("/{taskId}/assignee")
    @Operation(summary = "Assign or unassign a task (Assignee must be a project member; null unassigns)")
    public ResponseEntity<ApiResponse<TaskResponse>> updateAssignee(
            @PathVariable Long taskId,
            @RequestBody UpdateTaskAssigneeRequest request) {

        Long currentUserId = SecurityUtils.getCurrentUserId();
        boolean isAdmin = SecurityUtils.isCurrentUserAdmin();
        Long newAssigneeId = request != null ? request.getAssigneeId() : null;
        TaskResponse response = taskService.updateAssignee(taskId, newAssigneeId, currentUserId, isAdmin);
        return ResponseEntity.ok(ApiResponse.success("Task assignee updated successfully", response));
    }

    @DeleteMapping("/{taskId}")
    @Operation(summary = "Delete task (Soft delete; permitted to task creator or ADMIN)")
    public ResponseEntity<ApiResponse<Void>> deleteTask(@PathVariable Long taskId) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        boolean isAdmin = SecurityUtils.isCurrentUserAdmin();
        taskService.deleteTask(taskId, currentUserId, isAdmin);
        return ResponseEntity.ok(ApiResponse.success("Task deleted successfully"));
    }

    @GetMapping("/my-tasks")
    @Operation(summary = "Get tasks assigned to currently authenticated user")
    public ResponseEntity<ApiResponse<PagedResponse<TaskResponse>>> getMyTasks(
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) TaskPriority priority,
            @RequestParam(required = false) Boolean overdue,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String direction) {

        Long currentUserId = SecurityUtils.getCurrentUserId();
        boolean isAdmin = SecurityUtils.isCurrentUserAdmin();

        Sort.Direction sortDirection = direction.equalsIgnoreCase("ASC") ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(sortDirection, sortBy));

        PagedResponse<TaskResponse> response = taskService.getMyTasks(status, priority, overdue, currentUserId, isAdmin, pageable);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/overdue")
    @Operation(summary = "Get overdue tasks within accessible projects")
    public ResponseEntity<ApiResponse<PagedResponse<TaskResponse>>> getOverdueTasks(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "dueDate") String sortBy,
            @RequestParam(defaultValue = "ASC") String direction) {

        Long currentUserId = SecurityUtils.getCurrentUserId();
        boolean isAdmin = SecurityUtils.isCurrentUserAdmin();

        Sort.Direction sortDirection = direction.equalsIgnoreCase("ASC") ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(sortDirection, sortBy));

        PagedResponse<TaskResponse> response = taskService.getOverdueTasks(currentUserId, isAdmin, pageable);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
}

