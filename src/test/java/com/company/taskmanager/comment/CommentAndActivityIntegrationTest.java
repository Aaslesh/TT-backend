package com.company.taskmanager.comment;

import com.company.taskmanager.activity.repository.TaskActivityRepository;
import com.company.taskmanager.auth.dto.LoginRequest;
import com.company.taskmanager.auth.repository.RefreshTokenRepository;
import com.company.taskmanager.comment.dto.CreateCommentRequest;
import com.company.taskmanager.comment.dto.UpdateCommentRequest;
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

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CommentAndActivityIntegrationTest {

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

    private User member;
    private Project project;
    private Task task;
    private String memberToken;

    @BeforeEach
    void setUp() throws Exception {
        activityRepository.deleteAll();
        commentRepository.deleteAll();
        taskRepository.deleteAll();
        projectMemberRepository.deleteAll();
        projectRepository.deleteAll();
        refreshTokenRepository.deleteAll();
        userRepository.deleteAll();

        member = userRepository.save(User.builder()
                .name("Alice")
                .email("alice@commenttest.com")
                .passwordHash(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .active(true)
                .build());

        project = projectRepository.save(Project.builder()
                .name("Integration Project")
                .createdBy(member)
                .archived(false)
                .build());

        projectMemberRepository.save(ProjectMember.builder()
                .project(project)
                .user(member)
                .build());

        task = taskRepository.save(Task.builder()
                .project(project)
                .title("Initial Task")
                .status(TaskStatus.TODO)
                .priority(TaskPriority.HIGH)
                .createdBy(member)
                .updatedBy(member)
                .build());

        LoginRequest login = LoginRequest.builder()
                .email("alice@commenttest.com")
                .password("Password123!")
                .build();
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(login)))
                .andReturn();
        memberToken = objectMapper.readTree(res.getResponse().getContentAsString())
                .get("data").get("accessToken").asText();
    }

    @Test
    @DisplayName("Create, edit, delete comment and verify task activity audit history")
    void commentLifecycleAndActivityVerification() throws Exception {
        // 1. Create comment
        CreateCommentRequest createReq = CreateCommentRequest.builder().content("Code review complete").build();
        MvcResult createRes = mockMvc.perform(post("/api/v1/tasks/" + task.getId() + "/comments")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.content", is("Code review complete")))
                .andReturn();

        long commentId = objectMapper.readTree(createRes.getResponse().getContentAsString())
                .get("data").get("id").asLong();

        // 2. Edit comment
        UpdateCommentRequest updateReq = UpdateCommentRequest.builder().content("Code review complete - LGTM").build();
        mockMvc.perform(put("/api/v1/comments/" + commentId)
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", is("Code review complete - LGTM")));

        // 3. Delete comment
        mockMvc.perform(delete("/api/v1/comments/" + commentId)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk());

        // 4. Verify comments listing is empty (soft-deleted)
        mockMvc.perform(get("/api/v1/tasks/" + task.getId() + "/comments")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)));

        // 5. Verify task activity history contains the COMMENT audit events
        mockMvc.perform(get("/api/v1/tasks/" + task.getId() + "/activity")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(greaterThanOrEqualTo(3))));

        // 6. Verify project activity history
        mockMvc.perform(get("/api/v1/projects/" + project.getId() + "/activity")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(greaterThanOrEqualTo(3))));
    }
}

