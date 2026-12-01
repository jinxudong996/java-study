package dev.javalearning.notes;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public final class Note {
    private final UUID id;
    private final String title;
    private final String content;
    private final Instant createdAt;
    private final Instant updatedAt;

    public Note(UUID id, String title, String content, Instant createdAt, Instant updatedAt) {
        this.id = Objects.requireNonNull(id, "id");
        this.title = new TitlePolicy().normalize(title);
        this.content = Objects.requireNonNull(content, "content");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt");
        if (updatedAt.isBefore(createdAt)) {
            throw new IllegalArgumentException("updatedAt precedes createdAt");
        }
    }

    public Note withChanges(String title, String content, Instant now) {
        return new Note(id, title, content, createdAt, now);
    }

    public UUID id() { return id; }
    public String title() { return title; }
    public String content() { return content; }
    public Instant createdAt() { return createdAt; }
    public Instant updatedAt() { return updatedAt; }
}
