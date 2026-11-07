package com.company.taskmanager.auth;

import com.company.taskmanager.auth.dto.AuthResponse;
import com.company.taskmanager.auth.dto.LoginRequest;
import com.company.taskmanager.auth.dto.RegisterRequest;
import com.company.taskmanager.auth.service.AuthService;
import com.company.taskmanager.auth.service.RefreshTokenService;
import com.company.taskmanager.common.exception.ConflictException;
import com.company.taskmanager.common.exception.UnauthorizedException;
import com.company.taskmanager.security.JwtService;
import com.company.taskmanager.security.UserPrincipal;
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
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private AuthenticationManager authenticationManager;

    @InjectMocks
    private AuthService authService;

    private User sampleUser;

    @BeforeEach
    void setUp() {
        sampleUser = User.builder()
                .id(1L)
                .name("John Doe")
                .email("john@example.com")
                .passwordHash("encoded-hash")
                .role(Role.USER)
                .active(true)
                .build();
    }

    @Test
    @DisplayName("Registration successfully creates USER account")
    void registerSuccess() {
        RegisterRequest request = RegisterRequest.builder()
                .name("John Doe")
                .email("john@example.com")
                .password("Password123!")
                .build();

        when(userRepository.existsByEmailIgnoreCase("john@example.com")).thenReturn(false);
        when(passwordEncoder.encode("Password123!")).thenReturn("encoded-hash");
        when(userRepository.save(any(User.class))).thenReturn(sampleUser);
        when(jwtService.generateAccessToken(any(UserPrincipal.class))).thenReturn("access-token");
        when(refreshTokenService.createRefreshToken(any(User.class))).thenReturn("refresh-token");
        when(jwtService.getAccessTokenExpiration()).thenReturn(900000L);

        AuthResponse response = authService.register(request);

        assertNotNull(response);
        assertEquals("access-token", response.getAccessToken());
        assertEquals("refresh-token", response.getRefreshToken());
        assertEquals(Role.USER, response.getUser().getRole());
        verify(userRepository, times(1)).save(any(User.class));
    }

    @Test
    @DisplayName("Registration throws ConflictException when email already registered")
    void registerDuplicateEmailThrowsConflict() {
        RegisterRequest request = RegisterRequest.builder()
                .name("Duplicate User")
                .email("john@example.com")
                .password("Password123!")
                .build();

        when(userRepository.existsByEmailIgnoreCase("john@example.com")).thenReturn(true);

        assertThrows(ConflictException.class, () -> authService.register(request));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Login with valid credentials returns tokens")
    void loginSuccess() {
        LoginRequest request = LoginRequest.builder()
                .email("john@example.com")
                .password("Password123!")
                .build();

        UserPrincipal principal = UserPrincipal.create(sampleUser);
        UsernamePasswordAuthenticationToken authToken =
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());

        when(authenticationManager.authenticate(any())).thenReturn(authToken);
        when(userRepository.findById(1L)).thenReturn(Optional.of(sampleUser));
        when(jwtService.generateAccessToken(any(UserPrincipal.class))).thenReturn("access-token");
        when(refreshTokenService.createRefreshToken(sampleUser)).thenReturn("refresh-token");
        when(jwtService.getAccessTokenExpiration()).thenReturn(900000L);

        AuthResponse response = authService.login(request);

        assertNotNull(response);
        assertEquals("access-token", response.getAccessToken());
        assertEquals("refresh-token", response.getRefreshToken());
    }

    @Test
    @DisplayName("Login with invalid credentials throws UnauthorizedException")
    void loginInvalidPasswordThrowsUnauthorized() {
        LoginRequest request = LoginRequest.builder()
                .email("john@example.com")
                .password("WrongPassword")
                .build();

        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("Bad credentials"));

        assertThrows(UnauthorizedException.class, () -> authService.login(request));
    }

    @Test
    @DisplayName("Login with deactivated user throws UnauthorizedException")
    void loginDeactivatedUserThrowsUnauthorized() {
        User inactiveUser = User.builder()
                .id(2L)
                .name("Inactive User")
                .email("inactive@example.com")
                .role(Role.USER)
                .active(false)
                .build();

        UserPrincipal principal = UserPrincipal.create(inactiveUser);
        UsernamePasswordAuthenticationToken authToken =
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());

        LoginRequest request = LoginRequest.builder()
                .email("inactive@example.com")
                .password("Password123!")
                .build();

        when(authenticationManager.authenticate(any())).thenReturn(authToken);

        assertThrows(UnauthorizedException.class, () -> authService.login(request));
    }
}

