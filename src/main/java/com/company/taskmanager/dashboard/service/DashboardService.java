package com.company.taskmanager.dashboard.service;

import com.company.taskmanager.common.exception.ForbiddenException;
import com.company.taskmanager.common.exception.ResourceNotFoundException;
import com.company.taskmanager.dashboard.dto.DashboardSummaryResponse;
import com.company.taskmanager.dashboard.dto.ProjectStatisticsResponse;
import com.company.taskmanager.dashboard.dto.TaskMetricsProjection;
import com.company.taskmanager.project.entity.Project;
import com.company.taskmanager.project.entity.ProjectMember;
import com.company.taskmanager.project.repository.ProjectMemberRepository;
import com.company.taskmanager.project.repository.ProjectRepository;
import com.company.taskmanager.task.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class DashboardService {

    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public DashboardSummaryResponse getSummary(Long projectId, Long currentUserId, boolean isAdmin) {
        LocalDate currentDate = getCurrentBusinessDate();

        if (projectId != null) {
            Project project = projectRepository.findById(projectId)
                    .orElseThrow(() -> new ResourceNotFoundException("Project not found with ID: " + projectId));

            if (!isAdmin && !projectMemberRepository.existsByProjectIdAndUserId(projectId, currentUserId)) {
                throw new ForbiddenException("Access denied: You are not a member of project ID " + projectId);
            }

            TaskMetricsProjection projection = taskRepository.calculateMetricsForProject(projectId, currentDate);
            return DashboardSummaryResponse.fromProjection(projection);
        }

        if (isAdmin) {
            TaskMetricsProjection projection = taskRepository.calculateGlobalMetrics(currentDate);
            return DashboardSummaryResponse.fromProjection(projection);
        } else {
            List<Long> accessibleProjectIds = getAccessibleProjectIds(currentUserId);
            if (accessibleProjectIds.isEmpty()) {
                return DashboardSummaryResponse.builder().build();
            }
            TaskMetricsProjection projection = taskRepository.calculateMetricsForProjects(accessibleProjectIds, currentDate);
            return DashboardSummaryResponse.fromProjection(projection);
        }
    }

    @Transactional(readOnly = true)
    public DashboardSummaryResponse getMyTasksSummary(Long currentUserId, boolean isAdmin) {
        LocalDate currentDate = getCurrentBusinessDate();
        List<Long> accessibleProjectIds;

        if (isAdmin) {
            accessibleProjectIds = projectRepository.findAll().stream().map(Project::getId).toList();
        } else {
            accessibleProjectIds = getAccessibleProjectIds(currentUserId);
        }

        if (accessibleProjectIds.isEmpty()) {
            return DashboardSummaryResponse.builder().build();
        }

        TaskMetricsProjection projection = taskRepository.calculateMetricsForUserAssignedTasks(
                currentUserId, accessibleProjectIds, currentDate
        );
        return DashboardSummaryResponse.fromProjection(projection);
    }

    @Transactional(readOnly = true)
    public List<ProjectStatisticsResponse> getProjectStatistics(Long currentUserId, boolean isAdmin) {
        LocalDate currentDate = getCurrentBusinessDate();
        List<Project> targetProjects;

        if (isAdmin) {
            targetProjects = projectRepository.findAll();
        } else {
            List<ProjectMember> memberships = projectMemberRepository.findByUserId(currentUserId);
            targetProjects = memberships.stream().map(ProjectMember::getProject).toList();
        }

        if (targetProjects.isEmpty()) {
            return Collections.emptyList();
        }

        List<ProjectStatisticsResponse> results = new ArrayList<>();
        for (Project project : targetProjects) {
            TaskMetricsProjection p = taskRepository.calculateMetricsForProject(project.getId(), currentDate);
            long todo = p != null ? p.getTodo() : 0L;
            long inProgress = p != null ? p.getInProgress() : 0L;
            long completed = p != null ? p.getCompleted() : 0L;
            long total = p != null ? p.getTotal() : 0L;
            long overdue = p != null ? p.getOverdue() : 0L;
            long pending = todo + inProgress;

            results.add(ProjectStatisticsResponse.builder()
                    .projectId(project.getId())
                    .projectName(project.getName())
                    .archived(project.isArchived())
                    .totalTasks(total)
                    .pendingTasks(pending)
                    .completedTasks(completed)
                    .overdueTasks(overdue)
                    .todoTasks(todo)
                    .inProgressTasks(inProgress)
                    .build());
        }

        return results;
    }

    private List<Long> getAccessibleProjectIds(Long userId) {
        return projectMemberRepository.findByUserId(userId)
                .stream()
                .map(pm -> pm.getProject().getId())
                .toList();
    }

    private LocalDate getCurrentBusinessDate() {
        return LocalDate.now(clock);
    }
}

