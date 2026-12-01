package dev.javalearning.notes;

import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static dev.javalearning.notes.NoteTest.*;
import static org.junit.jupiter.api.Assertions.*;

class CollectionContractsTest {
    static final class MutableKey {
        int code;
        MutableKey(int code) { this.code = code; }
        @Override public boolean equals(Object other) {
            return other instanceof MutableKey key && key.code == code;
        }
        @Override public int hashCode() { return code; }
    }

    record StableKey(int code) { }

    @Test void hashKeyMustKeepItsEqualityStateWhileStored() {
        MutableKey key = new MutableKey(1);
        Set<MutableKey> broken = new HashSet<>();
        broken.add(key);
        key.code = 2;
        assertFalse(broken.contains(key));
        assertEquals(1, broken.size());
        assertTrue(Set.of(new StableKey(1)).contains(new StableKey(1)));
    }

    @Test void deduplicatesByIdKeepingFirstRatherThanByNoteIdentity() {
        Note first = note();
        Note changed = first.withChanges("SQL", "", NOW);
        assertEquals(2, new HashSet<>(List.of(first, changed)).size());
        Set<UUID> seen = new HashSet<>();
        List<Note> unique = new ArrayList<>();
        for (Note item : List.of(first, changed)) {
            if (seen.add(item.id())) unique.add(item);
        }
        assertEquals(List.of(first), unique);
    }

    @Test void repositoryResultIsASnapshotRatherThanALiveView() {
        var repository = new InMemoryNoteRepository(List.of(note()));
        List<Note> snapshot = repository.findAll();
        repository.insert(new Note(UUID.fromString("00000000-0000-0000-0000-000000000002"),
                "SQL", "", NOW, NOW));
        assertEquals(1, snapshot.size());
        assertEquals(2, repository.findAll().size());
    }
}
