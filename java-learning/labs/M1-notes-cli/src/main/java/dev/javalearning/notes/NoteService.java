package dev.javalearning.notes;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

import static dev.javalearning.notes.NotesException.Code.NOT_FOUND;

public final class NoteService {
    private final NoteRepository repository;
    private final Clock clock;
    private final Supplier<UUID> ids;

    public NoteService(NoteRepository repository, Clock clock, Supplier<UUID> ids) {
        this.repository = Objects.requireNonNull(repository);
        this.clock = Objects.requireNonNull(clock);
        this.ids = Objects.requireNonNull(ids);
    }

    public Note create(NoteInput input) {
        Instant now = clock.instant();
        Note note = new Note(ids.get(), input.title(), input.content(), now, now);
        repository.insert(note);
        return note;
    }

    public Note get(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new NotesException(NOT_FOUND, "note not found: " + id));
    }

    public Note update(UUID id, NoteInput input) {
        Note changed = get(id).withChanges(input.title(), input.content(), clock.instant());
        repository.update(changed);
        return changed;
    }

    public void delete(UUID id) { repository.delete(id); }

    public List<Note> search(String keyword) {
        return NoteQueries.searchStream(repository.findAll(), keyword);
    }
}
