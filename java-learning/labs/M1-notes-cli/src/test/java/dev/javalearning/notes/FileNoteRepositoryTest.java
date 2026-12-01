package dev.javalearning.notes;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import static dev.javalearning.notes.NoteTest.*;
import static org.junit.jupiter.api.Assertions.*;

class FileNoteRepositoryTest {
    @TempDir Path directory;
    private Path target() { return directory.resolve("notes.json"); }
    private FileNoteRepository open() { return new FileNoteRepository(new JsonSnapshotStore(target())); }

    @Test void absentFileStartsEmptyWithoutWriting() {
        assertTrue(open().findAll().isEmpty());
        assertFalse(Files.exists(target()));
    }
    @Test void restoresChineseNewlinesQuotesAndTime() {
        FileNoteRepository repository = open();
        repository.insert(note().withChanges("Java 🙂", "中文\n\"引号\"\\路径", NOW));
        var restored = open().findById(ID).orElseThrow();
        assertEquals("中文\n\"引号\"\\路径", restored.content());
        assertEquals(NOW, restored.createdAt());
        assertEquals("Java 🙂", restored.title());
    }
    @Test void updatesAndDeletesSurviveRestart() {
        FileNoteRepository repository = open();
        repository.insert(note());
        repository.update(note().withChanges("SQL", "", NOW.plusSeconds(1)));
        assertEquals("SQL", open().findById(ID).orElseThrow().title());
        repository.delete(ID);
        assertTrue(open().findAll().isEmpty());
    }
    @Test void corruptFileIsRetained() throws IOException {
        Files.writeString(target(), "{broken");
        assertThrows(NotesException.class, this::open);
        assertEquals("{broken", Files.readString(target()));
    }
    @Test void rejectsUnsupportedSchemaMissingFieldsAndTrailingJson() throws IOException {
        for (String json : List.of("", "null", "{}", "{\"schemaVersion\":2,\"notes\":[]}",
                "{\"schemaVersion\":1,\"notes\":[]} {}",
                "{\"schemaVersion\":1,\"notes\":[],\"notes\":[]}",
                "{\"schemaVersion\":1,\"notes\":[{}]}")) {
            Files.writeString(target(), json);
            assertThrows(NotesException.class, this::open, json);
            assertEquals(json, Files.readString(target()));
        }
    }
    @Test void rejectsDuplicateIdsOnLoad() throws IOException {
        new JsonSnapshotStore(target()).save(List.of(note(), note()));
        assertThrows(NotesException.class, this::open);
    }
    @Test void rejectsOversizedSnapshot() throws IOException {
        Files.write(target(), new byte[JsonSnapshotStore.MAX_BYTES + 1]);
        assertThrows(NotesException.class, this::open);
    }
    @Test void failureBeforeReplacementPreservesDiskAndMemory() throws IOException {
        open().insert(note());
        byte[] original = Files.readAllBytes(target());
        JsonSnapshotStore brokenStore = new JsonSnapshotStore(target(), (temporary, destination) -> {
            assertTrue(Files.size(temporary) > 0);
            throw new IOException("injected before replacement");
        });
        FileNoteRepository repository = new FileNoteRepository(brokenStore);
        NotesException failure = assertThrows(NotesException.class,
                () -> repository.update(note().withChanges("SQL", "", NOW)));
        assertInstanceOf(IOException.class, failure.getCause());
        assertArrayEquals(original, Files.readAllBytes(target()));
        assertEquals("Java", repository.findById(ID).orElseThrow().title());
        assertEquals("Java", open().findById(ID).orElseThrow().title());
        try (var paths = Files.list(directory)) {
            assertEquals(List.of(target()), paths.toList());
        }
    }
    @Test void repeatedOperationsPreserveDataAndReturnBusinessErrors() throws IOException {
        var repository = open();
        repository.insert(note());
        byte[] original = Files.readAllBytes(target());
        NotesException duplicate = assertThrows(NotesException.class, () -> repository.insert(note()));
        assertEquals(NotesException.Code.DUPLICATE_ID, duplicate.code());
        assertArrayEquals(original, Files.readAllBytes(target()));
        repository.delete(ID);
        NotesException missing = assertThrows(NotesException.class, () -> repository.delete(ID));
        assertEquals(NotesException.Code.NOT_FOUND, missing.code());
        assertTrue(open().findAll().isEmpty());
    }
    @Test void directoryCannotMasqueradeAsMissingFile() throws IOException {
        Files.createDirectory(target());
        assertThrows(NotesException.class, this::open);
    }
}
