package com.nido.nido_backend.refresh_token;

import com.nido.nido_backend.auth.JwtService;
import com.nido.nido_backend.refresh_token.dto.RefreshTokenDto;
import com.nido.nido_backend.refresh_token.exception.RefreshTokenExpiredException;
import com.nido.nido_backend.refresh_token.exception.RefreshTokenInvalidException;
import com.nido.nido_backend.shared.exception.AccountUnavailableException;
import com.nido.nido_backend.user.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private JwtService jwtService;
    @Mock
    private UserService userService;

    private RefreshTokenService refreshTokenService;

    @BeforeEach
    void setUp() {
        refreshTokenService = new RefreshTokenService(
                refreshTokenRepository, jwtService, userService, Duration.ofHours(1).toMillis());
    }

    @Test
    void throwsAccountUnavailableWhenTheRefreshTokenUserIsSoftDeleted() {
        UUID userId = UUID.randomUUID();
        RefreshTokenEntity entity = new RefreshTokenEntity();
        UUID refreshTokenId = UUID.randomUUID();
        entity.setRefreshTokenId(refreshTokenId);
        entity.setUserId(userId);
        entity.setExpiresAt(Instant.now().plus(Duration.ofDays(1)));

        when(refreshTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(entity));
        when(refreshTokenRepository.deleteByRefreshTokenId(refreshTokenId)).thenReturn(1);
        when(userService.getUserEmail(userId)).thenReturn(Optional.empty());

        assertThrows(AccountUnavailableException.class, () -> refreshTokenService.refreshToken("raw-token"));

        verify(refreshTokenRepository, never()).save(any());
        verifyNoInteractions(jwtService);
    }

    @Test
    void deleteTokenSucceedsWhenTheTokenWasAlreadyDeleted() {
        when(refreshTokenRepository.deleteByTokenHash(anyString())).thenReturn(0);

        assertDoesNotThrow(() -> refreshTokenService.deleteToken("raw-token"));
    }

    @Test
    void throwsRefreshTokenInvalidWhenTheTokenWasAlreadyUsed() {
        UUID refreshTokenId = UUID.randomUUID();
        RefreshTokenEntity entity = new RefreshTokenEntity();
        entity.setRefreshTokenId(refreshTokenId);
        entity.setUserId(UUID.randomUUID());
        entity.setExpiresAt(Instant.now().plus(Duration.ofDays(1)));

        when(refreshTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(entity));
        when(refreshTokenRepository.deleteByRefreshTokenId(refreshTokenId)).thenReturn(0);

        assertThrows(RefreshTokenInvalidException.class, () -> refreshTokenService.refreshToken("raw-token"));

        verify(refreshTokenRepository, never()).save(any());
        verifyNoInteractions(jwtService);
    }

    @Test
    void newRefreshTokenExpires168HoursAfterItIsIssued() {
        Instant before = Instant.now();

        refreshTokenService.createRefreshToken(UUID.randomUUID(), false);

        Instant after = Instant.now();
        ArgumentCaptor<RefreshTokenEntity> saved = ArgumentCaptor.forClass(RefreshTokenEntity.class);
        verify(refreshTokenRepository).save(saved.capture());
        Instant expiresAt = saved.getValue().getExpiresAt();
        assertTrue(!expiresAt.isBefore(before.plus(Duration.ofHours(168))));
        assertTrue(!expiresAt.isAfter(after.plus(Duration.ofHours(168))));
    }

    @Test
    void renewsTheSessionWhenTheExpiryMomentHasNotArrived() {
        UUID userId = UUID.randomUUID();
        UUID refreshTokenId = UUID.randomUUID();
        RefreshTokenEntity entity = new RefreshTokenEntity();
        entity.setRefreshTokenId(refreshTokenId);
        entity.setUserId(userId);
        entity.setExpiresAt(Instant.now().plus(Duration.ofMinutes(1)));

        when(refreshTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(entity));
        when(refreshTokenRepository.deleteByRefreshTokenId(refreshTokenId)).thenReturn(1);
        when(userService.getUserEmail(userId)).thenReturn(Optional.of("active@nido.test"));
        when(userService.checkUserIsDemo(userId)).thenReturn(Optional.of(false));
        when(jwtService.generateToken(userId, "active@nido.test")).thenReturn("access-token");

        RefreshTokenDto renewed = refreshTokenService.refreshToken("raw-token");

        assertEquals("access-token", renewed.getAccessToken());
        assertNotNull(renewed.getRefreshToken());
        assertNotEquals("raw-token", renewed.getRefreshToken());
    }

    @Test
    void throwsRefreshTokenExpiredWhenTheExpiryMomentHasPassed() {
        RefreshTokenEntity entity = new RefreshTokenEntity();
        entity.setRefreshTokenId(UUID.randomUUID());
        entity.setUserId(UUID.randomUUID());
        entity.setExpiresAt(Instant.now().minus(Duration.ofMinutes(1)));

        when(refreshTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(entity));

        assertThrows(RefreshTokenExpiredException.class, () -> refreshTokenService.refreshToken("raw-token"));

        verify(refreshTokenRepository, never()).save(any());
        verifyNoInteractions(jwtService);
    }
}
