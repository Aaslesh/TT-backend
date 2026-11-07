package com.company.taskmanager.dashboard.controller;

import com.company.taskmanager.common.response.ApiResponse;
import com.company.taskmanager.common.util.SecurityUtils;
import com.company.taskmanager.dashboard.dto.DashboardSummaryResponse;
import com.company.taskmanager.dashboard.dto.ProjectStatisticsResponse;
import com.company.taskmanager.dashboard.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
@SecurityRequirement(name = "BearerAuth")
@Tag(name = "Dashboard", description = "Endpoints for aggregated task and project statistics")
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/summary")
    @Operation(summary = "Get task metrics summary (Total, Pending, Completed, Overdue)")
    public ResponseEntity<ApiResponse<DashboardSummaryResponse>> getSummary(
            @RequestParam(required = false) Long projectId) {

        Long currentUserId = SecurityUtils.getCurrentUserId();
        boolean isAdmin = SecurityUtils.isCurrentUserAdmin();
        DashboardSummaryResponse response = dashboardService.getSummary(projectId, currentUserId, isAdmin);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/my-tasks")
    @Operation(summary = "Get task metrics summary for tasks assigned to the current user")
    public ResponseEntity<ApiResponse<DashboardSummaryResponse>> getMyTasksSummary() {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        boolean isAdmin = SecurityUtils.isCurrentUserAdmin();
        DashboardSummaryResponse response = dashboardService.getMyTasksSummary(currentUserId, isAdmin);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/project-statistics")
    @Operation(summary = "Get task statistics breakdown per accessible project")
    public ResponseEntity<ApiResponse<List<ProjectStatisticsResponse>>> getProjectStatistics() {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        boolean isAdmin = SecurityUtils.isCurrentUserAdmin();
        List<ProjectStatisticsResponse> response = dashboardService.getProjectStatistics(currentUserId, isAdmin);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
}

