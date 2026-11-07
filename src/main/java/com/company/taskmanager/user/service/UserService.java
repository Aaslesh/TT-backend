package com.company.taskmanager.user.service;

import com.company.taskmanager.common.exception.ConflictException;
import com.company.taskmanager.common.exception.ResourceNotFoundException;
import com.company.taskmanager.user.dto.UpdateProfileRequest;
import com.company.taskmanager.user.dto.UserResponse;
import com.company.taskmanager.user.entity.User;
import com.company.taskmanager.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public UserResponse getProfile(Long userId) {
        User user = findUserById(userId);
        return UserResponse.fromEntity(user);
    }

    @Transactional
    public UserResponse updateProfile(Long userId, UpdateProfileRequest request) {
        User user = findUserById(userId);

        String newEmail = request.getEmail().trim().toLowerCase();
        if (!user.getEmail().equalsIgnoreCase(newEmail) && userRepository.existsByEmailIgnoreCase(newEmail)) {
            throw new ConflictException("Email '" + newEmail + "' is already in use by another account");
        }

        user.setName(request.getName().trim());
        user.setEmail(newEmail);
        User updated = userRepository.save(user);

        log.info("User ID {} updated their profile", userId);
        return UserResponse.fromEntity(updated);
    }

    private User findUserById(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + userId));
    }
}

