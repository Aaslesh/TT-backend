package com.company.taskmanager.project;

import com.company.taskmanager.activity.repository.TaskActivityRepository;
import com.company.taskmanager.auth.dto.LoginRequest;
import com.company.taskmanager.auth.repository.RefreshTokenRepository;
import com.company.taskmanager.comment.repository.CommentRepository;
import com.company.taskmanager.project.dto.AddMemberRequest;
import com.company.taskmanager.project.dto.CreateProjectRequest;
import com.company.taskmanager.project.repository.ProjectMemberRepository;
import com.company.taskmanager.project.repository.ProjectRepository;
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
class ProjectIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TaskActivityRepository activityRepository;

    @Autowired
    private CommentRepository commentRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMemberRepository projectMemberRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String userToken;
    private String adminToken;
    private User regularUser;
    private User otherUser;
    private User adminUser;

    @BeforeEach
    void setUp() throws Exception {
        activityRepository.deleteAll();
        commentRepository.deleteAll();
        taskRepository.deleteAll();
        projectMemberRepository.deleteAll();
        projectRepository.deleteAll();
        refreshTokenRepository.deleteAll();
        userRepository.deleteAll();

        regularUser = userRepository.save(User.builder()
                .name("Alice User")
                .email("alice@projecttest.com")
                .passwordHash(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .active(true)
                .build());

        otherUser = userRepository.save(User.builder()
                .name("Bob Other")
                .email("bob@projecttest.com")
                .passwordHash(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .active(true)
                .build());

        adminUser = userRepository.save(User.builder()
                .name("Admin Boss")
                .email("admin@projecttest.com")
                .passwordHash(passwordEncoder.encode("Password123!"))
                .role(Role.ADMIN)
                .active(true)
                .build());

        userToken = obtainToken("alice@projecttest.com", "Password123!");
        adminToken = obtainToken("admin@projecttest.com", "Password123!");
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
    @DisplayName("User creates project and is automatically enrolled as member")
    void createProjectEnrollsCreator() throws Exception {
        CreateProjectRequest req = CreateProjectRequest.builder()
                .name("Payment Gateway")
                .description("Integrating Stripe")
                .startDate(LocalDate.now())
                .deadline(LocalDate.now().plusMonths(3))
                .build();

        MvcResult createResult = mockMvc.perform(post("/api/v1/projects")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.name", is("Payment Gateway")))
                .andReturn();

        long projectId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .get("data").get("id").asLong();

        // Verify creator is listed as member
        mockMvc.perform(get("/api/v1/projects/" + projectId + "/members")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].user.email", is("alice@projecttest.com")));
    }

    @Test
    @DisplayName("User cannot archive project (ADMIN only)")
    void userCannotArchiveProject() throws Exception {
        CreateProjectRequest req = CreateProjectRequest.builder()
                .name("Mobile App")
                .build();

        MvcResult createRes = mockMvc.perform(post("/api/v1/projects")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();

        long projectId = objectMapper.readTree(createRes.getResponse().getContentAsString())
                .get("data").get("id").asLong();

        mockMvc.perform(patch("/api/v1/projects/" + projectId + "/archive")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Admin can archive project and user cannot modify archived project")
    void adminCanArchiveProject() throws Exception {
        CreateProjectRequest req = CreateProjectRequest.builder().name("Infrastructure").build();
        MvcResult createRes = mockMvc.perform(post("/api/v1/projects")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andReturn();
        long projectId = objectMapper.readTree(createRes.getResponse().getContentAsString())
                .get("data").get("id").asLong();

        // Admin archives
        mockMvc.perform(patch("/api/v1/projects/" + projectId + "/archive")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.archived", is(true)));

        // User tries to update archived project -> 400 Bad Request
        mockMvc.perform(put("/api/v1/projects/" + projectId)
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Non-member cannot access private project, but gains access after Admin adds them")
    void membershipAccessControl() throws Exception {
        // Alice creates project
        CreateProjectRequest req = CreateProjectRequest.builder().name("Secret Project").build();
        MvcResult createRes = mockMvc.perform(post("/api/v1/projects")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andReturn();
        long projectId = objectMapper.readTree(createRes.getResponse().getContentAsString())
                .get("data").get("id").asLong();

        // Bob tries to view project -> 403 Forbidden
        String bobToken = obtainToken("bob@projecttest.com", "Password123!");
        mockMvc.perform(get("/api/v1/projects/" + projectId)
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isForbidden());

        // Admin adds Bob to project
        AddMemberRequest addReq = AddMemberRequest.builder().userId(otherUser.getId()).build();
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/members")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(addReq)))
                .andExpect(status().isCreated());

        // Now Bob can view project -> 200 OK
        mockMvc.perform(get("/api/v1/projects/" + projectId)
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name", is("Secret Project")));
    }
}

