package dev.javalearning.notes.practice;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/** Synthetic aggregation with explicit duplicate-key semantics: sum the amounts. */
public final class ReportTotals {
    private ReportTotals() { }

    public record Row(String group, BigDecimal amount) {
        public Row {
            Objects.requireNonNull(group, "group");
            Objects.requireNonNull(amount, "amount");
        }
    }

    public static Map<String, BigDecimal> loop(List<Row> rows) {
        Map<String, BigDecimal> totals = new LinkedHashMap<>();
        for (Row row : rows) totals.merge(row.group(), row.amount(), BigDecimal::add);
        return totals;
    }

    public static Map<String, BigDecimal> stream(List<Row> rows) {
        return rows.stream().collect(Collectors.groupingBy(
                Row::group, LinkedHashMap::new,
                Collectors.reducing(BigDecimal.ZERO, Row::amount, BigDecimal::add)));
    }
}
