package com.company.taskmanager.dashboard;

import com.company.taskmanager.common.exception.ForbiddenException;
import com.company.taskmanager.dashboard.dto.DashboardSummaryResponse;
import com.company.taskmanager.dashboard.dto.ProjectStatisticsResponse;
import com.company.taskmanager.dashboard.dto.TaskMetricsProjection;
import com.company.taskmanager.dashboard.service.DashboardService;
import com.company.taskmanager.project.entity.Project;
import com.company.taskmanager.project.entity.ProjectMember;
import com.company.taskmanager.project.repository.ProjectMemberRepository;
import com.company.taskmanager.project.repository.ProjectRepository;
import com.company.taskmanager.task.repository.TaskRepository;
import com.company.taskmanager.user.entity.User;
import com.company.taskmanager.user.enums.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectMemberRepository projectMemberRepository;

    @Mock
    private Clock clock;

    @InjectMocks
    private DashboardService dashboardService;

    private User sampleUser;
    private Project sampleProject;
    private TaskMetricsProjection sampleProjection;

    @BeforeEach
    void setUp() {
        sampleUser = User.builder().id(1L).name("Alice").role(Role.USER).build();
        sampleProject = Project.builder().id(10L).name("Test Project").archived(false).build();
        sampleProjection = new TaskMetricsProjection(10L, 3L, 2L, 5L, 1L);

        lenient().when(clock.instant()).thenReturn(Instant.parse("2026-11-02T10:00:00Z"));
        lenient().when(clock.getZone()).thenReturn(ZoneId.of("UTC"));
    }

    @Test
    @DisplayName("Admin global summary queries global task metrics")
    void adminGlobalSummary() {
        when(taskRepository.calculateGlobalMetrics(any(LocalDate.class))).thenReturn(sampleProjection);

        DashboardSummaryResponse response = dashboardService.getSummary(null, 1L, true);

        assertNotNull(response);
        assertEquals(10L, response.getTotalTasks());
        assertEquals(5L, response.getPendingTasks()); // 3 TODO + 2 IN_PROGRESS
        assertEquals(5L, response.getCompletedTasks());
        assertEquals(1L, response.getOverdueTasks());
        verify(taskRepository, times(1)).calculateGlobalMetrics(any(LocalDate.class));
    }

    @Test
    @DisplayName("User summary queries accessible project task metrics")
    void userAccessibleSummary() {
        ProjectMember pm = ProjectMember.builder().project(sampleProject).user(sampleUser).build();
        when(projectMemberRepository.findByUserId(1L)).thenReturn(List.of(pm));
        when(taskRepository.calculateMetricsForProjects(eq(List.of(10L)), any(LocalDate.class)))
                .thenReturn(sampleProjection);

        DashboardSummaryResponse response = dashboardService.getSummary(null, 1L, false);

        assertNotNull(response);
        assertEquals(10L, response.getTotalTasks());
        verify(taskRepository, times(1)).calculateMetricsForProjects(eq(List.of(10L)), any(LocalDate.class));
    }

    @Test
    @DisplayName("User querying summary for inaccessible project throws ForbiddenException")
    void userQueryInaccessibleProjectThrowsForbidden() {
        when(projectRepository.findById(99L)).thenReturn(Optional.of(Project.builder().id(99L).build()));
        when(projectMemberRepository.existsByProjectIdAndUserId(99L, 1L)).thenReturn(false);

        assertThrows(ForbiddenException.class, () -> dashboardService.getSummary(99L, 1L, false));
    }

    @Test
    @DisplayName("Project statistics breakdown calculates per-project statistics")
    void projectStatisticsBreakdown() {
        when(projectRepository.findAll()).thenReturn(List.of(sampleProject));
        when(taskRepository.calculateMetricsForProject(eq(10L), any(LocalDate.class))).thenReturn(sampleProjection);

        List<ProjectStatisticsResponse> stats = dashboardService.getProjectStatistics(1L, true);

        assertNotNull(stats);
        assertEquals(1, stats.size());
        assertEquals("Test Project", stats.get(0).getProjectName());
        assertEquals(10L, stats.get(0).getTotalTasks());
        assertEquals(5L, stats.get(0).getPendingTasks());
    }
}

