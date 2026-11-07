package com.company.taskmanager.user.service;

import com.company.taskmanager.auth.service.RefreshTokenService;
import com.company.taskmanager.common.exception.ConflictException;
import com.company.taskmanager.common.exception.ResourceNotFoundException;
import com.company.taskmanager.common.response.PagedResponse;
import com.company.taskmanager.common.util.SortValidator;
import com.company.taskmanager.user.dto.*;
import com.company.taskmanager.user.entity.User;
import com.company.taskmanager.user.enums.Role;
import com.company.taskmanager.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminUserService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id", "name", "email", "role", "active", "createdAt", "updatedAt"
    );

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;

    @Transactional(readOnly = true)
    public PagedResponse<UserResponse> getAllUsers(Pageable pageable) {
        SortValidator.validateSort(pageable.getSort(), ALLOWED_SORT_FIELDS);
        Page<UserResponse> page = userRepository.findAll(pageable).map(UserResponse::fromEntity);
        return PagedResponse.of(page);
    }

    @Transactional(readOnly = true)
    public UserResponse getUserById(Long id) {
        User user = findUserById(id);
        return UserResponse.fromEntity(user);
    }

    @Transactional
    public UserResponse createUser(AdminCreateUserRequest request) {
        String email = request.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("User with email '" + email + "' already exists");
        }

        User user = User.builder()
                .name(request.getName().trim())
                .email(email)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .role(request.getRole())
                .active(request.getActive() != null ? request.getActive() : true)
                .build();

        User saved = userRepository.save(user);
        log.info("Admin created new user ID: {} with role: {}", saved.getId(), saved.getRole());
        return UserResponse.fromEntity(saved);
    }

    @Transactional
    public UserResponse updateUser(Long id, AdminUpdateUserRequest request) {
        User user = findUserById(id);
        String email = request.getEmail().trim().toLowerCase();

        if (!user.getEmail().equalsIgnoreCase(email) && userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("User with email '" + email + "' already exists");
        }

        user.setName(request.getName().trim());
        user.setEmail(email);
        boolean previousStatus = user.isActive();
        user.setActive(request.getActive());

        if (previousStatus && !request.getActive()) {
            refreshTokenService.revokeAllUserTokens(user);
            log.info("Revoked tokens for deactivated user ID: {}", id);
        }

        User updated = userRepository.save(user);
        return UserResponse.fromEntity(updated);
    }

    @Transactional
    public UserResponse updateRole(Long id, Role newRole) {
        User user = findUserById(id);
        user.setRole(newRole);
        User updated = userRepository.save(user);
        log.info("Updated role for user ID: {} to {}", id, newRole);
        return UserResponse.fromEntity(updated);
    }

    @Transactional
    public UserResponse updateStatus(Long id, boolean active) {
        User user = findUserById(id);
        boolean previous = user.isActive();
        user.setActive(active);

        if (previous && !active) {
            refreshTokenService.revokeAllUserTokens(user);
            log.info("Revoked all active tokens for deactivated user ID: {}", id);
        }

        User updated = userRepository.save(user);
        log.info("Updated active status for user ID: {} to {}", id, active);
        return UserResponse.fromEntity(updated);
    }

    private User findUserById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + id));
    }
}

