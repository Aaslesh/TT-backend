package com.company.taskmanager.task;

import com.company.taskmanager.common.exception.BadRequestException;
import com.company.taskmanager.common.exception.ForbiddenException;
import com.company.taskmanager.common.exception.ResourceNotFoundException;
import com.company.taskmanager.project.entity.Project;
import com.company.taskmanager.project.repository.ProjectMemberRepository;
import com.company.taskmanager.project.repository.ProjectRepository;
import com.company.taskmanager.task.dto.CreateTaskRequest;
import com.company.taskmanager.task.dto.TaskResponse;
import com.company.taskmanager.task.dto.UpdateTaskRequest;
import com.company.taskmanager.task.entity.Task;
import com.company.taskmanager.task.enums.TaskPriority;
import com.company.taskmanager.task.enums.TaskStatus;
import com.company.taskmanager.task.repository.TaskRepository;
import com.company.taskmanager.task.service.TaskService;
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

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectMemberRepository projectMemberRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private Clock clock;

    @Mock
    private com.company.taskmanager.activity.service.ActivityService activityService;

    @InjectMocks
    private TaskService taskService;

    private User creatorUser;
    private User memberUser;
    private Project sampleProject;
    private Task sampleTask;
    private final LocalDate fixedToday = LocalDate.of(2026, 11, 2);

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

        sampleTask = Task.builder()
                .id(100L)
                .project(sampleProject)
                .title("Initial Task")
                .status(TaskStatus.TODO)
                .priority(TaskPriority.MEDIUM)
                .dueDate(fixedToday.plusDays(5))
                .createdBy(creatorUser)
                .updatedBy(creatorUser)
                .build();

        lenient().when(clock.instant()).thenReturn(Instant.parse("2026-11-02T10:00:00Z"));
        lenient().when(clock.getZone()).thenReturn(ZoneId.of("UTC"));
    }

    @Test
    @DisplayName("Create task in active project with valid member assignee succeeds")
    void createTaskSuccess() {
        CreateTaskRequest request = CreateTaskRequest.builder()
                .title("Design Database")
                .description("Create initial schema")
                .assigneeId(2L)
                .priority(TaskPriority.HIGH)
                .dueDate(fixedToday.plusDays(7))
                .build();

        when(projectRepository.findById(10L)).thenReturn(Optional.of(sampleProject));
        when(projectMemberRepository.existsByProjectIdAndUserId(10L, 1L)).thenReturn(true);
        when(userRepository.findById(1L)).thenReturn(Optional.of(creatorUser));
        when(userRepository.findById(2L)).thenReturn(Optional.of(memberUser));
        when(projectMemberRepository.existsByProjectIdAndUserId(10L, 2L)).thenReturn(true);
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> {
            Task t = inv.getArgument(0);
            t.setId(101L);
            return t;
        });

        TaskResponse response = taskService.createTask(10L, request, 1L, false);

        assertNotNull(response);
        assertEquals("Design Database", response.getTitle());
        assertEquals(TaskStatus.TODO, response.getStatus());
        assertEquals(2L, response.getAssignee().getId());
    }

    @Test
    @DisplayName("Task creation in archived project throws BadRequestException")
    void createTaskInArchivedProjectThrowsBadRequest() {
        sampleProject.setArchived(true);
        CreateTaskRequest request = CreateTaskRequest.builder().title("Task in archived").build();

        when(projectRepository.findById(10L)).thenReturn(Optional.of(sampleProject));

        assertThrows(BadRequestException.class, () -> taskService.createTask(10L, request, 1L, false));
        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    @DisplayName("Assigning task to non-project member throws BadRequestException")
    void assignTaskToNonMemberThrowsBadRequest() {
        CreateTaskRequest request = CreateTaskRequest.builder()
                .title("Task Title")
                .assigneeId(99L)
                .build();

        User outsider = User.builder().id(99L).active(true).build();

        when(projectRepository.findById(10L)).thenReturn(Optional.of(sampleProject));
        when(projectMemberRepository.existsByProjectIdAndUserId(10L, 1L)).thenReturn(true);
        when(userRepository.findById(1L)).thenReturn(Optional.of(creatorUser));
        when(userRepository.findById(99L)).thenReturn(Optional.of(outsider));
        when(projectMemberRepository.existsByProjectIdAndUserId(10L, 99L)).thenReturn(false);

        assertThrows(BadRequestException.class, () -> taskService.createTask(10L, request, 1L, false));
    }

    @Test
    @DisplayName("Reopening a completed task (DONE -> TODO) succeeds")
    void reopenCompletedTaskSucceeds() {
        sampleTask.setStatus(TaskStatus.DONE);

        when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
        when(projectMemberRepository.existsByProjectIdAndUserId(10L, 1L)).thenReturn(true);
        when(userRepository.findById(1L)).thenReturn(Optional.of(creatorUser));
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

        TaskResponse response = taskService.updateStatus(100L, TaskStatus.TODO, 1L, false);

        assertNotNull(response);
        assertEquals(TaskStatus.TODO, response.getStatus());
    }

    @Test
    @DisplayName("Soft delete task sets deletedAt and subsequent lookup fails")
    void softDeleteTask() {
        when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
        when(userRepository.findById(1L)).thenReturn(Optional.of(creatorUser));
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

        taskService.deleteTask(100L, 1L, false);

        assertNotNull(sampleTask.getDeletedAt());
        verify(taskRepository, times(1)).save(sampleTask);

        // Subsequent lookup should throw ResourceNotFoundException
        assertThrows(ResourceNotFoundException.class, () -> taskService.findActiveTaskById(100L));
    }

    @Test
    @DisplayName("Non-creator, non-admin deleting task throws ForbiddenException")
    void nonCreatorDeleteTaskThrowsForbidden() {
        when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));

        assertThrows(ForbiddenException.class, () -> taskService.deleteTask(100L, 999L, false));
        assertNull(sampleTask.getDeletedAt());
    }

    @Test
    @DisplayName("Overdue dynamic calculation verifies overdue vs completed tasks")
    void overdueDynamicCalculation() {
        // Due yesterday, status TODO -> Overdue
        Task overdueTask = Task.builder()
                .id(1L)
                .project(sampleProject)
                .title("Past Task")
                .status(TaskStatus.TODO)
                .dueDate(fixedToday.minusDays(1))
                .createdBy(creatorUser)
                .build();

        TaskResponse response1 = TaskResponse.fromEntity(overdueTask, fixedToday);
        assertTrue(response1.isOverdue(), "Expected task to be overdue");

        // Due yesterday, but status DONE -> NOT overdue
        overdueTask.setStatus(TaskStatus.DONE);
        TaskResponse response2 = TaskResponse.fromEntity(overdueTask, fixedToday);
        assertFalse(response2.isOverdue(), "Completed tasks must never be marked overdue");
    }
}

