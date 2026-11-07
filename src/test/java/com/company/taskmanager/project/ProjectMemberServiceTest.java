package com.company.taskmanager.project;

import com.company.taskmanager.common.exception.BadRequestException;
import com.company.taskmanager.common.exception.ConflictException;
import com.company.taskmanager.project.dto.AddMemberRequest;
import com.company.taskmanager.project.dto.ProjectMemberResponse;
import com.company.taskmanager.project.entity.Project;
import com.company.taskmanager.project.entity.ProjectMember;
import com.company.taskmanager.project.repository.ProjectMemberRepository;
import com.company.taskmanager.project.repository.ProjectRepository;
import com.company.taskmanager.project.service.ProjectMemberService;
import com.company.taskmanager.task.repository.TaskRepository;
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

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectMemberServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectMemberRepository projectMemberRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private com.company.taskmanager.activity.service.ActivityService activityService;

    @InjectMocks
    private ProjectMemberService projectMemberService;

    private Project sampleProject;
    private User creatorUser;
    private User memberUser;

    @BeforeEach
    void setUp() {
        creatorUser = User.builder().id(1L).name("Creator").email("creator@test.com").role(Role.USER).active(true).build();
        memberUser = User.builder().id(2L).name("Member").email("member@test.com").role(Role.USER).active(true).build();

        sampleProject = Project.builder()
                .id(10L)
                .name("Alpha Project")
                .archived(false)
                .createdBy(creatorUser)
                .build();
    }

    @Test
    @DisplayName("Admin adds valid user to project")
    void addMemberSuccess() {
        AddMemberRequest request = AddMemberRequest.builder().userId(2L).build();

        when(projectRepository.findById(10L)).thenReturn(Optional.of(sampleProject));
        when(userRepository.findById(2L)).thenReturn(Optional.of(memberUser));
        when(projectMemberRepository.existsByProjectIdAndUserId(10L, 2L)).thenReturn(false);

        ProjectMember saved = ProjectMember.builder().id(100L).project(sampleProject).user(memberUser).build();
        when(projectMemberRepository.save(any(ProjectMember.class))).thenReturn(saved);

        ProjectMemberResponse response = projectMemberService.addMember(10L, request);

        assertNotNull(response);
        assertEquals(2L, response.getUser().getId());
    }

    @Test
    @DisplayName("Adding inactive user throws BadRequestException")
    void addInactiveUserThrowsBadRequest() {
        User inactive = User.builder().id(3L).active(false).build();
        AddMemberRequest request = AddMemberRequest.builder().userId(3L).build();

        when(projectRepository.findById(10L)).thenReturn(Optional.of(sampleProject));
        when(userRepository.findById(3L)).thenReturn(Optional.of(inactive));

        assertThrows(BadRequestException.class, () -> projectMemberService.addMember(10L, request));
    }

    @Test
    @DisplayName("Adding duplicate member throws ConflictException")
    void addDuplicateMemberThrowsConflict() {
        AddMemberRequest request = AddMemberRequest.builder().userId(2L).build();

        when(projectRepository.findById(10L)).thenReturn(Optional.of(sampleProject));
        when(userRepository.findById(2L)).thenReturn(Optional.of(memberUser));
        when(projectMemberRepository.existsByProjectIdAndUserId(10L, 2L)).thenReturn(true);

        assertThrows(ConflictException.class, () -> projectMemberService.addMember(10L, request));
    }

    @Test
    @DisplayName("Removing project creator throws BadRequestException")
    void removeCreatorThrowsBadRequest() {
        ProjectMember creatorMembership = ProjectMember.builder().project(sampleProject).user(creatorUser).build();
        when(projectRepository.findById(10L)).thenReturn(Optional.of(sampleProject));
        when(projectMemberRepository.findByProjectIdAndUserId(10L, 1L)).thenReturn(Optional.of(creatorMembership));

        assertThrows(BadRequestException.class, () -> projectMemberService.removeMember(10L, 1L));
        verify(projectMemberRepository, never()).delete(any());
    }

    @Test
    @DisplayName("Removing member with active tasks throws BadRequestException")
    void removeMemberWithActiveTasksThrowsBadRequest() {
        ProjectMember member = ProjectMember.builder().project(sampleProject).user(memberUser).build();
        when(projectRepository.findById(10L)).thenReturn(Optional.of(sampleProject));
        when(projectMemberRepository.findByProjectIdAndUserId(10L, 2L)).thenReturn(Optional.of(member));
        when(taskRepository.countActiveAssignedTasks(10L, 2L)).thenReturn(3L);

        assertThrows(BadRequestException.class, () -> projectMemberService.removeMember(10L, 2L));
        verify(projectMemberRepository, never()).delete(any());
    }

    @Test
    @DisplayName("Removing member with no active tasks succeeds")
    void removeMemberWithNoActiveTasksSucceeds() {
        ProjectMember member = ProjectMember.builder().project(sampleProject).user(memberUser).build();
        when(projectRepository.findById(10L)).thenReturn(Optional.of(sampleProject));
        when(projectMemberRepository.findByProjectIdAndUserId(10L, 2L)).thenReturn(Optional.of(member));
        when(taskRepository.countActiveAssignedTasks(10L, 2L)).thenReturn(0L);

        projectMemberService.removeMember(10L, 2L);

        verify(projectMemberRepository, times(1)).delete(member);
    }
}

