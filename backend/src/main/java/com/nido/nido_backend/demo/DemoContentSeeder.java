package com.nido.nido_backend.demo;

import com.nido.nido_backend.note.NoteService;
import com.nido.nido_backend.note.dto.CreateNoteRequest;
import com.nido.nido_backend.spaces.SpaceService;
import com.nido.nido_backend.topic.TopicService;
import com.nido.nido_backend.topic.dto.TopicRequest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.UUID;

@Component
public class DemoContentSeeder {

    private final SpaceService spaceService;
    private final TopicService topicService;
    private final NoteService noteService;
    private final List<DemoSpace> content;

    public DemoContentSeeder(SpaceService spaceService, TopicService topicService, NoteService noteService, ObjectMapper objectMapper) {
        this.spaceService = spaceService;
        this.topicService = topicService;
        this.noteService = noteService;
        this.content = readContent(objectMapper);
    }

    public void seed(String userId) {
        for (DemoSpace space : content) {
            UUID spaceId = spaceService.createSpace(space.name(), userId).spaceId();
            space.topics().forEach(topic -> createTopic(topic, spaceId, null, userId));
        }
    }

    private void createTopic(DemoTopic topic, UUID spaceId, String parentTopicId, String userId) {
        var request = new TopicRequest(topic.name(), topic.color(), spaceId.toString(), parentTopicId);
        UUID topicId = topicService.createTopic(request, userId).getTopicId();

        topic.notes().forEach(note -> noteService.createNote(
                new CreateNoteRequest(note.title(), note.content(), spaceId, topicId, false), userId));
        topic.topics().forEach(child -> createTopic(child, spaceId, topicId.toString(), userId));
    }

    private static List<DemoSpace> readContent(ObjectMapper objectMapper) {
        try (InputStream input = new ClassPathResource("demo/content.json").getInputStream()) {
            return objectMapper.readValue(input, new TypeReference<>() {});
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private record DemoSpace(String name, List<DemoTopic> topics) {
        DemoSpace {
            topics = topics == null ? List.of() : topics;
        }
    }

    private record DemoTopic(String name, String color, List<DemoTopic> topics, List<DemoNote> notes) {
        DemoTopic {
            topics = topics == null ? List.of() : topics;
            notes = notes == null ? List.of() : notes;
        }
    }

    private record DemoNote(String title, JsonNode content) {}
}
