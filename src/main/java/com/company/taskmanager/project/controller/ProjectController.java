package com.company.taskmanager.project.controller;

import com.company.taskmanager.common.response.ApiResponse;
import com.company.taskmanager.common.response.PagedResponse;
import com.company.taskmanager.common.util.SecurityUtils;
import com.company.taskmanager.project.dto.CreateProjectRequest;
import com.company.taskmanager.project.dto.ProjectResponse;
import com.company.taskmanager.project.dto.UpdateProjectRequest;
import com.company.taskmanager.project.service.ProjectService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/projects")
@RequiredArgsConstructor
@SecurityRequirement(name = "BearerAuth")
@Tag(name = "Projects", description = "Endpoints for managing projects and their lifecycle")
public class ProjectController {

    private final ProjectService projectService;

    @PostMapping
    @Operation(summary = "Create a new project (Creator automatically becomes a member)")
    public ResponseEntity<ApiResponse<ProjectResponse>> createProject(@Valid @RequestBody CreateProjectRequest request) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        ProjectResponse response = projectService.createProject(request, currentUserId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Project created successfully", response));
    }

    @GetMapping
    @Operation(summary = "Get accessible projects (ADMIN sees all; USER sees projects they belong to)")
    public ResponseEntity<ApiResponse<PagedResponse<ProjectResponse>>> getProjects(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String direction) {

        Long currentUserId = SecurityUtils.getCurrentUserId();
        boolean isAdmin = SecurityUtils.isCurrentUserAdmin();

        Sort.Direction sortDirection = direction.equalsIgnoreCase("ASC") ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(sortDirection, sortBy));

        PagedResponse<ProjectResponse> response = projectService.getProjects(currentUserId, isAdmin, pageable);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/{projectId}")
    @Operation(summary = "Get project details by ID")
    public ResponseEntity<ApiResponse<ProjectResponse>> getProjectById(@PathVariable Long projectId) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        boolean isAdmin = SecurityUtils.isCurrentUserAdmin();
        ProjectResponse response = projectService.getProjectById(projectId, currentUserId, isAdmin);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PutMapping("/{projectId}")
    @Operation(summary = "Update project details (Permitted to project creator or ADMIN)")
    public ResponseEntity<ApiResponse<ProjectResponse>> updateProject(
            @PathVariable Long projectId,
            @Valid @RequestBody UpdateProjectRequest request) {

        Long currentUserId = SecurityUtils.getCurrentUserId();
        boolean isAdmin = SecurityUtils.isCurrentUserAdmin();
        ProjectResponse response = projectService.updateProject(projectId, request, currentUserId, isAdmin);
        return ResponseEntity.ok(ApiResponse.success("Project updated successfully", response));
    }

    @PatchMapping("/{projectId}/archive")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Archive a project (ADMIN only; makes project read-only)")
    public ResponseEntity<ApiResponse<ProjectResponse>> archiveProject(@PathVariable Long projectId) {
        ProjectResponse response = projectService.archiveProject(projectId);
        return ResponseEntity.ok(ApiResponse.success("Project archived successfully", response));
    }

    @PatchMapping("/{projectId}/restore")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Restore an archived project (ADMIN only)")
    public ResponseEntity<ApiResponse<ProjectResponse>> restoreProject(@PathVariable Long projectId) {
        ProjectResponse response = projectService.restoreProject(projectId);
        return ResponseEntity.ok(ApiResponse.success("Project restored successfully", response));
    }
}

