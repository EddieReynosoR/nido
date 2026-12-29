package com.nido.nido_backend.user;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<UserEntity, UUID> {
    @Query("""
        SELECT u FROM UserEntity u
        WHERE u.userId=:userId
            AND u.deletedAt IS NULL
    """)
    Optional<UserEntity> findByUserId(@Param("userId") UUID userId);

    @Query("""
        SELECT u FROM UserEntity u
        WHERE u.email=:email
            AND u.deletedAt IS NULL
    """)
    Optional<UserEntity> findByEmail(@Param("email") String email);

    @Query("""
        SELECT u.email FROM UserEntity u
        WHERE u.userId=:userId
            AND u.deletedAt IS NULL
    """)
    Optional<String> findEmailByUserId(@Param("userId") UUID userId);

    @Query("""
        SELECT u.isDemo FROM UserEntity u
        WHERE u.userId=:userId
            AND u.deletedAt IS NULL
    """)
    Optional<Boolean> findIsDemoByUserId(@Param("userId") UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT u FROM UserEntity u
        WHERE u.userId = :userId
            AND u.isDemo
            AND u.deletedAt IS NULL
    """)
    Optional<UserEntity> lockDemoUser(@Param("userId") UUID userId);

    @Modifying
    @Query("""
        DELETE FROM UserEntity u
        WHERE u.deletedAt IS NOT NULL
           OR (u.isDemo IS TRUE AND u.createdAt < :cutoff)
    """)
    void deleteSoftDeletedUsers(@Param("cutoff") Instant cutoff);

    @Query("""
        SELECT u.userId FROM UserEntity u
        JOIN RefreshTokenEntity r ON r.userId = u.userId
        WHERE r.expiresAt > :now
            AND u.deletedAt IS NULL
            AND u.isDemo
        ORDER BY r.expiresAt ASC
    """)
    List<UUID> getActiveDemoUsers(@Param("now") Instant now);

    @Query(value = "SELECT CAST(pg_advisory_xact_lock(:key) AS text)", nativeQuery = true)
    String lockDemoStarts(@Param("key") long key);
}
