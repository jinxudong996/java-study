package dev.javalearning.notes;

import dev.javalearning.notes.practice.TypedFields;
import org.junit.jupiter.api.Test;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TypedFieldsTest {
    record DictionaryView(String name) { }
    record ReportView(String batch) { }

    @Test void pagePreservesTwoDifferentElementTypes() {
        Page<DictionaryView> dictionaries = new Page<>(List.of(new DictionaryView("优先级")), 1);
        Page<ReportView> reports = new Page<>(List.of(new ReportView("2026-03-31")), 1);
        assertEquals("优先级", dictionaries.items().getFirst().name());
        assertEquals("2026-03-31", reports.items().getFirst().batch());
    }

    @Test void distinguishesMissingFieldFromWrongRuntimeType() throws ReflectiveOperationException {
        DictionaryView input = new DictionaryView("优先级");
        assertEquals("优先级", TypedFields.read(input, "name", String.class));
        assertThrows(NoSuchFieldException.class, () -> TypedFields.read(input, "missing", String.class));
        assertThrows(ClassCastException.class, () -> TypedFields.read(input, "name", Long.class));
    }
}
