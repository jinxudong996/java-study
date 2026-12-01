package dev.javalearning.notes;

import org.junit.jupiter.api.Test;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import static dev.javalearning.notes.NoteTest.*;
import static org.junit.jupiter.api.Assertions.*;

class RepositoryTest {
    @Test void supportsCreateGetUpdateDelete() {
        NoteService service = new NoteService(new InMemoryNoteRepository(),
                Clock.fixed(NOW, ZoneOffset.UTC), () -> ID);
        Note created = service.create(new NoteInput(" Java ", "正文"));
        assertEquals(ID, created.id());
        assertEquals(NOW, created.createdAt());
        service.update(ID, new NoteInput("SQL", "新正文"));
        assertEquals("SQL", service.get(ID).title());
        service.delete(ID);
        NotesException failure = assertThrows(NotesException.class, () -> service.get(ID));
        assertEquals(NotesException.Code.NOT_FOUND, failure.code());
    }
    @Test void duplicateInsertDoesNotReplaceExistingNote() {
        var repository = new InMemoryNoteRepository(List.of(note()));
        NotesException failure = assertThrows(NotesException.class,
                () -> repository.insert(note().withChanges("SQL", "", NOW)));
        assertEquals(NotesException.Code.DUPLICATE_ID, failure.code());
        assertEquals("Java", repository.findById(ID).orElseThrow().title());
    }
    @Test void missingUpdateAndRepeatedDeleteHaveExplicitErrors() {
        var repository = new InMemoryNoteRepository();
        assertThrows(NotesException.class, () -> repository.update(note()));
        assertThrows(NotesException.class, () -> repository.delete(ID));
    }
    @Test void resultCannotModifyRepository() {
        var repository = new InMemoryNoteRepository(List.of(note()));
        assertThrows(UnsupportedOperationException.class, () -> repository.findAll().clear());
        assertEquals(1, repository.findAll().size());
    }
    @Test void pageCopiesItsInput() {
        var source = new java.util.ArrayList<>(List.of(note()));
        Page<Note> page = new Page<>(source, 1);
        source.clear();
        assertEquals(1, page.items().size());
        assertThrows(IllegalArgumentException.class, () -> new Page<>(page.items(), 0));
    }
    @Test void servicePropagatesInfrastructureFailureThroughInterface() {
        NoteRepository broken = new NoteRepository() {
            public void insert(Note note) { throw new NotesException(NotesException.Code.STORAGE, "injected"); }
            public void update(Note note) { throw new UnsupportedOperationException(); }
            public void delete(UUID id) { throw new UnsupportedOperationException(); }
            public java.util.Optional<Note> findById(UUID id) { throw new UnsupportedOperationException(); }
            public List<Note> findAll() { throw new UnsupportedOperationException(); }
        };
        NoteService service = new NoteService(broken, Clock.fixed(NOW, ZoneOffset.UTC), () -> ID);
        assertEquals(NotesException.Code.STORAGE,
                assertThrows(NotesException.class, () -> service.create(new NoteInput("Java", ""))).code());
    }
}
