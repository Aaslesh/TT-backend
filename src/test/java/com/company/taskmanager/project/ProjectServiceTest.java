package com.company.taskmanager.project;

import com.company.taskmanager.common.exception.BadRequestException;
import com.company.taskmanager.common.exception.ForbiddenException;
import com.company.taskmanager.project.dto.CreateProjectRequest;
import com.company.taskmanager.project.dto.ProjectResponse;
import com.company.taskmanager.project.dto.UpdateProjectRequest;
import com.company.taskmanager.project.entity.Project;
import com.company.taskmanager.project.entity.ProjectMember;
import com.company.taskmanager.project.repository.ProjectMemberRepository;
import com.company.taskmanager.project.repository.ProjectRepository;
import com.company.taskmanager.project.service.ProjectService;
import com.company.taskmanager.user.entity.User;
import com.company.taskmanager.user.enums.Role;
import com.company.taskmanager.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectMemberRepository projectMemberRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private com.company.taskmanager.activity.service.ActivityService activityService;

    @InjectMocks
    private ProjectService projectService;

    private User sampleUser;
    private Project sampleProject;

    @BeforeEach
    void setUp() {
        sampleUser = User.builder()
                .id(1L)
                .name("Alice")
                .email("alice@test.com")
                .role(Role.USER)
                .active(true)
                .build();

        sampleProject = Project.builder()
                .id(10L)
                .name("Core Banking")
                .description("Banking rewrite")
                .startDate(LocalDate.of(2026, 1, 1))
                .deadline(LocalDate.of(2026, 12, 31))
                .archived(false)
                .createdBy(sampleUser)
                .build();
    }

    @Test
    @DisplayName("Create project successfully and registers creator as member")
    void createProjectRegistersCreatorAsMember() {
        CreateProjectRequest request = CreateProjectRequest.builder()
                .name("Core Banking")
                .description("Banking rewrite")
                .startDate(LocalDate.of(2026, 1, 1))
                .deadline(LocalDate.of(2026, 12, 31))
                .build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(sampleUser));
        when(projectRepository.save(any(Project.class))).thenReturn(sampleProject);

        ProjectResponse response = projectService.createProject(request, 1L);

        assertNotNull(response);
        assertEquals("Core Banking", response.getName());
        verify(projectMemberRepository, times(1)).save(any(ProjectMember.class));
    }

    @Test
    @DisplayName("Create project with startDate after deadline throws BadRequestException")
    void createProjectInvalidDatesThrowsBadRequest() {
        CreateProjectRequest request = CreateProjectRequest.builder()
                .name("Invalid Project")
                .startDate(LocalDate.of(2026, 12, 31))
                .deadline(LocalDate.of(2026, 1, 1))
                .build();

        assertThrows(BadRequestException.class, () -> projectService.createProject(request, 1L));
        verify(projectRepository, never()).save(any(Project.class));
    }

    @Test
    @DisplayName("User editing their own project succeeds")
    void updateOwnProjectSucceeds() {
        UpdateProjectRequest request = UpdateProjectRequest.builder()
                .name("Updated Core Banking")
                .description("Updated description")
                .build();

        when(projectRepository.findById(10L)).thenReturn(Optional.of(sampleProject));
        when(projectRepository.save(any(Project.class))).thenAnswer(inv -> inv.getArgument(0));

        ProjectResponse response = projectService.updateProject(10L, request, 1L, false);

        assertNotNull(response);
        assertEquals("Updated Core Banking", response.getName());
    }

    @Test
    @DisplayName("User editing someone else's project throws ForbiddenException")
    void updateOtherUserProjectThrowsForbidden() {
        UpdateProjectRequest request = UpdateProjectRequest.builder()
                .name("Hacked Name")
                .build();

        when(projectRepository.findById(10L)).thenReturn(Optional.of(sampleProject));

        assertThrows(ForbiddenException.class, () -> projectService.updateProject(10L, request, 999L, false));
    }

    @Test
    @DisplayName("Modifying an archived project throws BadRequestException")
    void modifyArchivedProjectThrowsBadRequest() {
        sampleProject.setArchived(true);
        UpdateProjectRequest request = UpdateProjectRequest.builder().name("New Name").build();

        when(projectRepository.findById(10L)).thenReturn(Optional.of(sampleProject));

        assertThrows(BadRequestException.class, () -> projectService.updateProject(10L, request, 1L, false));
    }

    @Test
    @DisplayName("Admin archiving and restoring project works")
    void archiveAndRestoreProject() {
        when(projectRepository.findById(10L)).thenReturn(Optional.of(sampleProject));
        when(projectRepository.save(any(Project.class))).thenAnswer(inv -> inv.getArgument(0));

        ProjectResponse archived = projectService.archiveProject(10L);
        assertTrue(archived.isArchived());

        ProjectResponse restored = projectService.restoreProject(10L);
        assertFalse(restored.isArchived());
    }
}

