package com.nido.nido_backend.user;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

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

    private UserEntity persistDeactivatedUser(String email) {
        UserEntity user = new UserEntity();
        user.setFirstName("Deactivated");
        user.setLastName("User");
        user.setEmail(email);
        user.setPassword("hash");
        entityManager.persistAndFlush(user);

        user.setActive(false);
        entityManager.flush();
        entityManager.clear();

        return user;
    }
}
