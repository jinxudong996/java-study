package dev.javalearning.notes;

import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import static dev.javalearning.notes.NoteTest.*;
import static org.junit.jupiter.api.Assertions.*;

class NoteQueriesTest {
    @Test void searchesSortsAndKeepsInputIntact() {
        Note second = new Note(UUID.fromString("00000000-0000-0000-0000-000000000002"), "SQL", "JAVA", NOW, NOW);
        List<Note> source = List.of(second, note());
        assertEquals(List.of(ID, second.id()), NoteQueries.searchStream(source, " java ").stream().map(Note::id).toList());
        assertEquals(NoteQueries.searchLoop(source, "java"), NoteQueries.searchStream(source, "java"));
        assertEquals(List.of(second, note()).stream().map(Note::id).toList(), source.stream().map(Note::id).toList());
    }
    @Test void sortsByTimeBeforeId() {
        Note newer = new Note(UUID.randomUUID(), "新笔记", "", NOW, NOW.plusSeconds(1));
        assertSame(newer, NoteQueries.searchStream(List.of(note(), newer), "").getFirst());
    }
    @Test void handlesEmptyAndNullKeywords() {
        assertEquals(List.of(), NoteQueries.searchStream(List.of(), "x"));
        assertEquals(1, NoteQueries.searchStream(List.of(note()), "  ").size());
        assertThrows(IllegalArgumentException.class, () -> NoteQueries.searchStream(List.of(), null));
    }
    @Test void countsByBusinessDateInBothImplementations() {
        Instant beforeMidnight = Instant.parse("2026-11-24T15:59:59Z");
        Instant afterMidnight = Instant.parse("2026-11-24T16:00:00Z");
        Note before = new Note(ID, "午夜前", "", beforeMidnight, beforeMidnight);
        Note after = new Note(UUID.fromString("00000000-0000-0000-0000-000000000002"),
                "午夜后", "", afterMidnight, afterMidnight);
        // Reverse calendar order to test encounter order independently of Map.equals.
        List<Note> source = List.of(after, before);
        LocalDate day24 = LocalDate.of(2026, 11, 24);
        LocalDate day25 = LocalDate.of(2026, 11, 25);
        Map<LocalDate, Long> shanghai = Map.of(day24, 1L, day25, 1L);
        ZoneId zone = ZoneId.of("Asia/Shanghai");
        assertEquals(shanghai, NoteQueries.countLoop(source, zone));
        assertEquals(shanghai, NoteQueries.countStream(source, zone));
        assertEquals(List.of(day25, day24),
                new ArrayList<>(NoteQueries.countLoop(source, zone).keySet()));
        assertEquals(List.of(day25, day24),
                new ArrayList<>(NoteQueries.countStream(source, zone).keySet()));
        Map<LocalDate, Long> utc = Map.of(day24, 2L);
        assertEquals(utc, NoteQueries.countLoop(source, ZoneId.of("UTC")));
        assertEquals(utc, NoteQueries.countStream(source, ZoneId.of("UTC")));
        assertEquals(List.of(after, before), source);
        assertTrue(NoteQueries.countLoop(List.of(), zone).isEmpty());
        assertTrue(NoteQueries.countStream(List.of(), zone).isEmpty());
    }
    @Test void bothSearchesAgreeWithIndependentNoMatchExpectation() {
        assertEquals(List.of(), NoteQueries.searchLoop(List.of(note()), "not-present"));
        assertEquals(List.of(), NoteQueries.searchStream(List.of(note()), "not-present"));
    }
    @Test void duplicateKeyMergePoliciesAreExplicit() {
        Note first = note();
        Note second = first.withChanges("SQL", "", NOW);
        assertEquals(Map.of(ID, "Java"), List.of(first, second).stream()
                .collect(Collectors.toMap(Note::id, Note::title, (a, b) -> a)));
        assertEquals(Map.of(ID, "SQL"), List.of(first, second).stream()
                .collect(Collectors.toMap(Note::id, Note::title, (a, b) -> b)));
    }
    @Test void duplicateKeysNeedADecision() {
        Note note = note();
        assertThrows(IllegalStateException.class, () -> List.of(note, note).stream()
                .collect(Collectors.toMap(Note::id, Note::title)));
    }
    @Test void streamCannotBeConsumedTwice() {
        var stream = List.of(note()).stream();
        assertEquals(1, stream.count());
        assertThrows(IllegalStateException.class, stream::count);
    }
}
