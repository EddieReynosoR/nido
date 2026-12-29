package com.nido.nido_backend.user;

import com.nido.nido_backend.note.NoteEntity;
import com.nido.nido_backend.note.NoteRepository;
import com.nido.nido_backend.spaces.SpaceEntity;
import com.nido.nido_backend.spaces.SpaceRepository;
import com.nido.nido_backend.topic.TopicEntity;
import com.nido.nido_backend.topic.TopicRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.config.FixedRateTask;
import org.springframework.scheduling.config.ScheduledTask;
import org.springframework.scheduling.config.ScheduledTaskHolder;
import org.springframework.test.context.ActiveProfiles;

import java.time.Duration;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class UserServiceTest {

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SpaceRepository spaceRepository;

    @Autowired
    private TopicRepository topicRepository;

    @Autowired
    private NoteRepository noteRepository;

    @Autowired
    private ScheduledTaskHolder scheduledTaskHolder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void erasesASoftDeletedUserWithItsSpacesTopicsAndNotes() {
        UserEntity user = new UserEntity();
        user.setFirstName("Deleted");
        user.setLastName("User");
        user.setEmail(UUID.randomUUID() + "@nido.test");
        user.setPassword("hash");
        user.setDeletedAt(Instant.now());
        user = userRepository.saveAndFlush(user);

        SpaceEntity space = new SpaceEntity();
        space.setName("Space");
        space.setUserId(user.getUserId());
        space = spaceRepository.saveAndFlush(space);

        TopicEntity topic = new TopicEntity();
        topic.setName("Topic");
        topic.setColor("000000");
        topic.setSpaceId(space.getSpaceId());
        topic = topicRepository.saveAndFlush(topic);

        NoteEntity note = new NoteEntity();
        note.setTitle("Note");
        note.setContent("[]");
        note.setSpaceId(space.getSpaceId());
        note.setTopicId(topic.getTopicId());
        note.setUpdatedAt(Instant.now());
        note = noteRepository.saveAndFlush(note);

        userService.deleteRemovedAndExpiredUsers();

        assertFalse(userRepository.existsById(user.getUserId()));
        assertFalse(spaceRepository.existsById(space.getSpaceId()));
        assertFalse(topicRepository.existsById(topic.getTopicId()));
        assertFalse(noteRepository.existsById(note.getNoteId()));
    }

    @Test
    void erasesASoftDeletedDemoUser() {
        UserEntity demo = new UserEntity();
        demo.setFirstName("Demo");
        demo.setLastName("User");
        demo.setEmail(UUID.randomUUID() + "@nido.test");
        demo.setPassword("hash");
        demo.setDemo(true);
        demo.setDeletedAt(Instant.now());
        demo = userRepository.saveAndFlush(demo);

        userService.deleteRemovedAndExpiredUsers();

        assertFalse(userRepository.existsById(demo.getUserId()));
    }

    @Test
    void erasesADemoUserCreatedMoreThanAnHourAgoThatWasNeverDeleted() {
        UserEntity demo = new UserEntity();
        demo.setFirstName("Demo");
        demo.setLastName("User");
        demo.setEmail(UUID.randomUUID() + "@nido.test");
        demo.setPassword("hash");
        demo.setDemo(true);
        demo = userRepository.saveAndFlush(demo);
        jdbcTemplate.update("UPDATE users SET created_at = ? WHERE user_id = ?",
                Timestamp.from(Instant.now().minus(Duration.ofHours(2))), demo.getUserId());

        userService.deleteRemovedAndExpiredUsers();

        assertFalse(userRepository.existsById(demo.getUserId()));
    }

    @Test
    void erasesAnExpiredDemoUserWithItsSpacesTopicsAndNotes() {
        UserEntity demo = new UserEntity();
        demo.setFirstName("Demo");
        demo.setLastName("User");
        demo.setEmail(UUID.randomUUID() + "@nido.test");
        demo.setPassword("hash");
        demo.setDemo(true);
        demo = userRepository.saveAndFlush(demo);
        jdbcTemplate.update("UPDATE users SET created_at = ? WHERE user_id = ?",
                Timestamp.from(Instant.now().minus(Duration.ofHours(2))), demo.getUserId());

        SpaceEntity space = new SpaceEntity();
        space.setName("Space");
        space.setUserId(demo.getUserId());
        space = spaceRepository.saveAndFlush(space);

        TopicEntity topic = new TopicEntity();
        topic.setName("Topic");
        topic.setColor("000000");
        topic.setSpaceId(space.getSpaceId());
        topic = topicRepository.saveAndFlush(topic);

        NoteEntity note = new NoteEntity();
        note.setTitle("Note");
        note.setContent("[]");
        note.setSpaceId(space.getSpaceId());
        note.setTopicId(topic.getTopicId());
        note.setUpdatedAt(Instant.now());
        note = noteRepository.saveAndFlush(note);

        userService.deleteRemovedAndExpiredUsers();

        assertFalse(userRepository.existsById(demo.getUserId()));
        assertFalse(spaceRepository.existsById(space.getSpaceId()));
        assertFalse(topicRepository.existsById(topic.getTopicId()));
        assertFalse(noteRepository.existsById(note.getNoteId()));
    }

    @Test
    void keepsAnActiveRegularUserEvenIfCreatedLongAgo() {
        UserEntity user = new UserEntity();
        user.setFirstName("Regular");
        user.setLastName("User");
        user.setEmail(UUID.randomUUID() + "@nido.test");
        user.setPassword("hash");
        user = userRepository.saveAndFlush(user);
        jdbcTemplate.update("UPDATE users SET created_at = ? WHERE user_id = ?",
                Timestamp.from(Instant.now().minus(Duration.ofDays(365))), user.getUserId());

        userService.deleteRemovedAndExpiredUsers();

        assertTrue(userRepository.existsById(user.getUserId()));
        userRepository.deleteById(user.getUserId());
    }

    @Test
    void keepsADemoUserCreatedLessThanAnHourAgo() {
        UserEntity demo = new UserEntity();
        demo.setFirstName("Demo");
        demo.setLastName("User");
        demo.setEmail(UUID.randomUUID() + "@nido.test");
        demo.setPassword("hash");
        demo.setDemo(true);
        demo = userRepository.saveAndFlush(demo);
        jdbcTemplate.update("UPDATE users SET created_at = ? WHERE user_id = ?",
                Timestamp.from(Instant.now().minus(Duration.ofMinutes(30))), demo.getUserId());

        userService.deleteRemovedAndExpiredUsers();

        assertTrue(userRepository.existsById(demo.getUserId()));
        userRepository.deleteById(demo.getUserId());
    }

    @Test
    void cleanupIsScheduledEveryHour() {
        ScheduledTask cleanup = scheduledTaskHolder.getScheduledTasks().stream()
                .filter(task -> task.toString().contains("deleteRemovedAndExpiredUsers"))
                .findFirst()
                .orElseThrow();

        FixedRateTask task = assertInstanceOf(FixedRateTask.class, cleanup.getTask());
        assertEquals(Duration.ofHours(1), task.getIntervalDuration());
    }
}
