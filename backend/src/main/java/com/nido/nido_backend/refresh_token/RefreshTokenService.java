package com.nido.nido_backend.refresh_token;

import com.nido.nido_backend.auth.JwtService;
import com.nido.nido_backend.refresh_token.dto.RefreshTokenDto;
import com.nido.nido_backend.shared.exception.AccountUnavailableException;
import com.nido.nido_backend.refresh_token.exception.RefreshTokenExpiredException;
import com.nido.nido_backend.refresh_token.exception.RefreshTokenInvalidException;
import com.nido.nido_backend.user.UserService;
import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

@Service
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtService jwtService;
    private final UserService userService;
    private final long demoUserExp;

    public RefreshTokenService(
            RefreshTokenRepository refreshTokenRepository,
            JwtService jwtService,
            UserService userService,
            @Value("${demo.user.expiration}") long demoUserExp) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.jwtService = jwtService;
        this.userService = userService;
        this.demoUserExp = demoUserExp;
    }

    public String createRefreshToken(UUID userId, boolean isDemo) {
        RefreshTokenEntity refreshToken = new RefreshTokenEntity();

        String rawToken = generateRefreshToken();
        String tokenHash = hashToken(rawToken);

        refreshToken.setUserId(userId);
        refreshToken.setTokenHash(tokenHash);
        refreshToken.setExpiresAt(
            isDemo ?
                Instant.now().plus(Duration.ofMillis(demoUserExp)) :
                Instant.now().plus(Duration.ofDays(7))
        );

        refreshTokenRepository.save(refreshToken);

        return rawToken;
    }

    private String generateRefreshToken() {
        byte[] randomBytes = new byte[32];
        new SecureRandom().nextBytes(randomBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
    }

    private String hashToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available.", e);
        }
    }

    @Transactional
    public void deleteToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank())
            return;

        String tokenHash = hashToken(rawToken);
        Optional<RefreshTokenEntity> entity = refreshTokenRepository.findByTokenHash(tokenHash);

        if (entity.isPresent()) {
            UUID userId = entity.get().getUserId();

            if (userService.checkUserIsDemo(userId).orElse(false)) {
                userService.deleteUser(userId);
            }
        }

        refreshTokenRepository.deleteByTokenHash(tokenHash);
    }

    @Transactional
    public RefreshTokenDto refreshToken(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank())
            throw new RefreshTokenInvalidException();

        RefreshTokenEntity entity = refreshTokenRepository
                .findByTokenHash(hashToken(refreshToken))
                .orElseThrow(RefreshTokenInvalidException::new);

        if (entity.getExpiresAt().isBefore(Instant.now()))
            throw new RefreshTokenExpiredException();

        UUID userId = entity.getUserId();
        boolean isDemo = userService.checkUserIsDemo(userId).orElse(false);

        if (!isDemo && refreshTokenRepository.deleteByRefreshTokenId(entity.getRefreshTokenId()) == 0)
            throw new RefreshTokenInvalidException();

        String email = userService.getUserEmail(userId)
                .orElseThrow(AccountUnavailableException::new);

        String accessToken = isDemo ?
                jwtService.generateToken(
                        userId,
                        email,
                        Duration.between(Instant.now(), entity.getExpiresAt()).toMillis())
                : jwtService.generateToken(userId, email);

        RefreshTokenDto dto = new RefreshTokenDto();
        dto.setAccessToken(accessToken);
        dto.setExpiration(jwtService.extractExpiration(accessToken));
        dto.setRefreshToken(isDemo ? refreshToken : createRefreshToken(userId, false));
        return dto;
    }

    @Transactional
    public void deleleTokenByUserId(UUID userId) {
        refreshTokenRepository.deleteByUserId(userId);
    }
}
