package dev.javalearning.notes;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static dev.javalearning.notes.NotesException.Code.*;

public final class InMemoryNoteRepository implements NoteRepository {
    private final Map<UUID, Note> notes = new LinkedHashMap<>();

    public InMemoryNoteRepository() { }

    public InMemoryNoteRepository(List<Note> initial) {
        initial.forEach(this::insert);
    }

    @Override
    public void insert(Note note) {
        if (notes.putIfAbsent(note.id(), note) != null) {
            throw new NotesException(DUPLICATE_ID, "duplicate note: " + note.id());
        }
    }

    @Override
    public void update(Note note) {
        if (!notes.containsKey(note.id())) {
            throw new NotesException(NOT_FOUND, "note not found: " + note.id());
        }
        notes.put(note.id(), note);
    }

    @Override
    public void delete(UUID id) {
        if (notes.remove(id) == null) {
            throw new NotesException(NOT_FOUND, "note not found: " + id);
        }
    }

    @Override
    public Optional<Note> findById(UUID id) { return Optional.ofNullable(notes.get(id)); }

    @Override
    public List<Note> findAll() { return List.copyOf(notes.values()); }
}
