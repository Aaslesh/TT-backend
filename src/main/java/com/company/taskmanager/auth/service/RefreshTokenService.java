package com.company.taskmanager.auth.service;

import com.company.taskmanager.auth.entity.RefreshToken;
import com.company.taskmanager.auth.repository.RefreshTokenRepository;
import com.company.taskmanager.common.exception.UnauthorizedException;
import com.company.taskmanager.user.entity.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;

    @Value("${app.jwt.refresh-token-expiration:604800000}")
    private long refreshTokenExpiration;

    @Transactional
    public String createRefreshToken(User user) {
        String rawToken = UUID.randomUUID().toString() + "-" + UUID.randomUUID().toString();
        String tokenHash = hashToken(rawToken);

        RefreshToken refreshToken = RefreshToken.builder()
                .user(user)
                .tokenHash(tokenHash)
                .expiresAt(OffsetDateTime.now().plusNanos(refreshTokenExpiration * 1_000_000L))
                .revoked(false)
                .build();

        refreshTokenRepository.save(refreshToken);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(rawToken.getBytes(StandardCharsets.UTF_8));
    }

    @Transactional
    public User verifyAndRotateRefreshToken(String rawEncodedToken) {
        String rawToken = decodeToken(rawEncodedToken);
        String tokenHash = hashToken(rawToken);

        RefreshToken token = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));

        if (token.isRevoked()) {
            // Potential token reuse attack - revoke all user tokens for safety
            log.warn("Revoked refresh token reuse detected for user ID: {}", token.getUser().getId());
            refreshTokenRepository.revokeAllUserTokens(token.getUser());
            throw new UnauthorizedException("Refresh token has been revoked");
        }

        if (token.getExpiresAt().isBefore(OffsetDateTime.now())) {
            token.setRevoked(true);
            refreshTokenRepository.save(token);
            throw new UnauthorizedException("Refresh token has expired");
        }

        User user = token.getUser();
        if (!user.isActive()) {
            throw new UnauthorizedException("User account is deactivated");
        }

        // Rotate token: revoke current token
        token.setRevoked(true);
        refreshTokenRepository.save(token);

        return user;
    }

    @Transactional
    public void revokeToken(String rawEncodedToken) {
        try {
            String rawToken = decodeToken(rawEncodedToken);
            String tokenHash = hashToken(rawToken);
            refreshTokenRepository.findByTokenHash(tokenHash).ifPresent(token -> {
                token.setRevoked(true);
                refreshTokenRepository.save(token);
            });
        } catch (Exception e) {
            log.debug("Error while revoking token: {}", e.getMessage());
        }
    }

    @Transactional
    public void revokeAllUserTokens(User user) {
        refreshTokenRepository.revokeAllUserTokens(user);
    }

    private String decodeToken(String encoded) {
        try {
            byte[] decoded = Base64.getUrlDecoder().decode(encoded);
            return new String(decoded, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return encoded;
        }
    }

    private String hashToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }
}

