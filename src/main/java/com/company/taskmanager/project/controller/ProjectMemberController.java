package com.company.taskmanager.project.controller;

import com.company.taskmanager.common.response.ApiResponse;
import com.company.taskmanager.common.util.SecurityUtils;
import com.company.taskmanager.project.dto.AddMemberRequest;
import com.company.taskmanager.project.dto.ProjectMemberResponse;
import com.company.taskmanager.project.service.ProjectMemberService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/members")
@RequiredArgsConstructor
@SecurityRequirement(name = "BearerAuth")
@Tag(name = "Project Members", description = "Endpoints for managing project membership")
public class ProjectMemberController {

    private final ProjectMemberService projectMemberService;

    @GetMapping
    @Operation(summary = "Get all members of a project (Permitted to project members or ADMIN)")
    public ResponseEntity<ApiResponse<List<ProjectMemberResponse>>> getMembers(@PathVariable Long projectId) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        boolean isAdmin = SecurityUtils.isCurrentUserAdmin();
        List<ProjectMemberResponse> members = projectMemberService.getMembers(projectId, currentUserId, isAdmin);
        return ResponseEntity.ok(ApiResponse.success(members));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Add a member to a project (ADMIN only)")
    public ResponseEntity<ApiResponse<ProjectMemberResponse>> addMember(
            @PathVariable Long projectId,
            @Valid @RequestBody AddMemberRequest request) {

        ProjectMemberResponse response = projectMemberService.addMember(projectId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Member added to project successfully", response));
    }

    @DeleteMapping("/{userId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Remove a member from a project (ADMIN only; creator and members with active tasks cannot be removed)")
    public ResponseEntity<ApiResponse<Void>> removeMember(
            @PathVariable Long projectId,
            @PathVariable Long userId) {

        projectMemberService.removeMember(projectId, userId);
        return ResponseEntity.ok(ApiResponse.success("Member removed from project successfully"));
    }
}

