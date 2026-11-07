package com.company.taskmanager.dashboard;

import com.company.taskmanager.activity.repository.TaskActivityRepository;
import com.company.taskmanager.auth.dto.LoginRequest;
import com.company.taskmanager.auth.repository.RefreshTokenRepository;
import com.company.taskmanager.comment.repository.CommentRepository;
import com.company.taskmanager.project.entity.Project;
import com.company.taskmanager.project.entity.ProjectMember;
import com.company.taskmanager.project.repository.ProjectMemberRepository;
import com.company.taskmanager.project.repository.ProjectRepository;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DashboardIntegrationTest {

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
    private ProjectMemberRepository projectMemberRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User alice;
    private User bob;
    private User admin;
    private Project projectA;
    private Project projectB;
    private String aliceToken;
    private String adminToken;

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
                .name("Alice")
                .email("alice@dashtest.com")
                .passwordHash(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .active(true)
                .build());

        bob = userRepository.save(User.builder()
                .name("Bob")
                .email("bob@dashtest.com")
                .passwordHash(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .active(true)
                .build());

        admin = userRepository.save(User.builder()
                .name("Admin")
                .email("admin@dashtest.com")
                .passwordHash(passwordEncoder.encode("Password123!"))
                .role(Role.ADMIN)
                .active(true)
                .build());

        // Project A (Alice belongs to Project A)
        projectA = projectRepository.save(Project.builder()
                .name("Project A")
                .archived(false)
                .createdBy(alice)
                .build());
        projectMemberRepository.save(ProjectMember.builder().project(projectA).user(alice).build());

        // Tasks in Project A:
        // 1 TODO
        taskRepository.save(Task.builder()
                .project(projectA).title("Task 1").status(TaskStatus.TODO)
                .dueDate(LocalDate.now().plusDays(5)).createdBy(alice).assignee(alice).build());

        // 1 IN_PROGRESS
        taskRepository.save(Task.builder()
                .project(projectA).title("Task 2").status(TaskStatus.IN_PROGRESS)
                .dueDate(LocalDate.now().plusDays(2)).createdBy(alice).assignee(alice).build());

        // 1 DONE (past deadline, but completed so NOT overdue)
        taskRepository.save(Task.builder()
                .project(projectA).title("Task 3").status(TaskStatus.DONE)
                .dueDate(LocalDate.now().minusDays(1)).createdBy(alice).assignee(alice).build());

        // 1 Overdue (TODO with past deadline)
        taskRepository.save(Task.builder()
                .project(projectA).title("Task 4").status(TaskStatus.TODO)
                .dueDate(LocalDate.now().minusDays(3)).createdBy(alice).assignee(alice).build());

        // Project B (Bob belongs to Project B, Alice does NOT)
        projectB = projectRepository.save(Project.builder()
                .name("Project B")
                .archived(false)
                .createdBy(bob)
                .build());
        projectMemberRepository.save(ProjectMember.builder().project(projectB).user(bob).build());

        taskRepository.save(Task.builder()
                .project(projectB).title("Task 5").status(TaskStatus.TODO)
                .dueDate(LocalDate.now().plusDays(10)).createdBy(bob).assignee(bob).build());

        aliceToken = obtainToken("alice@dashtest.com", "Password123!");
        adminToken = obtainToken("admin@dashtest.com", "Password123!");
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
    @DisplayName("User receives scoped summary (only accessible Project A: 4 tasks, 3 pending, 1 completed, 1 overdue)")
    void userScopedSummary() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard/summary")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalTasks", is(4)))
                .andExpect(jsonPath("$.data.pendingTasks", is(3))) // 2 TODO + 1 IN_PROGRESS
                .andExpect(jsonPath("$.data.completedTasks", is(1)))
                .andExpect(jsonPath("$.data.overdueTasks", is(1)));
    }

    @Test
    @DisplayName("Admin receives global summary across all projects (A + B: 5 tasks)")
    void adminGlobalSummary() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard/summary")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalTasks", is(5)))
                .andExpect(jsonPath("$.data.pendingTasks", is(4))) // 3 TODO + 1 IN_PROGRESS
                .andExpect(jsonPath("$.data.completedTasks", is(1)));
    }

    @Test
    @DisplayName("User querying summary for inaccessible project returns 403 Forbidden")
    void userQueryInaccessibleProject() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard/summary?projectId=" + projectB.getId())
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Project statistics returns only accessible projects for User")
    void projectStatisticsScoped() throws Exception {
        // Alice only sees Project A
        mockMvc.perform(get("/api/v1/dashboard/project-statistics")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].projectName", is("Project A")));

        // Admin sees both Project A and Project B
        mockMvc.perform(get("/api/v1/dashboard/project-statistics")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)));
    }
}

