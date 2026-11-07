package com.company.taskmanager.task;

import com.company.taskmanager.activity.repository.TaskActivityRepository;
import com.company.taskmanager.auth.dto.LoginRequest;
import com.company.taskmanager.auth.repository.RefreshTokenRepository;
import com.company.taskmanager.comment.repository.CommentRepository;
import com.company.taskmanager.project.entity.Project;
import com.company.taskmanager.project.entity.ProjectMember;
import com.company.taskmanager.project.repository.ProjectMemberRepository;
import com.company.taskmanager.project.repository.ProjectRepository;
import com.company.taskmanager.task.dto.CreateTaskRequest;
import com.company.taskmanager.task.dto.UpdateTaskStatusRequest;
import com.company.taskmanager.task.entity.Task;
import com.company.taskmanager.task.enums.TaskPriority;
import com.company.taskmanager.task.enums.TaskStatus;
import com.company.taskmanager.task.repository.TaskRepository;
import com.company.taskmanager.user.entity.User;
import com.company.taskmanager.user.enums.Role;
import com.company.taskmanager.user.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TaskIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TaskActivityRepository activityRepository;

    @Autowired
    private CommentRepository commentRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMemberRepository projectMemberRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User alice;
    private User bob;
    private Project project;
    private String aliceToken;
    private String bobToken;

    @BeforeEach
    void setUp() throws Exception {
        activityRepository.deleteAll();
        commentRepository.deleteAll();
        taskRepository.deleteAll();
        projectMemberRepository.deleteAll();
        projectRepository.deleteAll();
        refreshTokenRepository.deleteAll();
        userRepository.deleteAll();

        alice = userRepository.save(User.builder()
                .name("Alice Member")
                .email("alice@tasktest.com")
                .passwordHash(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .active(true)
                .build());

        bob = userRepository.save(User.builder()
                .name("Bob Outsider")
                .email("bob@tasktest.com")
                .passwordHash(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .active(true)
                .build());

        project = projectRepository.save(Project.builder()
                .name("Task Test Project")
                .archived(false)
                .createdBy(alice)
                .build());

        projectMemberRepository.save(ProjectMember.builder()
                .project(project)
                .user(alice)
                .build());

        aliceToken = obtainToken("alice@tasktest.com", "Password123!");
        bobToken = obtainToken("bob@tasktest.com", "Password123!");
    }

    private String obtainToken(String email, String password) throws Exception {
        LoginRequest req = LoginRequest.builder().email(email).password(password).build();
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString())
                .get("data").get("accessToken").asText();
    }

    @Test
    @DisplayName("Create task, update status, and verify in listings")
    void taskLifecycle() throws Exception {
        CreateTaskRequest createReq = CreateTaskRequest.builder()
                .title("Implement Authentication")
                .description("Use JWT tokens")
                .priority(TaskPriority.HIGH)
                .dueDate(LocalDate.now().plusDays(3))
                .assigneeId(alice.getId())
                .build();

        // 1. Create task
        MvcResult createRes = mockMvc.perform(post("/api/v1/projects/" + project.getId() + "/tasks")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.status", is("TODO")))
                .andExpect(jsonPath("$.data.priority", is("HIGH")))
                .andReturn();

        long taskId = objectMapper.readTree(createRes.getResponse().getContentAsString())
                .get("data").get("id").asLong();

        // 2. Update status to IN_PROGRESS
        UpdateTaskStatusRequest statusReq = UpdateTaskStatusRequest.builder()
                .status(TaskStatus.IN_PROGRESS)
                .build();

        mockMvc.perform(patch("/api/v1/tasks/" + taskId + "/status")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(statusReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status", is("IN_PROGRESS")));

        // 3. Verify in /my-tasks
        mockMvc.perform(get("/api/v1/tasks/my-tasks")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].title", is("Implement Authentication")));

        // 4. Soft delete task
        mockMvc.perform(delete("/api/v1/tasks/" + taskId)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk());

        // 5. Verify soft-deleted task no longer in project tasks listing
        mockMvc.perform(get("/api/v1/projects/" + project.getId() + "/tasks")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(0)));
    }

    @Test
    @DisplayName("Non-member cannot access or view task (403 Forbidden)")
    void nonMemberCannotAccessTask() throws Exception {
        Task task = taskRepository.save(Task.builder()
                .project(project)
                .title("Private Task")
                .createdBy(alice)
                .updatedBy(alice)
                .status(TaskStatus.TODO)
                .priority(TaskPriority.MEDIUM)
                .build());

        mockMvc.perform(get("/api/v1/tasks/" + task.getId())
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /api/v1/tasks/overdue returns past-due tasks")
    void overdueTasksEndpoint() throws Exception {
        // Create an overdue task
        taskRepository.save(Task.builder()
                .project(project)
                .title("Overdue Task")
                .status(TaskStatus.TODO)
                .priority(TaskPriority.HIGH)
                .dueDate(LocalDate.now().minusDays(2))
                .createdBy(alice)
                .updatedBy(alice)
                .build());

        // Create a completed task with past deadline (NOT overdue)
        taskRepository.save(Task.builder()
                .project(project)
                .title("Completed Task")
                .status(TaskStatus.DONE)
                .priority(TaskPriority.LOW)
                .dueDate(LocalDate.now().minusDays(5))
                .createdBy(alice)
                .updatedBy(alice)
                .build());

        mockMvc.perform(get("/api/v1/tasks/overdue")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].title", is("Overdue Task")))
                .andExpect(jsonPath("$.data.content[0].overdue", is(true)));
    }
}

