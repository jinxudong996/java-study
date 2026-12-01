package dev.javalearning.notes;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.UUID;

import static dev.javalearning.notes.NoteTest.*;
import static org.junit.jupiter.api.Assertions.*;

/** Chapter 06: no calls to the later Stream implementation. */
class LoopNoteQueriesTest {
    @Test void sortsByUpdatedTimeThenIdWithoutMutatingInput() {
        Note first = note();
        Note second = new Note(UUID.fromString("00000000-0000-0000-0000-000000000002"),
                "SQL", "JAVA", NOW, NOW);
        Note newest = new Note(UUID.fromString("00000000-0000-0000-0000-000000000003"),
                "Java 进阶", "", NOW, NOW.plusSeconds(1));
        List<Note> input = List.of(second, first, newest);
        assertEquals(List.of(newest, first, second), NoteQueries.searchLoop(input, " java "));
        assertEquals(List.of(second, first, newest), input);
    }

    @Test void coversTitleBodyNoMatchEmptyAndNull() {
        Note bodyOnly = new Note(UUID.fromString("00000000-0000-0000-0000-000000000002"),
                "SQL", "JAVA", NOW, NOW);
        assertEquals(List.of(bodyOnly), NoteQueries.searchLoop(List.of(bodyOnly), "java"));
        Note titleOnly = note();
        assertEquals(List.of(titleOnly), NoteQueries.searchLoop(List.of(titleOnly), "java"));
        assertTrue(NoteQueries.searchLoop(List.of(note()), "missing").isEmpty());
        assertTrue(NoteQueries.searchLoop(List.of(), "java").isEmpty());
        assertEquals(1, NoteQueries.searchLoop(List.of(note()), " \t").size());
        assertThrows(IllegalArgumentException.class, () -> NoteQueries.searchLoop(List.of(), null));
    }
}
