package com.nido.nido_backend.user;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void findByEmailDoesNotReturnADeactivatedUser() {
        persistDeactivatedUser("deactivated@nido.test");

        assertTrue(userRepository.findByEmail("deactivated@nido.test").isEmpty());
    }

    @Test
    void findByUserIdDoesNotReturnADeactivatedUser() {
        UserEntity user = persistDeactivatedUser("deactivated@nido.test");

        assertTrue(userRepository.findByUserId(user.getUserId()).isEmpty());
    }

    @Test
    void findEmailByUserIdDoesNotReturnADeactivatedUser() {
        UserEntity user = persistDeactivatedUser("deactivated@nido.test");

        assertTrue(userRepository.findEmailByUserId(user.getUserId()).isEmpty());
    }

    @Test
    void findByEmailReturnsAnActiveUser() {
        UserEntity user = persistUser("active@nido.test");

        UserEntity found = userRepository.findByEmail("active@nido.test").orElseThrow();

        assertEquals(user.getUserId(), found.getUserId());
    }

    @Test
    void findByUserIdReturnsAnActiveUser() {
        UserEntity user = persistUser("active@nido.test");

        UserEntity found = userRepository.findByUserId(user.getUserId()).orElseThrow();

        assertEquals("active@nido.test", found.getEmail());
    }

    @Test
    void findEmailByUserIdReturnsAnActiveUser() {
        UserEntity user = persistUser("active@nido.test");

        assertEquals(Optional.of("active@nido.test"), userRepository.findEmailByUserId(user.getUserId()));
    }

    private UserEntity persistUser(String email) {
        UserEntity user = new UserEntity();
        user.setFirstName("Test");
        user.setLastName("User");
        user.setEmail(email);
        user.setPassword("hash");
        entityManager.persistAndFlush(user);
        entityManager.clear();

        return user;
    }

    private UserEntity persistDeactivatedUser(String email) {
        UserEntity user = persistUser(email);
        UserEntity managed = entityManager.find(UserEntity.class, user.getUserId());
        managed.setActive(false);
        entityManager.flush();
        entityManager.clear();

        return managed;
    }
}
