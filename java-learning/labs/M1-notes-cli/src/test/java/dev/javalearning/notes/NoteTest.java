package dev.javalearning.notes;

import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class NoteTest {
    static final Instant NOW = Instant.parse("2026-11-25T02:00:00Z");
    static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    static Note note() { return new Note(ID, " Java ", "正文", NOW, NOW); }

    @Test void normalizesTitleAndPreservesContent() {
        Note note = new Note(ID, " Java ", "  正文\n", NOW, NOW);
        assertEquals("Java", note.title());
        assertEquals("  正文\n", note.content());
    }
    @Test void rejectsNullAndBlankTitle() {
        assertThrows(IllegalArgumentException.class, () -> new Note(ID, null, "", NOW, NOW));
        assertThrows(IllegalArgumentException.class, () -> new Note(ID, "\t\n", "", NOW, NOW));
    }
    @Test void countsCodePoints() {
        assertEquals("🙂".repeat(20), new Note(ID, "🙂".repeat(20), "", NOW, NOW).title());
        assertThrows(IllegalArgumentException.class, () -> new Note(ID, "🙂".repeat(21), "", NOW, NOW));
    }
    @Test void rejectsMissingRequiredFieldsAndReversedTime() {
        assertThrows(NullPointerException.class, () -> new Note(null, "Java", "", NOW, NOW));
        assertThrows(NullPointerException.class, () -> new Note(ID, "Java", null, NOW, NOW));
        assertThrows(IllegalArgumentException.class, () -> new Note(ID, "Java", "", NOW, NOW.minusSeconds(1)));
    }
    @Test void changesReturnANewObject() {
        Note original = note();
        Note alias = original;
        Note changed = original.withChanges("SQL", "新正文", NOW.plusSeconds(1));
        assertSame(original, alias);
        assertNotSame(original, changed);
        assertEquals("Java", alias.title());
        assertEquals(ID, changed.id());
        assertEquals(NOW, changed.createdAt());
        assertEquals("SQL", changed.title());
    }
    @Test void rejectedChangesKeepTheWholeOriginalState() {
        Note original = note();
        assertThrows(IllegalArgumentException.class,
                () -> original.withChanges(" \t", "不能部分提交的正文", NOW.plusSeconds(1)));
        assertEquals("Java", original.title());
        assertEquals("正文", original.content());
        assertEquals(NOW, original.createdAt());
        assertEquals(NOW, original.updatedAt());
    }
    @Test void referenceValueIsPassedByValue() {
        List<String> source = new ArrayList<>();
        appendThenReassign(source);
        assertEquals(List.of("Java"), source);
    }
    private void appendThenReassign(List<String> target) {
        target.add("Java");
        target = new ArrayList<>();
        target.add("SQL");
    }
}
