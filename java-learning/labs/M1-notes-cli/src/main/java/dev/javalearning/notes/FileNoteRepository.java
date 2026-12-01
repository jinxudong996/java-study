package dev.javalearning.notes;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

public final class FileNoteRepository implements NoteRepository {
    private final JsonSnapshotStore store;
    private InMemoryNoteRepository current;

    public FileNoteRepository(JsonSnapshotStore store) {
        this.store = store;
        this.current = new InMemoryNoteRepository(store.load());
    }

    private void commit(Consumer<InMemoryNoteRepository> change) {
        InMemoryNoteRepository candidate = new InMemoryNoteRepository(current.findAll());
        change.accept(candidate);
        store.save(candidate.findAll());
        current = candidate;
    }

    @Override public void insert(Note note) { commit(candidate -> candidate.insert(note)); }
    @Override public void update(Note note) { commit(candidate -> candidate.update(note)); }
    @Override public void delete(UUID id) { commit(candidate -> candidate.delete(id)); }
    @Override public Optional<Note> findById(UUID id) { return current.findById(id); }
    @Override public List<Note> findAll() { return current.findAll(); }
}
