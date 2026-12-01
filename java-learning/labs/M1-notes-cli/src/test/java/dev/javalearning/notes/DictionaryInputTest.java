package dev.javalearning.notes;

import dev.javalearning.notes.practice.DictionaryInput;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DictionaryInputTest {
    @Test void normalizesSyntheticInputWithoutPersistenceFields() {
        DictionaryInput input = new DictionaryInput(" 优先级 ", " note_priority ");
        assertEquals("优先级", input.name());
        assertEquals("note_priority", input.type());
    }

    @Test void rejectsMissingOrBlankRequiredValues() {
        assertThrows(IllegalArgumentException.class, () -> new DictionaryInput(null, "note_priority"));
        assertThrows(IllegalArgumentException.class, () -> new DictionaryInput(" \t", "note_priority"));
        assertThrows(IllegalArgumentException.class, () -> new DictionaryInput("优先级", null));
        assertThrows(IllegalArgumentException.class, () -> new DictionaryInput("优先级", ""));
    }
}
