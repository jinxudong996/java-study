package dev.javalearning.notes;

import dev.javalearning.notes.practice.ReportTotals;
import dev.javalearning.notes.practice.ReportTotals.Row;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ReportTotalsTest {
    @Test void aggregatesDuplicateGroupsAndKeepsEncounterOrderWithoutChangingInput() {
        List<Row> rows = List.of(new Row("B", new BigDecimal("1.20")),
                new Row("A", new BigDecimal("2.30")), new Row("B", new BigDecimal("0.80")));
        List<Row> before = List.copyOf(rows);
        Map<String, BigDecimal> expected = Map.of("B", new BigDecimal("2.00"),
                "A", new BigDecimal("2.30"));
        var loop = ReportTotals.loop(rows);
        var stream = ReportTotals.stream(rows);
        assertEquals(expected, loop);
        assertEquals(expected, stream);
        assertEquals(List.of("B", "A"), new ArrayList<>(loop.keySet()));
        assertEquals(List.of("B", "A"), new ArrayList<>(stream.keySet()));
        assertEquals(before, rows);
    }

    @Test void emptyInputIsAValidEmptyResult() {
        assertEquals(Map.of(), ReportTotals.loop(List.of()));
        assertEquals(Map.of(), ReportTotals.stream(List.of()));
    }
}
