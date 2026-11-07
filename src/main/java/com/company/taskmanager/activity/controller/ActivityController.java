package com.company.taskmanager.activity.controller;

import com.company.taskmanager.activity.dto.ActivityResponse;
import com.company.taskmanager.activity.service.ActivityService;
import com.company.taskmanager.common.response.ApiResponse;
import com.company.taskmanager.common.response.PagedResponse;
import com.company.taskmanager.common.util.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@SecurityRequirement(name = "BearerAuth")
@Tag(name = "Activity History", description = "Endpoints for retrieving system-generated audit and activity history")
public class ActivityController {

    private final ActivityService activityService;

    @GetMapping("/tasks/{taskId}/activity")
    @Operation(summary = "Get audit activity history for a task")
    public ResponseEntity<ApiResponse<PagedResponse<ActivityResponse>>> getTaskActivities(
            @PathVariable Long taskId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String direction) {

        Long currentUserId = SecurityUtils.getCurrentUserId();
        boolean isAdmin = SecurityUtils.isCurrentUserAdmin();

        Sort.Direction sortDirection = direction.equalsIgnoreCase("ASC") ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(sortDirection, sortBy));

        PagedResponse<ActivityResponse> response = activityService.getTaskActivities(taskId, currentUserId, isAdmin, pageable);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/projects/{projectId}/activity")
    @Operation(summary = "Get audit activity history for a project")
    public ResponseEntity<ApiResponse<PagedResponse<ActivityResponse>>> getProjectActivities(
            @PathVariable Long projectId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String direction) {

        Long currentUserId = SecurityUtils.getCurrentUserId();
        boolean isAdmin = SecurityUtils.isCurrentUserAdmin();

        Sort.Direction sortDirection = direction.equalsIgnoreCase("ASC") ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(sortDirection, sortBy));

        PagedResponse<ActivityResponse> response = activityService.getProjectActivities(projectId, currentUserId, isAdmin, pageable);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
}

