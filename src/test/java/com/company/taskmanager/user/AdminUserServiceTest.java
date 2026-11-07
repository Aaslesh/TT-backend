package com.company.taskmanager.user;

import com.company.taskmanager.auth.service.RefreshTokenService;
import com.company.taskmanager.common.response.PagedResponse;
import com.company.taskmanager.user.dto.AdminCreateUserRequest;
import com.company.taskmanager.user.dto.UserResponse;
import com.company.taskmanager.user.entity.User;
import com.company.taskmanager.user.enums.Role;
import com.company.taskmanager.user.repository.UserRepository;
import com.company.taskmanager.user.service.AdminUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminUserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private RefreshTokenService refreshTokenService;

    @InjectMocks
    private AdminUserService adminUserService;

    private User sampleUser;

    @BeforeEach
    void setUp() {
        sampleUser = User.builder()
                .id(1L)
                .name("Alice Smith")
                .email("alice@example.com")
                .passwordHash("hashed")
                .role(Role.USER)
                .active(true)
                .build();
    }

    @Test
    @DisplayName("Admin lists all users with pagination")
    void getAllUsers() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<User> page = new PageImpl<>(List.of(sampleUser), pageable, 1);

        when(userRepository.findAll(pageable)).thenReturn(page);

        PagedResponse<UserResponse> response = adminUserService.getAllUsers(pageable);

        assertNotNull(response);
        assertEquals(1, response.getContent().size());
        assertEquals("alice@example.com", response.getContent().get(0).getEmail());
    }

    @Test
    @DisplayName("Admin creates user with custom role")
    void createUserWithRole() {
        AdminCreateUserRequest request = AdminCreateUserRequest.builder()
                .name("New Admin")
                .email("newadmin@example.com")
                .password("Secret123!")
                .role(Role.ADMIN)
                .active(true)
                .build();

        when(userRepository.existsByEmailIgnoreCase("newadmin@example.com")).thenReturn(false);
        when(passwordEncoder.encode("Secret123!")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse response = adminUserService.createUser(request);

        assertNotNull(response);
        assertEquals(Role.ADMIN, response.getRole());
        assertEquals("newadmin@example.com", response.getEmail());
    }

    @Test
    @DisplayName("Admin updates user role")
    void updateUserRole() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(sampleUser));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse response = adminUserService.updateRole(1L, Role.ADMIN);

        assertNotNull(response);
        assertEquals(Role.ADMIN, response.getRole());
        verify(userRepository, times(1)).save(sampleUser);
    }

    @Test
    @DisplayName("Admin deactivates user and revokes all refresh tokens")
    void deactivateUserRevokesTokens() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(sampleUser));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse response = adminUserService.updateStatus(1L, false);

        assertNotNull(response);
        assertFalse(response.isActive());
        verify(refreshTokenService, times(1)).revokeAllUserTokens(sampleUser);
    }
}

