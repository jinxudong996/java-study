package dev.javalearning.notes;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static dev.javalearning.notes.NotesException.Code.STORAGE;

public final class JsonSnapshotStore {
    public static final int MAX_BYTES = 2 * 1024 * 1024;
    private final Path target;
    private final Replacer replacer;
    private final ObjectMapper mapper = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION);

    @FunctionalInterface
    public interface Replacer {
        void replace(Path temporary, Path target) throws IOException;
    }

    public JsonSnapshotStore(Path target) {
        this(target, (temporary, destination) -> Files.move(temporary, destination,
                StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING));
    }

    public JsonSnapshotStore(Path target, Replacer replacer) {
        this.target = target.toAbsolutePath().normalize();
        this.replacer = replacer;
    }

    public record StoredNote(UUID id, String title, String content,
                             String createdAt, String updatedAt) {
        static StoredNote from(Note note) {
            return new StoredNote(note.id(), note.title(), note.content(),
                    note.createdAt().toString(), note.updatedAt().toString());
        }
        Note toNote() {
            return new Note(id, title, content, Instant.parse(createdAt), Instant.parse(updatedAt));
        }
    }

    public record Snapshot(Integer schemaVersion, List<StoredNote> notes) { }

    public List<Note> load() {
        byte[] bytes;
        try (InputStream input = Files.newInputStream(target)) {
            bytes = input.readNBytes(MAX_BYTES + 1);
        } catch (NoSuchFileException missing) {
            return List.of();
        } catch (IOException failure) {
            throw new NotesException(STORAGE, "cannot read snapshot: " + target, failure);
        }
        try {
            if (bytes.length > MAX_BYTES) throw new IOException("snapshot exceeds 2 MiB");
            Snapshot snapshot = mapper.readValue(bytes, Snapshot.class);
            if (snapshot == null || !Integer.valueOf(1).equals(snapshot.schemaVersion())
                    || snapshot.notes() == null) {
                throw new IOException("invalid snapshot or unsupported schemaVersion");
            }
            List<Note> notes = snapshot.notes().stream().map(StoredNote::toNote).toList();
            // 重用仓库的标识唯一性检查；禁止重复 ID 被 Map 静默覆盖。
            return new InMemoryNoteRepository(notes).findAll();
        } catch (IOException | RuntimeException failure) {
            throw new NotesException(STORAGE, "invalid snapshot: " + target, failure);
        }
    }

    public void save(List<Note> notes) {
        Path temporary = null;
        NotesException pending = null;
        try {
            Snapshot snapshot = new Snapshot(1, notes.stream().map(StoredNote::from).toList());
            byte[] bytes = mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(snapshot);
            if (bytes.length > MAX_BYTES) throw new IOException("snapshot exceeds 2 MiB");
            Files.createDirectories(target.getParent());
            temporary = Files.createTempFile(target.getParent(), "notes-", ".tmp");
            Files.write(temporary, bytes);
            replacer.replace(temporary, target);
        } catch (IOException failure) {
            pending = new NotesException(STORAGE, "cannot save snapshot: " + target, failure);
            throw pending;
        } finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException cleanupFailure) {
                    if (pending != null) pending.addSuppressed(cleanupFailure);
                    else throw new NotesException(STORAGE, "cannot clean temporary: " + temporary, cleanupFailure);
                }
            }
        }
    }
}
