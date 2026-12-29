package com.nido.nido_backend.user;

import com.nido.nido_backend.refresh_token.RefreshTokenRepository;
import com.nido.nido_backend.user.dto.RegisterUserRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class UserService {

    private static final long DEMO_START_LOCK_KEY = 216L;

    private final UserRepository userRepository;
    private final PasswordEncoder encoder;
    private final String demoPasswordHash;
    private final RefreshTokenRepository refreshTokenRepository;
    private final long demoUserExp;

    public UserService(UserRepository userRepository,
                       PasswordEncoder encoder,
                       RefreshTokenRepository refreshTokenRepository,
                       @Value("${demo.user.expiration}") long demoUserExp) {
        this.userRepository = userRepository;
        this.encoder = encoder;
        this.demoPasswordHash = encoder.encode(UUID.randomUUID().toString());
        this.refreshTokenRepository = refreshTokenRepository;
        this.demoUserExp = demoUserExp;
    }

    public Optional<String> getUserEmail(UUID userId) {
        return userRepository.findEmailByUserId(userId);
    }

    public Optional<Boolean> checkUserIsDemo(UUID userId) {
        return userRepository.findIsDemoByUserId(userId);
    }

    public boolean lockIfDemo(UUID userId) {
        return userRepository.lockDemoUser(userId).isPresent();
    }

    public UserEntity findByEmail(String email) {
        return userRepository.findByEmail(email).orElseThrow(() -> new NoSuchElementException("No user found associated with the provided email address."));
    }

    public UserEntity saveUser(RegisterUserRequest input, boolean isDemo) {
        UserEntity user = new UserEntity();

        user.setFirstName(input.getFirstName());
        user.setLastName(input.getLastName());
        user.setEmail(input.getEmail());
        user.setPassword(isDemo ? demoPasswordHash : encoder.encode(input.getPassword()));
        user.setDemo(isDemo);

        return userRepository.save(user);
    }

    @Transactional
    public void deleteUser(UUID userId) {
        userRepository.findByUserId(userId)
                .ifPresent(user -> user.setDeletedAt(Instant.now()));
    }

    @Scheduled(fixedRate = 3600000)
    @Transactional
    public void deleteRemovedAndExpiredUsers() {
        Instant demoCutoff = Instant.now().minus(demoUserExp, ChronoUnit.MILLIS);
        userRepository.deleteSoftDeletedUsers(demoCutoff);
    }

    @Transactional
    public void limitDemoUsers() {
        userRepository.lockDemoStarts(DEMO_START_LOCK_KEY);
        List<UUID> userIds = userRepository.getActiveDemoUsers(Instant.now());
        if (userIds.size() < 10) return;

        UUID oldestDemoId = userIds.getFirst();
        refreshTokenRepository.deleteByUserId(oldestDemoId);
        deleteUser(oldestDemoId);
    }
 }
